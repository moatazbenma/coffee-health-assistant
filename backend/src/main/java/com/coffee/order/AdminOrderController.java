package com.coffee.order;

import com.coffee.order.OrderDtos.OrderDto;
import com.coffee.order.OrderDtos.StatusChangeRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** ADMIN only (see SecurityConfig): see all orders and move them through the kitchen. */
@RestController
@RequestMapping("/api/admin/orders")
public class AdminOrderController {

    private final OrderService orderService;

    public AdminOrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping
    public List<OrderDto> listAll() {
        return orderService.listAll();
    }

    @PatchMapping("/{id}/status")
    public OrderDto changeStatus(@PathVariable long id, @Valid @RequestBody StatusChangeRequest request) {
        return orderService.changeStatus(id, request.status());
    }
}
