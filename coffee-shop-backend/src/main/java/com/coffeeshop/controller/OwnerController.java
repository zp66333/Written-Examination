package com.coffeeshop.controller;

import com.coffeeshop.dto.ApiDtos.PaidOrdersResponse;
import com.coffeeshop.exception.ApiException;
import com.coffeeshop.service.OrderService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/owner")
public class OwnerController {
    private final OrderService orderService;

    public OwnerController(OrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping("/orders")
    public PaidOrdersResponse getPaidOrders(@RequestParam(defaultValue = "PAID") String status) {
        if (!"PAID".equals(status)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "UNSUPPORTED_STATUS",
                    "Currently only PAID status is supported.");
        }
        return orderService.getPaidOrders();
    }
}
