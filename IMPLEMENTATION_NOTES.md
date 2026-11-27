# Implementation Notes — Wallets Service

Summary of the implemented solution, architectural and domain design decisions, testing strategy, local execution instructions, and discussion points for the remaining operations (`spend`, `refund`, and transaction history) in a high-availability microservices context.

---

## 1. Implemented Scope & API

- **`GET /wallets/{walletId}`**: Retrieves wallet details (`id`, `balance`, `currency`, `status`, `createdAt`, `updatedAt`) via `WalletQueryService`, returning `200 OK` (`WalletResponse`) or `404 Not Found` (`ProblemDetail`) when the wallet does not exist.
- **`POST /wallets/{walletId}/top-ups`**: Processes credit-card top-ups via `WalletTopUpService` and `StripeService`, requiring a non-blank `Idempotency-Key` header and validating the request payload (`TopUpRequest`), returning `201 Created` (`TopUpResponse`).
- **Centralized Error Handling (`GlobalExceptionHandler`)**: Translates validation errors (`MethodArgumentNotValidException`, `ConstraintViolationException`), missing headers (`MissingRequestHeaderException`), invalid arguments/UUIDs, domain state conflicts (`IllegalStateException`), optimistic locking collisions (`ObjectOptimisticLockingFailureException`), and payment errors (`StripeAmountTooSmallException`, `StripeServiceException`) into RFC 7807 `ProblemDetail` responses without leaking sensitive card details in logs.

---

## 2. Domain Model & Architectural Decisions

- **Monetary Precision (`BigDecimal`)**: Monetary amounts and wallet balances use `BigDecimal` (`precision = 19, scale = 4`) across the domain, persistence, and API layers to avoid floating-point rounding errors.
- **Records for DTOs vs. Classes for JPA Entities**:
  - API DTOs (`WalletResponse`, `TopUpRequest`, `TopUpResponse`) are Java `record`s for immutability and concise HTTP/JSON contracts.
  - `Wallet` and `WalletTransaction` are JPA entities with protected no-arg constructors, `@Version` optimistic locking on `Wallet`, and encapsulated domain mutations (`wallet.credit(...)`) that enforce active status and positive amounts.
- **Idempotency & Immutable Ledger (`Idempotency-Key` Rationale)**:
  - Every completed top-up persists an immutable `WalletTransaction` (`TOP_UP`, `COMPLETED`, `balanceBefore`, `balanceAfter`, external payment ID, and `idempotencyKey`).
  - Replaying a request with an existing `Idempotency-Key` returns the previously recorded transaction without re-charging `StripeService` or double-crediting the balance, backed by a unique database constraint and `DataIntegrityViolationException` recovery under concurrent retries.
  - **Why `Idempotency-Key` over other mechanisms alone**:
    - *Network retries & timeouts*: Protects against duplicate charges or balance credits when clients, proxies, or load balancers retry after a timeout or lost response, while still allowing distinct top-up intents (even for the same amount or wallet) when a new key is sent.
    - *Why `BigDecimal` and payload validation are not enough*: They prevent rounding or malformed payloads, but cannot distinguish a retry of an already-processed charge from a legitimate new top-up with identical fields.
    - *Why `@Version` alone is not enough*: Optimistic locking on `Wallet` prevents lost updates under concurrent balance mutations, but if a retry arrives after the first top-up already committed, re-running the charge logic would credit the wallet a second time; `Idempotency-Key` short-circuits the operation deterministically before charging `StripeService`.
    - *Why an immutable ledger alone is not enough*: Persisting `WalletTransaction` records provides auditability and balance snapshots (`balanceBefore` / `balanceAfter`), but an explicit idempotency key with a `UNIQUE` constraint is required to correlate retries and handle concurrent duplicates safely.
- **Failure Isolation with `StripeService`**:
  - When `StripeService` rejects a charge (such as an amount less than `10.00` returning HTTP `422` from the simulator, mapped to `StripeAmountTooSmallException` -> `400 Bad Request`) or fails unexpectedly (`StripeServiceException` -> `502 Bad Gateway`), transactional rollback ensures the wallet balance is not mutated and no completed ledger entry is persisted.
- **Profile-Scoped Local Seeding (`DevDataInitializer` on `develop`)**:
  - Because the specification does not require a wallet-creation endpoint and the in-memory H2 database starts empty, `DevDataInitializer` (placed in the main wallet service under `com.playtomic.tests.wallet.config`, **not** inside the separate `stripe-simulator` Maven project, and annotated with `@Profile("develop")`) seeds an initial sample wallet (for example, `50.0000 EUR`) when running the application locally while keeping automated tests starting from an empty database.

---

## 3. Testing Strategy

- **Domain & Unit Tests**:
  - `WalletDomainTest`: Verifies initial balance validation, credit operations, and status guards (`ACTIVE` vs. non-active states).
  - `WalletTopUpServiceTest`: Verifies top-up orchestration, idempotent retries without duplicate Stripe charges, failure handling, and concurrent idempotency key collisions using mocked collaborators.
  - `StripeServiceTest`: Verifies HTTP communication and error translation against `MockRestServiceServer`.
- **Web Slice Tests**:
  - `WalletControllerTest` (`@WebMvcTest` + `MockMvc`): Verifies HTTP status codes, header/body validation, and `ProblemDetail` error responses.
- **Repository & Integration Tests**:
  - `WalletRepositoryTest`, `WalletTopUpIntegrationTest`, `WalletConcurrencyIntegrationTest`, and `WalletApplicationIT`: Verify JPA mappings, end-to-end transactional idempotency in H2, rollback on payment failure, and `ObjectOptimisticLockingFailureException` when concurrent updates clash on `@Version`.

---

## 4. Running Locally & Manual Verification

1. **Start the Stripe simulator (Docker)** on port `11111` (rejects amounts less than `10.00` with HTTP `422`):
   - Ensure the container daemon/runtime is running and healthy before building or starting the container.
   - From the repository root:
     ```bash
     docker build -t stripe-simulator stripe-simulator
     docker run -d --name stripe-simulator -p 11111:11111 stripe-simulator
     ```
   - Or from inside `stripe-simulator/`:
     ```bash
     docker build -t stripe-simulator .
     docker run -d --name stripe-simulator -p 11111:11111 stripe-simulator
     ```
   - *(Fallback without Docker during local troubleshooting)*: Run `mvn spring-boot:run` inside `stripe-simulator/`, which starts directly on port `11111`.
2. **Start the Wallets Service with the `develop` profile**:
   - Run the main service from the repository root with profile `develop` active so `DevDataInitializer` seeds the sample wallet and logs its generated UUID (`id`) and initial balance (`50.0000 EUR`).
3. **Postman Collection Setup & End-to-End Verification**:
   - Copy the wallet `id` (UUID) logged by `DevDataInitializer` at startup and replace the wallet ID variable/placeholder in the Postman collection/environment before running requests (since the database starts empty on each restart and generates a new ID unless fixed/read from the log).
   - **`GET /wallets/{walletId}`**: Run the get-wallet request with the seeded wallet ID to confirm `200 OK` and the initial `50.0000` `EUR` balance.
   - **`POST /wallets/{walletId}/top-ups` (valid charge)**: Run the top-up request with a valid amount (for example, `25.00`) and an `Idempotency-Key` header, confirming `201 Created` and the updated wallet balance.
   - **`POST /wallets/{walletId}/top-ups` (idempotent retry)**: Re-run the exact same request with the same `Idempotency-Key` and verify the idempotent response without double-charging or double-crediting the balance.
   - **`POST /wallets/{walletId}/top-ups` (rejected charge)**: Run a top-up below the simulator threshold (for example, `5.00`) with a new `Idempotency-Key` and verify the error `ProblemDetail` response while the wallet balance remains unchanged.

---

## 5. Design Notes for Interview Discussion (`spend`, `refund`, `history`)

### Spending Balance (`spend`)
- Validate `ACTIVE` wallet status, positive amount, and `balance` greater than or equal to `amount`; reject insufficient funds with a domain exception mapped to `422 Unprocessable Entity` or `409 Conflict`.
- Atomically debit `balance` and persist an immutable `CHARGE` `WalletTransaction` (`balanceBefore`, `balanceAfter`, `idempotencyKey`, and business reference such as `orderId`/`bookingId`).
- Combine `@Version` optimistic locking (with bounded retries or `409 Conflict`), a database `CHECK (balance >= 0)` constraint, and pessimistic locking (`PESSIMISTIC_WRITE`) where contention on a single wallet is high. Avoid distributed 2PC across microservices by using explicit reservation states or compensating `REFUND` transactions.

### Refunding Purchases (`refund`)
- Verify the original `CHARGE` transaction is `COMPLETED`, belongs to the target wallet, and has remaining refundable amount (supporting full and partial refunds without exceeding the original charge).
- Persist a `REFUND` `WalletTransaction` linked to the original charge with its own `idempotencyKey`, crediting the wallet balance and modeling intermediate states (`PENDING` / `COMPLETED` / `FAILED`) if external payment provider refunds are involved.

### Transaction History (`history`)
- Query by `walletId` with optional filters (`type`, `status`, date range), deterministic ordering (`createdAt DESC, id DESC`), and bounded page sizes or cursor pagination.
- Index `wallet_transactions (wallet_id, created_at DESC)` alongside the `UNIQUE` constraint on `idempotency_key`, and publish domain events after commit if read/reporting scale warrants dedicated read models.