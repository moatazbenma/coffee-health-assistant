package com.coffee.order;

import com.coffee.payment.PaymentDtos.PaymentDto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

/** Request and response bodies of the order endpoints (API contract section 5). */
public final class OrderDtos {

    private OrderDtos() {
    }

    /**
     * Checkout body: only product ids and quantities. Fields such as "price" or "unitPriceIdr" sent by the
     * browser are not part of these records, so they are ignored. Prices always come from the database.
     */
    public record CheckoutRequest(
            @NotNull @Size(min = 1, max = 20) List<@NotNull @Valid CheckoutItem> items) {
    }

    public record CheckoutItem(
            @NotNull Long productId,
            @NotNull @Min(1) @Max(20) Integer quantity) {
    }

    public record StatusChangeRequest(@NotNull OrderStatus status) {
    }

    public record OrderItemDto(Long productId, String productName, int quantity, long unitPriceIdr,
                               int caffeineMg, long lineTotalIdr) {

        public static OrderItemDto from(OrderItem i) {
            return new OrderItemDto(i.getProductId(), i.getProductName(), i.getQuantity(), i.getUnitPriceIdr(),
                    i.getCaffeineMg(), i.getLineTotalIdr());
        }
    }

    /** customerName is the account name only (no email, no health data). */
    public record OrderDto(Long id, OrderStatus status, Instant createdAt, long totalIdr, String customerName,
                           List<OrderItemDto> items, PaymentDto payment) {

        public static OrderDto from(Order o, PaymentDto payment) {
            return new OrderDto(o.getId(), o.getStatus(), o.getCreatedAt(), o.getTotalIdr(), o.getUser().getName(),
                    o.getItems().stream().map(OrderItemDto::from).toList(), payment);
        }
    }
}
