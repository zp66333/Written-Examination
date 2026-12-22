package com.coffeeshop.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class ApiDtos {
    private ApiDtos() {}

    public record CategoryDto(String id, String name) {}

    public record MenuItemDto(
            String id,
            String categoryId,
            String name,
            long priceMinor,
            String currency,
            int availableStock,
            boolean available
    ) {}

    public record ComboOfferDto(
            String id,
            String name,
            String firstItemId,
            String secondItemId,
            long bundlePriceMinor,
            boolean active
    ) {}

    public record MenuDto(
            String currency,
            List<CategoryDto> categories,
            List<MenuItemDto> items,
            List<ComboOfferDto> comboOffers
    ) {}

    public record CreateOrderItemRequest(
            @NotBlank String itemId,
            @NotNull @Min(1) @Max(20) Integer quantity
    ) {}

    public record CreateOrderRequest(
            @NotBlank @Size(min = 1, max = 80) String customerName,
            @NotEmpty @Valid List<CreateOrderItemRequest> items
    ) {}

    public record OrderLineDto(
            String itemId,
            String name,
            long unitPriceMinor,
            int quantity,
            long lineTotalMinor
    ) {}

    public record OrderDto(
            UUID id,
            String orderNumber,
            String customerName,
            String status,
            String currency,
            List<OrderLineDto> lines,
            long subtotalMinor,
            long discountMinor,
            long totalMinor,
            Instant createdAt,
            Instant paidAt
    ) {}

    public record MockPaymentRequest(
            @NotBlank @Pattern(regexp = "APPROVE|DECLINE") String outcome
    ) {}

    public record PaymentResultDto(String outcome, OrderDto order) {}

    public record ReceiptDto(
            String orderNumber,
            String customerName,
            String currency,
            long subtotalMinor,
            long discountMinor,
            long totalMinor,
            Instant paidAt,
            List<OrderLineDto> lines
    ) {}

    public record PaidOrdersResponse(List<OrderDto> orders) {}

    public record ApiErrorDto(String code, String message, Map<String, Object> details) {
        public ApiErrorDto(String code, String message) {
            this(code, message, Map.of());
        }
    }
}
