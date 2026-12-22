package com.coffeeshop.controller;

import com.coffeeshop.dto.ApiDtos.*;
import com.coffeeshop.service.MenuService;
import com.coffeeshop.service.OrderService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class CustomerController {
    private final MenuService menuService;
    private final OrderService orderService;

    public CustomerController(MenuService menuService, OrderService orderService) {
        this.menuService = menuService;
        this.orderService = orderService;
    }

    @GetMapping("/menu")
    public MenuDto getMenu() {
        return menuService.getMenu();
    }

    @PostMapping("/orders")
    @ResponseStatus(HttpStatus.CREATED)
    public OrderDto createOrder(@RequestHeader("Idempotency-Key") String idempotencyKey,
                                @Valid @RequestBody CreateOrderRequest request) {
        return orderService.createOrder(idempotencyKey, request);
    }

    @GetMapping("/orders/{orderId}")
    public OrderDto getOrder(@PathVariable UUID orderId) {
        return orderService.getOrder(orderId);
    }

    @PostMapping("/orders/{orderId}/payments/mock")
    public PaymentResultDto simulatePayment(@PathVariable UUID orderId,
                                            @RequestHeader("Idempotency-Key") String idempotencyKey,
                                            @Valid @RequestBody MockPaymentRequest request) {
        return orderService.simulatePayment(orderId, idempotencyKey, request);
    }

    @GetMapping("/orders/{orderId}/receipt")
    public ReceiptDto getReceipt(@PathVariable UUID orderId) {
        return orderService.getReceipt(orderId);
    }
}
