# Coffee Shop Order & Checkout API (Senior Backend Slice)

Modular monolithic HTTP API implementing the Order and Checkout slice defined in `openapi-draft.yaml` and `01_Shared_Coffee_Shop_Specification_v1_1.docx`.

## Tech Stack
- Java 17, Spring Boot 3.3, Spring Data JPA, Spring Security (HTTP Basic for demo)
- H2 embedded transactional database (PostgreSQL compatibility mode)
- JUnit 5, MockMvc

## Quick Start

### Option 1: Docker Compose (Recommended)
```bash
docker compose up --build
```

### Option 2: Maven Local Run
```bash
mvn spring-boot:run
```

### Run Automated Tests
```bash
mvn test
```

## Sample HTTP Requests

### 1. Get Menu
```bash
curl -s http://localhost:8080/api/v1/menu
```

### 2. Create Order (2 Cappuccinos + 1 Croissant -> subtotal 1250, discount 100, total 1150)
```bash
curl -i -X POST http://localhost:8080/api/v1/orders \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: idem-order-0001" \
  -d '{"customerName":"Alex","items":[{"itemId":"cappuccino","quantity":2},{"itemId":"croissant","quantity":1}]}'
```

### 3. Simulate Payment (APPROVE / DECLINE)
```bash
curl -i -X POST http://localhost:8080/api/v1/orders/{orderId}/payments/mock \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: idem-pay-0001" \
  -d '{"outcome":"APPROVE"}'
```

### 4. Get Receipt (Only available after PAID)
```bash
curl -i http://localhost:8080/api/v1/orders/{orderId}/receipt
```

### 5. Owner Paid Queue (Local demo credentials: `owner` / `owner-secret-123`)
```bash
curl -i -u owner:owner-secret-123 http://localhost:8080/api/v1/owner/orders
```

## Design Decisions & Limitations
- **Money**: All prices use `long` integer minor units (cents). Floating-point arithmetic is strictly prohibited.
- **Price Snapshot**: Order lines capture item name and unit price at creation time.
- **Idempotency**: Scoped per endpoint (`CREATE_ORDER`, `PAYMENT:{orderId}`) with SHA-256 request payload hashing. Reusing a key with a mismatched body returns `409 IDEMPOTENCY_KEY_REUSED`.
- **Concurrency**: Order payment uses `SELECT ... FOR UPDATE` (`PESSIMISTIC_WRITE`) on the order row plus deterministic ascending `itemId` conditional stock updates (`WHERE available_stock >= :qty`) to prevent deadlocks and negative inventory.
- **Demo Shortcut**: Uses H2 in-memory DB and in-memory BCrypt-encoded HTTP Basic auth for local evaluation. Production deployments should use PostgreSQL, Flyway migrations, TLS, and externalized secret management.
