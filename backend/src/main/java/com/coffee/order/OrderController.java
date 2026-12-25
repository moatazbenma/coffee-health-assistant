package com.coffee.order;

import com.coffee.auth.CurrentUser;
import com.coffee.order.OrderDtos.CheckoutRequest;
import com.coffee.order.OrderDtos.OrderDto;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** CUSTOMER only (see SecurityConfig). Always the logged-in customer's own orders. */
@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;
    private final CurrentUser currentUser;

    public OrderController(OrderService orderService, CurrentUser currentUser) {
        this.orderService = orderService;
        this.currentUser = currentUser;
    }

    @PostMapping
    public ResponseEntity<OrderDto> create(@Valid @RequestBody CheckoutRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(orderService.create(currentUser.id(), request));
    }

    @GetMapping
    public List<OrderDto> listOwn() {
        return orderService.listOwn(currentUser.id());
    }

    @GetMapping("/{id}")
    public OrderDto getOwn(@PathVariable long id) {
        return orderService.getOwn(currentUser.id(), id);
    }
}
