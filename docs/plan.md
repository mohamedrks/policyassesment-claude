# Insurance Policy API — Implementation Plan

Enterprise plan for the Policy Assistant API. Stack and coding rules are defined in `CLAUDE.md`; this document defines **what** we build and **in what order**.

## Status

Update this section when a phase starts or finishes.

| Phase | Status |
|---|---|
| 0. Foundation | In progress |
| 1. Catalog & parties | Not started |
| 2. Quote & bind | Not started |
| 3. Mid-term changes | Not started |
| 4. Renewals & jobs | Not started |
| 5. Security | Not started |
| 6. Hardening | Not started |

### Open decisions

- [ ] Line of business: motor / home / health / life / travel (drives Phase 2 coverages and rating factors)
- [ ] Identity provider for Phase 5: Keycloak / Entra ID / Okta / other
- [x] Package name: `com.mohamedrks.insurancepolicyassistant` (decided 2026-12-07)
- [ ] Single insurer or multi-tenant (several carriers/brands)

---

## 1. Scope

**In scope (v1):** product catalog, policy holders (parties), quoting, policy issuance (bind), endorsements (mid-term changes), cancellation, renewal, premium calculation, audit trail.

**Out of scope (later):** claims, payments/billing, document/PDF generation, external rating engines. The design leaves seams for these.

---

## 2. Domain Model

```
Product ──< CoverageDefinition          (catalog: what can be sold)
   │
Party (policy holder / insured)
   │
Quote ──────────> Policy ──< PolicyVersion ──< Coverage
                     │              │
                     │              └── Premium (breakdown: base, tax, fees, discounts)
                     ├──< Endorsement   (mid-term change → new PolicyVersion)
                     ├──< Cancellation
                     └──< PolicyEvent   (audit/history: who, what, when)
```

### Key design decisions

| Decision | Why |
|---|---|
| **Policies are immutable; every change creates a new `PolicyVersion`** with effective-from/to dates | Insurers must answer "what was covered on date X?" for claims and regulators |
| **Business policy number** (`POL-2026-000123`) separate from the DB primary key | Customer-facing ID; DB IDs stay internal |
| **Money = `BigDecimal` + currency**; premium stored as a breakdown, not a single total | Tax, fees and pro-rata refunds need the components |
| **Explicit state machine** for policy status | Prevents invalid transitions (e.g. endorsing a cancelled policy) |

### Policy lifecycle

```
QUOTED ──bind──> ISSUED ──(effective date)──> ACTIVE ──> EXPIRED
   │                │                           │  ├──renew──> (new term, ACTIVE)
   └──expire──> QUOTE_EXPIRED                   │  └──endorse──> ACTIVE (new version)
                    └──cancel──> CANCELLED <────┘
                                                └──non-payment──> LAPSED
```

Any transition not shown above is invalid and must be rejected with a business error.

---

## 3. API Design (`/api/v1`)

| Resource | Endpoints |
|---|---|
| Products | `GET /products`, `GET /products/{code}` |
| Parties | `POST /parties`, `GET /parties/{id}`, `PATCH /parties/{id}` |
| Quotes | `POST /quotes` (rates premium), `GET /quotes/{id}`, `POST /quotes/{id}/bind` → creates policy |
| Policies | `GET /policies?status=&holderId=&page=`, `GET /policies/{policyNumber}`, `GET /policies/{policyNumber}/versions`, `GET /policies/{policyNumber}/versions?asOf=2026-03-03` |
| Endorsements | `POST /policies/{policyNumber}/endorsements/preview` (premium delta, no save), `POST /policies/{policyNumber}/endorsements` |
| Cancellation | `POST /policies/{policyNumber}/cancellation/preview` (refund calc), `POST /policies/{policyNumber}/cancellation` |
| Renewal | `POST /policies/{policyNumber}/renewals` |
| History | `GET /policies/{policyNumber}/events` |

### API rules

- **Idempotency:** `Idempotency-Key` header required on create/state-changing POSTs. A retried request returns the original result instead of creating a duplicate.
- **Preview before commit:** every money-affecting action has a `/preview` endpoint so the UI can show the price before the user confirms.
- **Errors:** `ProblemDetail` with business error codes (`POLICY_NOT_ACTIVE`, `ENDORSEMENT_DATE_OUT_OF_TERM`, ...).
- **Concurrency:** entity `@Version` exposed as `ETag`; clients send `If-Match`. Concurrent edits get `409`/`412`.
- **Docs:** OpenAPI spec via springdoc.

---

## 4. Premium Calculation (Rating)

- `PremiumCalculator` interface, one implementation per product, selected by product code.
- Rating factors (base rates, age/risk bands, discounts, tax rates) live in **database tables managed by Flyway**, not in code.
- Endorsements and cancellations use **pro-rata by days**, with an explicit rounding rule: `RoundingMode.HALF_EVEN` to the currency's scale.
- Every premium stores its rating inputs and rate-table version so any price can be reproduced later.

---

## 5. Cross-Cutting Concerns

| Area | Approach |
|---|---|
| **Security** | Spring Security OAuth2 Resource Server (JWT). Roles: `AGENT`, `UNDERWRITER`, `ADMIN`, `CUSTOMER`. Method-level authorization; customers see only their own policies. |
| **Audit** | `PolicyEvent` written in the same transaction as every state change. JPA auditing fills `created_by` / `updated_by`. |
| **PII / privacy** | Collect minimal personal data, mask it in logs, encrypt sensitive fields (national ID, date of birth). Define retention/deletion rules. |
| **Observability** | Actuator health + readiness/liveness probes; Micrometer metrics (quotes/min, bind rate, rating latency); structured JSON logs with correlation ID; OpenTelemetry tracing. |
| **Integration (later)** | Transactional outbox table → publish `PolicyIssued`, `PolicyCancelled`, ... to Kafka/RabbitMQ. |
| **Scheduled jobs** | Daily: expire stale quotes, activate `ISSUED` policies on their effective date, flag policies due for renewal. ShedLock so only one instance runs each job. |
| **Time** | Inject a `java.time.Clock` bean everywhere; never call `LocalDate.now()` directly. Tests use a fixed clock. |

---

## 6. Package Layout

```
com.mohamedrks.insurancepolicyassistant
├── product/        catalog, coverage definitions
├── party/          policy holders
├── quote/          quoting
├── policy/         policy, versions, state machine
├── endorsement/
├── cancellation/
├── rating/         PremiumCalculator + rate tables
├── audit/          PolicyEvent
├── common/         errors, Money, idempotency, pagination
└── config/         security, OpenAPI, Jackson
```

---

## 7. Phased Delivery

### Phase 0 — Foundation
- Rename package from `demo_lab_1`; add `.gitignore` and initialize git
- Datasource config + profiles (`local`, `test`, `prod`); `ddl-auto=validate`
- Global `@RestControllerAdvice` with `ProblemDetail`
- `Money` value type, `Clock` bean
- springdoc OpenAPI
- CI pipeline (build + tests)

**Done when:** app builds, `/actuator/health` is UP, CI is green.

### Phase 1 — Catalog & parties
- `Product`, `CoverageDefinition`, `Party` entities + Flyway migrations
- CRUD endpoints for parties, read endpoints for products

**Done when:** integration tests with Testcontainers pass.

### Phase 2 — Quote & bind
- `PremiumCalculator` interface + one product implementation
- Quote endpoints, bind endpoint, policy-number generator
- Policy state machine

**Done when:** a policy can be quoted and issued end-to-end via the API.

### Phase 3 — Mid-term changes
- `PolicyVersion` with effective dating; `asOf` queries
- Endorsements with preview
- Cancellation with pro-rata refund

**Done when:** lifecycle tests cover every valid and invalid transition.

### Phase 4 — Renewals & jobs
- Renewal flow
- Scheduled jobs with ShedLock

**Done when:** jobs are tested with a fixed `Clock`.

### Phase 5 — Security
- OAuth2 resource server, roles, data-level access for customers

**Done when:** security tests exist for each role.

### Phase 6 — Hardening
- Idempotency keys, ETags, audit events, metrics, rate limiting
- Performance tests, OWASP dependency check

**Done when:** load test and dependency scan pass.

### Later
Outbox + domain events, claims, billing, document generation.
