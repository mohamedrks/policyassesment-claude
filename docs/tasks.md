# Task Breakdown

Small, reviewable steps to deliver `docs/plan.md`. Each task should be a change a person can read and understand in one sitting (roughly 1–3 files, one concept).

**Rules**
- Work on exactly one task at a time, in order, and only after approval.
- Tick the checkbox and fill in **Notes** when a task is done (what was decided, anything surprising).
- Phases 2+ are outlined only. Break them into detailed tasks when the previous phase is finished, because earlier work and open decisions will shape them.

**Status legend:** `[ ]` not started · `[~]` in progress · `[x]` done · `[!]` blocked

---

## Phase 0 — Foundation

### [x] 0.1 Initialize git and `.gitignore`
- **What:** `git init`, add a `.gitignore` for Gradle, IDE and OS files, first commit of the generated skeleton.
- **Why:** Every later step needs a clean history so each change can be reviewed and reverted on its own.
- **How:** Ignore `build/`, `bin/`, `.gradle/`, `.idea/`, `.vscode/`, `*.iml`, `.DS_Store`, `.env`. Keep `gradle/wrapper/gradle-wrapper.jar` tracked.
- **Done when:** `git status` is clean and build output is not tracked.
- **Notes:** Default branch is `main`. `bin/` is ignored because the VS Code Java extension compiles there. `.vscode/` fully ignored for now; un-ignore specific files later if the team wants shared settings. Git identity set globally on the dev machine.

### [x] 0.2 Rename project and base package
- **What:** Rename `demo_lab_1` → `insurancepolicyassistant` in `settings.gradle`, `group` in `build.gradle`, base package, main class (`InsurancePolicyAssistantApplication`), test classes, `spring.application.name`.
- **Why:** The generated names leak into logs, metrics and packages; renaming later touches every file.
- **How:** Move source folders, update `package` statements and imports, update `CLAUDE.md` base-package line.
- **Done when:** `./gradlew build` passes and no source file mentions `demo_lab_1`.
- **Notes:** Package `com.mohamedrks.insurancepolicyassistant`, group `com.mohamedrks`, project/app name `insurancepolicyassistant`. Files moved with `git mv` so history follows renames. Built on branch `chore/rename-package`. Jar is now `insurancepolicyassistant-0.0.1-SNAPSHOT.jar`.

### [ ] 0.3 Local PostgreSQL and datasource configuration
- **What:** A `compose.yaml` with PostgreSQL for local development; datasource settings read from environment variables.
- **Why:** The app currently has no database to start against outside of tests.
- **How:** `compose.yaml` with a pinned Postgres version (not `latest`); `application.properties` uses `${DB_URL}`, `${DB_USERNAME}`, `${DB_PASSWORD}` with local defaults in an `application-local.properties`. Also pin the Testcontainers image to the same version.
- **Done when:** `docker compose up` + `./gradlew bootRun --args='--spring.profiles.active=local'` starts the app.
- **Notes:**

### [ ] 0.4 JPA and Flyway settings
- **What:** `spring.jpa.hibernate.ddl-auto=validate`, `spring.jpa.open-in-view=false`, confirm Flyway location `db/migration`.
- **Why:** Schema is owned by Flyway only; open-in-view hides lazy-loading problems and holds DB connections too long.
- **How:** Properties only; create the empty `src/main/resources/db/migration/` folder.
- **Done when:** App starts and the `contextLoads` test passes.
- **Notes:**

### [ ] 0.5 Actuator exposure
- **What:** Expose only `health` and `info`; enable liveness/readiness probes.
- **Why:** Other actuator endpoints (env, beans, heapdump) leak internal details.
- **How:** `management.endpoints.web.exposure.include=health,info`, `management.endpoint.health.probes.enabled=true`.
- **Done when:** `/actuator/health` is UP and `/actuator/env` returns 404.
- **Notes:**

### [ ] 0.6 `Clock` bean
- **What:** A `ClockConfig` that provides `Clock.systemUTC()` as a bean.
- **Why:** Policy dates (expiry, activation, pro-rata) must be testable with a fixed time.
- **How:** `config/ClockConfig.java`; document the rule "inject `Clock`, never call `now()` without it".
- **Done when:** Bean exists and a test can override it with `Clock.fixed(...)`.
- **Notes:**

### [ ] 0.7 `Money` value type
- **What:** An immutable `Money` record (`BigDecimal amount`, `Currency currency`) with `add`, `subtract`, `multiply`, rounding to the currency scale with `HALF_EVEN`.
- **Why:** Every premium, tax and refund uses it; getting rounding right once avoids bugs everywhere.
- **How:** `common/money/Money.java`; reject mixed-currency arithmetic; plain JUnit tests.
- **Done when:** Unit tests cover addition, rounding, and currency mismatch.
- **Notes:**

### [ ] 0.8 Global error handling
- **What:** A `BusinessException` (with an error code) and a `@RestControllerAdvice` returning `ProblemDetail`.
- **Why:** All endpoints must return the same error format and never leak stack traces.
- **How:** `common/error/`; handle validation errors (400), not found (404), business rule violations (409/422), and a catch-all (500 with a generic message).
- **Done when:** `@WebMvcTest` tests with a test controller verify each error shape.
- **Notes:**

### [ ] 0.9 OpenAPI documentation
- **What:** Add springdoc (version compatible with Spring Boot 4) and basic API info.
- **Why:** The API contract must be visible and reviewable from the first endpoint.
- **How:** Dependency in `build.gradle`; `config/OpenApiConfig.java` with title/version.
- **Done when:** `/v3/api-docs` and Swagger UI load locally.
- **Notes:**

### [ ] 0.10 CI pipeline
- **What:** A CI workflow that runs `./gradlew build` on every push and pull request.
- **Why:** Tests that only run on one laptop don't protect the main branch.
- **How:** GitHub Actions (or the CI your team uses), JDK 21, Gradle cache; Docker available for Testcontainers.
- **Done when:** A pushed branch shows a green build.
- **Notes:**

---

## Phase 1 — Catalog & Parties

### [ ] 1.1 Auditable base entity
- **What:** A `@MappedSuperclass` with `id`, `version` (`@Version`), `createdAt`, `updatedAt`; enable JPA auditing.
- **Why:** Every entity needs the same audit and optimistic-locking columns.
- **How:** `common/persistence/AuditableEntity.java`; `@EnableJpaAuditing` with a `DateTimeProvider` backed by the `Clock` bean.
- **Done when:** Compiles; used by the first entity in 1.2.
- **Notes:**

### [ ] 1.2 Product table and entity
- **What:** Flyway `V1__create_product.sql` and `Product` entity (code, name, line of business, active flag).
- **Why:** Products define what can be sold; everything else references them.
- **How:** `product/Product.java`; unique constraint on `code`.
- **Done when:** App starts with `ddl-auto=validate` (proves entity matches schema).
- **Notes:**

### [ ] 1.3 Coverage definition table and entity
- **What:** `V2__create_coverage_definition.sql` and `CoverageDefinition` entity (code, name, mandatory flag, min/max limit) linked to `Product`.
- **Why:** Products are made of coverages; quotes pick from them.
- **How:** `@ManyToOne(fetch = LAZY)` to `Product`; foreign key + index in SQL.
- **Done when:** App starts with schema validation.
- **Notes:**

### [ ] 1.4 Product seed data
- **What:** `V3__seed_products.sql` inserting one product with its coverages.
- **Why:** Gives the API something real to return and test against.
- **How:** Product chosen per the line-of-business decision.
- **Done when:** Rows exist after startup.
- **Notes:**

### [ ] 1.5 Product repository test
- **What:** `ProductRepository` + `@DataJpaTest` with Testcontainers.
- **Why:** Proves mappings and queries work against real PostgreSQL.
- **How:** `findByCode`, fetch coverages without N+1.
- **Done when:** Repository tests pass.
- **Notes:**

### [ ] 1.6 Product service and DTOs
- **What:** `ProductService` (read-only) + `ProductResponse` / `CoverageDefinitionResponse` records.
- **Why:** Keeps entities out of the API and business logic out of controllers.
- **How:** `@Transactional(readOnly = true)`; throw not-found `BusinessException`; Mockito unit tests.
- **Done when:** Unit tests pass.
- **Notes:**

### [ ] 1.7 Product endpoints
- **What:** `GET /api/v1/products` (paginated) and `GET /api/v1/products/{code}`.
- **Why:** First public API surface.
- **How:** `ProductController`; `@WebMvcTest` for 200 and 404.
- **Done when:** Web tests pass and endpoints appear in Swagger UI.
- **Notes:**

### [ ] 1.8 Party table and entity
- **What:** `V4__create_party.sql` and `Party` entity (type person/company, names, date of birth, email, phone, address).
- **Why:** Policies need a holder.
- **How:** Keep PII minimal; note which fields need encryption later (Phase 6).
- **Done when:** App starts with schema validation.
- **Notes:**

### [ ] 1.9 Party create and read
- **What:** `PartyService` + DTOs + `POST /api/v1/parties`, `GET /api/v1/parties/{id}`.
- **Why:** Lets clients register policy holders.
- **How:** Bean Validation on the request record; `201` with `Location` header.
- **Done when:** Unit + web tests pass, including validation errors.
- **Notes:**

### [ ] 1.10 Party update
- **What:** `PATCH /api/v1/parties/{id}` with optimistic locking.
- **Why:** Holder details change; concurrent edits must not overwrite each other.
- **How:** `ETag` / `If-Match` from `@Version`; `412` on mismatch.
- **Done when:** Tests cover success and version conflict.
- **Notes:**

### [ ] 1.11 Phase 1 integration test
- **What:** `@SpringBootTest` test: list products, create party, read it back, update it.
- **Why:** Proves all layers work together against real PostgreSQL.
- **How:** Uses `TestcontainersConfiguration`.
- **Done when:** Test passes in CI; plan status updated.
- **Notes:**

---

## Phase 2 — Quote & Bind (outline)

- 2.x Rating tables migration + `PremiumCalculator` interface
- 2.x First product calculator + unit tests
- 2.x `Quote` entity, create quote, quote expiry
- 2.x Policy number generator
- 2.x `Policy` + `PolicyVersion` + `Coverage` entities
- 2.x Policy state machine + tests for every transition
- 2.x Bind endpoint (quote → policy)
- 2.x Policy read and search endpoints

## Phase 3 — Mid-term Changes (outline)

- 3.x `asOf` version lookup
- 3.x Pro-rata calculation utility
- 3.x Endorsement preview → endorsement commit
- 3.x Cancellation preview → cancellation commit
- 3.x `PolicyEvent` history endpoint

## Phase 4 — Renewals & Jobs (outline)

- 4.x Renewal flow
- 4.x ShedLock setup
- 4.x Jobs: expire quotes, activate policies, flag renewals

## Phase 5 — Security (outline)

- 5.x Resource server + JWT config
- 5.x Role-based endpoint access
- 5.x Customer can only see own data
- 5.x Fill `created_by` / `updated_by` from the authenticated user

## Phase 6 — Hardening (outline)

- 6.x Idempotency-Key support
- 6.x Field encryption for sensitive PII
- 6.x Custom metrics, correlation IDs, JSON logs
- 6.x Rate limiting
- 6.x Load test, OWASP dependency check
