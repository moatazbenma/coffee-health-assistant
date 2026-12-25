package com.coffee.recommendation;

import com.coffee.caffeine.CaffeineDtos;
import com.coffee.caffeine.CaffeineService;
import com.coffee.common.ApiException;
import com.coffee.payment.PaymentStatus;
import com.coffee.product.Category;
import com.coffee.product.Product;
import com.coffee.product.ProductRepository;
import com.coffee.profile.Profile;
import com.coffee.profile.ProfileService;
import com.coffee.recommendation.HealthRules.Rule;
import com.coffee.recommendation.RecommendationDtos.HistoryItem;
import com.coffee.recommendation.RecommendationDtos.HistoryRun;
import com.coffee.recommendation.RecommendationDtos.RecommendationItem;
import com.coffee.recommendation.RecommendationDtos.RecommendationResponse;
import com.coffee.recommendation.RecommendationDtos.RemovedByRules;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Recommendations (API contract section 7): ML scores first, then the health rules, then the top 3.
 * The ML HTTP call runs outside any database transaction: data is read in a short read-only
 * transaction first, and the history rows are saved in a second short transaction afterwards.
 * Never logs profile (health) values or the feature payload.
 */
@Service
public class RecommendationService {

    private static final int TOP_N = 3;
    private static final int HISTORY_RUNS = 10;
    private static final Duration PAST_ORDERS_WINDOW = Duration.ofDays(30);

    private final ProfileService profileService;
    private final CaffeineService caffeineService;
    private final ProductRepository products;
    private final RecommendationHistoryRepository history;
    private final MlClient mlClient;
    private final HealthRules healthRules;
    private final Clock clock;
    private final TransactionTemplate readOnlyTx;
    private final TransactionTemplate writeTx;

    public RecommendationService(ProfileService profileService, CaffeineService caffeineService,
                                 ProductRepository products, RecommendationHistoryRepository history,
                                 MlClient mlClient, Clock clock, PlatformTransactionManager transactionManager,
                                 @Value("${app.health.high-sugar-g}") int highSugarG) {
        this.profileService = profileService;
        this.caffeineService = caffeineService;
        this.products = products;
        this.history = history;
        this.mlClient = mlClient;
        this.clock = clock;
        this.healthRules = new HealthRules(highSugarG);
        this.readOnlyTx = new TransactionTemplate(transactionManager);
        this.readOnlyTx.setReadOnly(true);
        this.writeTx = new TransactionTemplate(transactionManager);
    }

    /** A product with its ML score, before the health rules. */
    private record Scored(Product product, double score) {
    }

    /** Everything read from the database before the ML call. */
    private record Loaded(Profile profile, Instant now, Map<Long, Integer> pastPerProduct,
                          Map<Category, Integer> pastPerCategory, int remainingMg, List<Product> available) {
    }

    /** Not @Transactional on purpose: no database transaction is open while we wait for the ML service. */
    public RecommendationResponse recommend(long userId) {
        // 1. read (short read-only transaction)
        Loaded data = readOnlyTx.execute(status -> load(userId));
        Profile profile = data.profile();
        Instant now = data.now();
        Map<Long, Integer> pastPerProduct = data.pastPerProduct();
        int remainingMg = data.remainingMg();
        List<Product> available = data.available();

        // 2. one feature row per available product -> ML scores (no transaction open)
        List<Scored> scored = new ArrayList<>();
        if (!available.isEmpty()) {
            List<MlFeatures> rows = available.stream()
                    .map(p -> features(profile, p, pastPerProduct.getOrDefault(p.getId(), 0),
                            data.pastPerCategory().getOrDefault(p.getCategory(), 0)))
                    .toList();
            List<Double> scores = mlClient.predict(rows);
            for (int i = 0; i < available.size(); i++) {
                scored.add(new Scored(available.get(i), scores.get(i)));
            }
        }

        // 3. health rules AFTER the model
        HealthRules.Customer customer = new HealthRules.Customer(profile.isLactoseIntolerant(),
                profile.isLimitsSugar(), remainingMg);
        Map<Rule, Integer> removed = new EnumMap<>(Rule.class);
        List<Scored> passing = new ArrayList<>();
        for (Scored s : scored) {
            Product p = s.product();
            Rule failed = healthRules.firstFailingRule(customer,
                    new HealthRules.Drink(p.isContainsLactose(), p.getCaffeineMg(), p.getSugarG()));
            if (failed == null) {
                passing.add(s);
            } else {
                removed.merge(failed, 1, Integer::sum);
            }
        }

        // 4. sort by score (highest first), top 3
        List<Scored> top = passing.stream()
                .sorted(Comparator.comparingDouble(Scored::score).reversed()
                        .thenComparing(s -> s.product().getId()))
                .limit(TOP_N)
                .toList();
        List<RecommendationItem> items = new ArrayList<>();
        List<RecommendationHistory> historyRows = new ArrayList<>();
        int rank = 1;
        for (Scored s : top) {
            Product p = s.product();
            String reason = reason(profile, p, remainingMg, pastPerProduct.containsKey(p.getId()));
            historyRows.add(new RecommendationHistory(userId, now, rank++, p.getId(), s.score(), reason));
            items.add(new RecommendationItem(p.getId(), p.getName(), p.getCategory(), p.getPriceIdr(),
                    p.getCaffeineMg(), p.getSugarG(), p.isContainsLactose(), s.score(), reason));
        }

        // 5. save in history (short write transaction)
        if (!historyRows.isEmpty()) {
            writeTx.executeWithoutResult(status -> history.saveAll(historyRows));
        }

        // 6. nothing passes: say so (no invented replacement)
        RemovedByRules removedByRules = new RemovedByRules(removed.getOrDefault(Rule.LACTOSE, 0),
                removed.getOrDefault(Rule.CAFFEINE, 0), removed.getOrDefault(Rule.SUGAR, 0));
        return new RecommendationResponse(now, items, removedByRules,
                items.isEmpty() ? RecommendationDtos.NOTHING_PASSES : null, CaffeineDtos.DISCLAIMER);
    }

    /** Step 1: profile, paid orders of the last 30 days, today's caffeine, available products. */
    private Loaded load(long userId) {
        Profile profile = profileService.getEntity(userId);
        if (profile.getAge() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "PROFILE_INCOMPLETE",
                    "Please complete your profile (at least your age) to get recommendations.");
        }
        // Truncated to microseconds: the DATETIME(6) column keeps exactly this value, so history rows group well.
        Instant now = Instant.now(clock).truncatedTo(ChronoUnit.MICROS);
        Map<Long, Product> allProducts = products.findAll().stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));
        Map<Long, Integer> pastPerProduct = new HashMap<>();
        Map<Category, Integer> pastPerCategory = new EnumMap<>(Category.class);
        for (PastOrderRow row : history.findPaidItemsSince(userId, PaymentStatus.PAID,
                now.minus(PAST_ORDERS_WINDOW))) {
            pastPerProduct.merge(row.productId(), row.quantity(), Integer::sum);
            Product ordered = allProducts.get(row.productId());
            if (ordered != null) {
                pastPerCategory.merge(ordered.getCategory(), row.quantity(), Integer::sum);
            }
        }
        CaffeineDtos.DailyLimit limit = caffeineService.dailyLimit(profile);
        int remainingMg = Math.max(0, limit.mg() - caffeineService.todayMg(userId));
        List<Product> available = products.findByAvailableTrueOrderByNameAsc();
        return new Loaded(profile, now, pastPerProduct, pastPerCategory, remainingMg, available);
    }

    /** The last 10 runs of the user, newest first. */
    @Transactional(readOnly = true)
    public List<HistoryRun> history(long userId) {
        List<Instant> runTimes = history.findRunTimes(userId, PageRequest.of(0, HISTORY_RUNS));
        if (runTimes.isEmpty()) {
            return List.of();
        }
        List<RecommendationHistory> rows = history.findByUserIdAndRunAtInOrderByRunAtDescRankNoAsc(userId, runTimes);
        Map<Long, String> names = products.findAllById(rows.stream().map(RecommendationHistory::getProductId)
                        .distinct().toList()).stream()
                .collect(Collectors.toMap(Product::getId, Product::getName));
        Map<Instant, List<HistoryItem>> byRun = new LinkedHashMap<>();
        for (RecommendationHistory h : rows) {
            byRun.computeIfAbsent(h.getRunAt(), k -> new ArrayList<>())
                    .add(new HistoryItem(h.getRankNo(), h.getProductId(), names.get(h.getProductId()),
                            h.getScore(), h.getReason()));
        }
        return byRun.entrySet().stream().map(e -> new HistoryRun(e.getKey(), e.getValue())).toList();
    }

    /** The 15 numeric features of contract section 9. Nothing that identifies the user or the product. */
    static MlFeatures features(Profile u, Product p, int pastThisProduct, int pastSameCategory) {
        return new MlFeatures(
                u.getAge(),
                switch (u.getCaffeineSensitivity()) {
                    case LOW -> 0;
                    case MEDIUM -> 1;
                    case HIGH -> 2;
                },
                u.getSweetness(), u.getBitterness(), u.getAcidity(), u.getMilkiness(),
                p.getSweetness(), p.getBitterness(), p.getAcidity(), p.getMilkiness(),
                p.getCaffeineMg(), p.getSugarG(), p.isContainsLactose() ? 1 : 0,
                Math.min(pastThisProduct, 1000), Math.min(pastSameCategory, 1000));
    }

    /** A short reason built only from real values: flavor matches and the rules that this product passed. */
    static String reason(Profile u, Product p, int remainingMg, boolean orderedBefore) {
        record Flavor(String name, int product, int preference) {
            int distance() {
                return Math.abs(product - preference);
            }
        }
        List<String> parts = new ArrayList<>();
        List.of(new Flavor("Sweetness", p.getSweetness(), u.getSweetness()),
                        new Flavor("Bitterness", p.getBitterness(), u.getBitterness()),
                        new Flavor("Acidity", p.getAcidity(), u.getAcidity()),
                        new Flavor("Milkiness", p.getMilkiness(), u.getMilkiness()))
                .stream()
                .filter(f -> f.distance() <= 1)
                .sorted(Comparator.comparingInt(Flavor::distance))
                .limit(2)
                .forEach(f -> parts.add(f.name() + " " + f.product() + " matches your " + f.preference()));
        if (u.isLactoseIntolerant()) {
            parts.add("lactose-free");
        }
        parts.add(p.getCaffeineMg() + " mg fits your remaining " + remainingMg + " mg today");
        if (u.isLimitsSugar()) {
            parts.add("low sugar (" + p.getSugarG() + " g)");
        }
        if (orderedBefore) {
            parts.add("you ordered this before");
        }
        String text = String.join("; ", parts);
        return Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }
}
