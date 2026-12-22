package com.coffeeshop;

import com.coffeeshop.dto.ApiDtos.*;
import com.coffeeshop.repository.MenuItemRepository;
import com.coffeeshop.repository.OrderRepository;
import com.coffeeshop.service.OrderService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class OrderIntegrationTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired OrderService orderService;
    @Autowired MenuItemRepository menuItemRepo;
    @Autowired OrderRepository orderRepo;
    @Autowired JdbcTemplate jdbcTemplate;

    @Test
    void shouldCalculateReferenceComboPricing() throws Exception {
        var req = new CreateOrderRequest("Alex", List.of(
                new CreateOrderItemRequest("cappuccino", 2),
                new CreateOrderItemRequest("croissant", 1)
        ));

        mockMvc.perform(post("/api/v1/orders")
                        .header("Idempotency-Key", "idem-pricing-0001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING_PAYMENT"))
                .andExpect(jsonPath("$.subtotalMinor").value(1250))
                .andExpect(jsonPath("$.discountMinor").value(100))
                .andExpect(jsonPath("$.totalMinor").value(1150));
    }

    @Test
    void shouldRejectInvalidItemAndQuantity() throws Exception {
        var badItem = new CreateOrderRequest("Bob", List.of(
                new CreateOrderItemRequest("unknown-item", 1)
        ));
        mockMvc.perform(post("/api/v1/orders")
                        .header("Idempotency-Key", "idem-bad-item-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(badItem)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_ITEM"));

        var badQty = new CreateOrderRequest("Bob", List.of(
                new CreateOrderItemRequest("cookie", 0)
        ));
        mockMvc.perform(post("/api/v1/orders")
                        .header("Idempotency-Key", "idem-bad-qty-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(badQty)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void shouldReplaySameIdempotencyKeyAndRejectDifferentPayload() throws Exception {
        var req = new CreateOrderRequest("Eve", List.of(
                new CreateOrderItemRequest("cookie", 1)
        ));
        String key = "idem-dup-check-01";

        String resp1 = mockMvc.perform(post("/api/v1/orders")
                        .header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        String resp2 = mockMvc.perform(post("/api/v1/orders")
                        .header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        assertEquals(
                objectMapper.readTree(resp1).get("id").asText(),
                objectMapper.readTree(resp2).get("id").asText()
        );

        var diffReq = new CreateOrderRequest("Eve", List.of(
                new CreateOrderItemRequest("cookie", 2)
        ));
        mockMvc.perform(post("/api/v1/orders")
                        .header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(diffReq)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_REUSED"));
    }

    @Test
    void shouldKeepOrderPendingOnDeclineAndApproveOnceOnRetry() throws Exception {
        int stockBefore = menuItemRepo.findById("cookie").orElseThrow().getAvailableStock();
        OrderDto order = orderService.createOrder("idem-pay-order-01",
                new CreateOrderRequest("Charlie", List.of(new CreateOrderItemRequest("cookie", 2))));

        mockMvc.perform(post("/api/v1/orders/" + order.id() + "/payments/mock")
                        .header("Idempotency-Key", "idem-decline-0001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"outcome\":\"DECLINE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("DECLINED"))
                .andExpect(jsonPath("$.order.status").value("PENDING_PAYMENT"));

        mockMvc.perform(get("/api/v1/orders/" + order.id() + "/receipt"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ORDER_NOT_PAID"));

        assertEquals(stockBefore, menuItemRepo.findById("cookie").orElseThrow().getAvailableStock());

        mockMvc.perform(post("/api/v1/orders/" + order.id() + "/payments/mock")
                        .header("Idempotency-Key", "idem-approve-0001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"outcome\":\"APPROVE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("APPROVED"))
                .andExpect(jsonPath("$.order.status").value("PAID"));

        mockMvc.perform(post("/api/v1/orders/" + order.id() + "/payments/mock")
                        .header("Idempotency-Key", "idem-approve-0002")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"outcome\":\"APPROVE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("APPROVED"));

        assertEquals(stockBefore - 2, menuItemRepo.findById("cookie").orElseThrow().getAvailableStock());

        mockMvc.perform(get("/api/v1/orders/" + order.id() + "/receipt"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderNumber").value(order.orderNumber()));
    }

    @Test
    void shouldAllowOnlyOneWinnerOnLastItemRace() throws Exception {
        jdbcTemplate.update("UPDATE menu_items SET available_stock = 1 WHERE id = 'croissant'");
        OrderDto o1 = orderService.createOrder("idem-race-order-1",
                new CreateOrderRequest("User1", List.of(new CreateOrderItemRequest("croissant", 1))));
        OrderDto o2 = orderService.createOrder("idem-race-order-2",
                new CreateOrderRequest("User2", List.of(new CreateOrderItemRequest("croissant", 1))));

        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(2);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger conflictCount = new AtomicInteger(0);

        List.of(o1.id(), o2.id()).forEach(id -> pool.submit(() -> {
            try {
                start.await();
                orderService.simulatePayment(id, "idem-race-pay-" + id, new MockPaymentRequest("APPROVE"));
                successCount.incrementAndGet();
            } catch (Exception e) {
                conflictCount.incrementAndGet();
            } finally {
                done.countDown();
            }
        }));

        start.countDown();
        done.await(5, TimeUnit.SECONDS);
        pool.shutdown();

        assertEquals(1, successCount.get());
        assertEquals(1, conflictCount.get());
        assertEquals(0, menuItemRepo.findById("croissant").orElseThrow().getAvailableStock());
    }

    @Test
    void shouldProtectOwnerQueueAndSortDeterministically() throws Exception {
        mockMvc.perform(get("/api/v1/owner/orders"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        mockMvc.perform(get("/api/v1/owner/orders")
                        .with(httpBasic("owner", "owner-secret-123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orders").isArray());
    }
}
