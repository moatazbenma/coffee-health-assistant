package com.coffee.order;

import com.coffee.auth.User;
import com.coffee.auth.UserRepository;
import com.coffee.common.ApiException;
import com.coffee.order.OrderDtos.CheckoutItem;
import com.coffee.order.OrderDtos.CheckoutRequest;
import com.coffee.order.OrderDtos.OrderDto;
import com.coffee.payment.Payment;
import com.coffee.payment.PaymentDtos.PaymentDto;
import com.coffee.payment.PaymentService;
import com.coffee.payment.PaymentStatus;
import com.coffee.product.Product;
import com.coffee.product.ProductRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class OrderService {

    /** Most units of one product in one order (also after merging duplicate lines). */
    private static final int MAX_QUANTITY = 20;

    private final OrderRepository orders;
    private final ProductRepository products;
    private final UserRepository users;
    private final PaymentService paymentService;
    private final Clock clock;

    public OrderService(OrderRepository orders, ProductRepository products, UserRepository users,
                        PaymentService paymentService, Clock clock) {
        this.orders = orders;
        this.products = products;
        this.users = users;
        this.paymentService = paymentService;
        this.clock = clock;
    }

    /**
     * Checkout. In ONE transaction: merge duplicate products, load every product from the database,
     * reject unknown or unavailable ones, compute the total from database prices, save the order
     * (CREATED) with a copy of name/price/caffeine per item, and create its PENDING payment.
     */
    @Transactional
    public OrderDto create(long userId, CheckoutRequest request) {
        Map<Long, Integer> quantities = new LinkedHashMap<>();
        for (CheckoutItem item : request.items()) {
            quantities.merge(item.productId(), item.quantity(), Integer::sum);
        }
        if (quantities.values().stream().anyMatch(q -> q > MAX_QUANTITY)) {
            throw ApiException.validation("Request validation failed",
                    Map.of("items", "the total quantity of one product must be at most " + MAX_QUANTITY));
        }

        User user = users.findById(userId).orElseThrow(() -> ApiException.notFound("User not found"));
        Order order = new Order(user, Instant.now(clock));
        for (Map.Entry<Long, Integer> line : quantities.entrySet()) {
            Product product = products.findById(line.getKey())
                    .filter(Product::isAvailable)
                    .orElseThrow(() -> new ApiException(HttpStatus.CONFLICT, "PRODUCT_UNAVAILABLE",
                            "A product in your cart is no longer available. Please update your cart."));
            order.addItem(new OrderItem(product.getId(), product.getName(), line.getValue(),
                    product.getPriceIdr(), product.getCaffeineMg()));
        }
        orders.save(order);

        Payment payment = paymentService.createPending(order);
        return OrderDto.from(order, PaymentDto.from(payment));
    }

    /** Not read-only: reading may mark an old PENDING payment as EXPIRED. */
    @Transactional
    public List<OrderDto> listOwn(long userId) {
        return toDtos(orders.findByUserIdOrderByCreatedAtDescIdDesc(userId));
    }

    @Transactional
    public OrderDto getOwn(long userId, long orderId) {
        Order order = orders.findByIdAndUserId(orderId, userId)
                .orElseThrow(() -> ApiException.notFound("Order not found"));
        return OrderDto.from(order, PaymentDto.from(paymentService.forOrder(order)));
    }

    @Transactional
    public List<OrderDto> listAll() {
        return toDtos(orders.findAllByOrderByCreatedAtDescIdDesc());
    }

    /**
     * Admin status change with exactly the allowed transitions. An unpaid order cannot be prepared.
     * Cancelling an order whose payment is still PENDING marks that payment FAILED (same transaction).
     */
    @Transactional
    public OrderDto changeStatus(long orderId, OrderStatus next) {
        Order order = orders.findById(orderId).orElseThrow(() -> ApiException.notFound("Order not found"));
        Payment payment = paymentService.forOrder(order);
        if (!order.getStatus().canChangeTo(next)) {
            throw invalidChange("An order cannot change from " + order.getStatus() + " to " + next);
        }
        if (next == OrderStatus.PREPARING && payment.getStatus() != PaymentStatus.PAID) {
            throw invalidChange("The order cannot be prepared before it is paid");
        }
        if (next == OrderStatus.CANCELLED && payment.getStatus() == PaymentStatus.PENDING) {
            // A cancelled order can never be paid afterwards.
            payment.markFailed();
        }
        order.setStatus(next);
        return OrderDto.from(order, PaymentDto.from(payment));
    }

    private List<OrderDto> toDtos(List<Order> list) {
        Map<Long, Payment> payments = paymentService.forOrders(list);
        return list.stream()
                .map(o -> OrderDto.from(o, PaymentDto.from(payments.get(o.getId()))))
                .toList();
    }

    private static ApiException invalidChange(String message) {
        return new ApiException(HttpStatus.CONFLICT, "INVALID_STATUS_CHANGE", message);
    }
}
