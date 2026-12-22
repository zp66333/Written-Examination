package com.coffeeshop.service;

import com.coffeeshop.dto.ApiDtos.*;
import com.coffeeshop.entity.*;
import com.coffeeshop.exception.ApiException;
import com.coffeeshop.repository.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;

@Service
public class OrderService {
    private static final String SCOPE_CREATE = "CREATE_ORDER";
    private static final String SCOPE_PAYMENT_PREFIX = "PAYMENT:";
    private static final String STATUS_PENDING = "PENDING_PAYMENT";
    private static final String STATUS_PAID = "PAID";

    private final OrderRepository orderRepo;
    private final MenuItemRepository itemRepo;
    private final ComboOfferRepository offerRepo;
    private final IdempotencyRecordRepository idempotencyRepo;
    private final IdempotencyHelper idempotencyHelper;
    private final String currency;

    public OrderService(OrderRepository orderRepo,
                        MenuItemRepository itemRepo,
                        ComboOfferRepository offerRepo,
                        IdempotencyRecordRepository idempotencyRepo,
                        IdempotencyHelper idempotencyHelper,
                        @Value("${app.currency:USD}") String currency) {
        this.orderRepo = orderRepo;
        this.itemRepo = itemRepo;
        this.offerRepo = offerRepo;
        this.idempotencyRepo = idempotencyRepo;
        this.idempotencyHelper = idempotencyHelper;
        this.currency = currency;
    }

    @Transactional
    public OrderDto createOrder(String idempotencyKey, CreateOrderRequest request) {
        validateIdempotencyKey(idempotencyKey);
        String requestHash = idempotencyHelper.hashPayload(request);

        var existing = idempotencyRepo.findByIdempotencyKeyAndScope(idempotencyKey, SCOPE_CREATE);
        if (existing.isPresent()) {
            var rec = existing.get();
            if (!rec.getRequestHash().equals(requestHash)) {
                throw new ApiException(HttpStatus.CONFLICT, "IDEMPOTENCY_KEY_REUSED",
                        "Key has already been used with a different request body.");
            }
            return idempotencyHelper.fromJson(rec.getResponseBody(), OrderDto.class);
        }

        Map<String, Integer> qtyByItem = new LinkedHashMap<>();
        for (var line : request.items()) {
            qtyByItem.merge(line.itemId(), line.quantity(), Integer::sum);
        }

        OrderEntity order = new OrderEntity();
        order.setId(UUID.randomUUID());
        order.setOrderNumber("C-" + orderRepo.nextOrderNumberSeq());
        order.setCustomerName(request.customerName().trim());
        order.setStatus(STATUS_PENDING);
        order.setCurrency(currency);
        order.setCreatedAt(Instant.now());

        long subtotal = 0;
        Map<String, Long> unitPrices = new HashMap<>();
        for (var entry : qtyByItem.entrySet()) {
            MenuItemEntity item = itemRepo.findById(entry.getKey())
                    .orElseThrow(() -> new ApiException(HttpStatus.UNPROCESSABLE_ENTITY,
                            "INVALID_ITEM", "Menu item not found: " + entry.getKey()));
            if (!item.isAvailable()) {
                throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY,
                        "ITEM_UNAVAILABLE", "Menu item is unavailable: " + item.getId());
            }
            if (entry.getValue() > 20) {
                throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY,
                        "INVALID_QUANTITY", "Quantity must be between 1 and 20.");
            }
            OrderLineEntity orderLine = new OrderLineEntity(order, item.getId(), item.getName(),
                    item.getPriceMinor(), entry.getValue());
            order.getLines().add(orderLine);
            subtotal += orderLine.getLineTotalMinor();
            unitPrices.put(item.getId(), item.getPriceMinor());
        }

        long discount = calculateComboDiscount(qtyByItem, unitPrices);
        order.setSubtotalMinor(subtotal);
        order.setDiscountMinor(discount);
        order.setTotalMinor(subtotal - discount);

        orderRepo.save(order);
        OrderDto dto = toOrderDto(order);

        idempotencyRepo.save(new IdempotencyRecordEntity(
                idempotencyKey, SCOPE_CREATE, requestHash, order.getId(),
                HttpStatus.CREATED.value(), idempotencyHelper.toJson(dto)
        ));
        return dto;
    }

    private long calculateComboDiscount(Map<String, Integer> qtyByItem, Map<String, Long> unitPrices) {
        long totalDiscount = 0;
        Map<String, Integer> remaining = new HashMap<>(qtyByItem);
        for (ComboOfferEntity offer : offerRepo.findByActiveTrue()) {
            int qtyA = remaining.getOrDefault(offer.getFirstItemId(), 0);
            int qtyB = remaining.getOrDefault(offer.getSecondItemId(), 0);
            int eligibleBundles = Math.min(qtyA, qtyB);
            if (eligibleBundles > 0) {
                long regularPairPrice = unitPrices.get(offer.getFirstItemId()) + unitPrices.get(offer.getSecondItemId());
                long savedPerPair = Math.max(0, regularPairPrice - offer.getBundlePriceMinor());
                totalDiscount += savedPerPair * eligibleBundles;
                remaining.put(offer.getFirstItemId(), qtyA - eligibleBundles);
                remaining.put(offer.getSecondItemId(), qtyB - eligibleBundles);
            }
        }
        return totalDiscount;
    }

    @Transactional(readOnly = true)
    public OrderDto getOrder(UUID orderId) {
        OrderEntity order = orderRepo.findById(orderId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND", "Order not found."));
        return toOrderDto(order);
    }

    @Transactional
    public PaymentResultDto simulatePayment(UUID orderId, String idempotencyKey, MockPaymentRequest request) {
        validateIdempotencyKey(idempotencyKey);
        String scope = SCOPE_PAYMENT_PREFIX + orderId;
        String requestHash = idempotencyHelper.hashPayload(request);

        var existing = idempotencyRepo.findByIdempotencyKeyAndScope(idempotencyKey, scope);
        if (existing.isPresent()) {
            var rec = existing.get();
            if (!rec.getRequestHash().equals(requestHash)) {
                throw new ApiException(HttpStatus.CONFLICT, "IDEMPOTENCY_KEY_REUSED",
                        "Key has already been used with a different request body.");
            }
            return idempotencyHelper.fromJson(rec.getResponseBody(), PaymentResultDto.class);
        }

        OrderEntity order = orderRepo.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND", "Order not found."));

        if (STATUS_PAID.equals(order.getStatus())) {
            PaymentResultDto result = new PaymentResultDto("APPROVED", toOrderDto(order));
            idempotencyRepo.save(new IdempotencyRecordEntity(
                    idempotencyKey, scope, requestHash, order.getId(),
                    HttpStatus.OK.value(), idempotencyHelper.toJson(result)
            ));
            return result;
        }

        PaymentResultDto result;
        if ("DECLINE".equals(request.outcome())) {
            result = new PaymentResultDto("DECLINED", toOrderDto(order));
        } else {
            List<OrderLineEntity> sortedLines = order.getLines().stream()
                    .sorted(Comparator.comparing(OrderLineEntity::getItemId))
                    .toList();
            for (OrderLineEntity line : sortedLines) {
                int updated = itemRepo.decrementStockIfAvailable(line.getItemId(), line.getQuantity());
                if (updated != 1) {
                    throw new ApiException(HttpStatus.CONFLICT, "INSUFFICIENT_STOCK",
                            "Requested quantity is not available.");
                }
            }
            order.setStatus(STATUS_PAID);
            order.setPaidAt(Instant.now());
            orderRepo.save(order);
            result = new PaymentResultDto("APPROVED", toOrderDto(order));
        }

        idempotencyRepo.save(new IdempotencyRecordEntity(
                idempotencyKey, scope, requestHash, order.getId(),
                HttpStatus.OK.value(), idempotencyHelper.toJson(result)
        ));
        return result;
    }

    @Transactional(readOnly = true)
    public ReceiptDto getReceipt(UUID orderId) {
        OrderEntity order = orderRepo.findById(orderId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND", "Order not found."));
        if (!STATUS_PAID.equals(order.getStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "ORDER_NOT_PAID",
                    "Receipt is available only after confirmed payment.");
        }
        return new ReceiptDto(
                order.getOrderNumber(),
                order.getCustomerName(),
                order.getCurrency(),
                order.getSubtotalMinor(),
                order.getDiscountMinor(),
                order.getTotalMinor(),
                order.getPaidAt(),
                order.getLines().stream()
                        .map(l -> new OrderLineDto(l.getItemId(), l.getName(),
                                l.getUnitPriceMinor(), l.getQuantity(), l.getLineTotalMinor()))
                        .toList()
        );
    }

    @Transactional(readOnly = true)
    public PaidOrdersResponse getPaidOrders() {
        var list = orderRepo.findPaidOrdersSorted().stream()
                .map(this::toOrderDto)
                .toList();
        return new PaidOrdersResponse(list);
    }

    private void validateIdempotencyKey(String key) {
        if (key == null || key.length() < 8 || key.length() > 128) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_IDEMPOTENCY_KEY",
                    "Idempotency-Key header must be between 8 and 128 characters.");
        }
    }

    private OrderDto toOrderDto(OrderEntity o) {
        return new OrderDto(
                o.getId(),
                o.getOrderNumber(),
                o.getCustomerName(),
                o.getStatus(),
                o.getCurrency(),
                o.getLines().stream()
                        .map(l -> new OrderLineDto(l.getItemId(), l.getName(),
                                l.getUnitPriceMinor(), l.getQuantity(), l.getLineTotalMinor()))
                        .toList(),
                o.getSubtotalMinor(),
                o.getDiscountMinor(),
                o.getTotalMinor(),
                o.getCreatedAt(),
                o.getPaidAt()
        );
    }
}
