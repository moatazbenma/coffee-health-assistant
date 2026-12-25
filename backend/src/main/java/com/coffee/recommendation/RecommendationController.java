package com.coffee.recommendation;

import com.coffee.auth.CurrentUser;
import com.coffee.recommendation.RecommendationDtos.HistoryRun;
import com.coffee.recommendation.RecommendationDtos.RecommendationResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** CUSTOMER only (see SecurityConfig). Always for the logged-in customer. */
@RestController
@RequestMapping("/api/recommendations")
public class RecommendationController {

    private final RecommendationService recommendationService;
    private final CurrentUser currentUser;

    public RecommendationController(RecommendationService recommendationService, CurrentUser currentUser) {
        this.recommendationService = recommendationService;
        this.currentUser = currentUser;
    }

    @PostMapping
    public RecommendationResponse recommend() {
        return recommendationService.recommend(currentUser.id());
    }

    @GetMapping("/history")
    public List<HistoryRun> history() {
        return recommendationService.history(currentUser.id());
    }
}
