# Policy Assistant — Team Rules for Claude

These rules apply to all work in this repository. If a rule conflicts with an explicit request, ask before breaking it.

## Implementation Plan

The project follows the phased plan in @docs/plan.md, broken into small tasks in @docs/tasks.md.

- Follow the domain model, API design and lifecycle rules defined in the plan.
- If an implementation needs to deviate from the plan, ask first, then update the plan.
- When a phase starts or is completed, update the **Status** table in `docs/plan.md`.

## Step-by-Step Workflow (mandatory)

The developer wants to understand and approve every change. Never implement several tasks at once.

1. **One task only.** Work on a single task from `docs/tasks.md`, the one the developer names (or the next unchecked one if they say "next"). Never start the following task on your own.
2. **Explain before coding.** Before writing any code, describe:
   - *What* will change: the exact files to create or modify.
   - *Why*: the reason for this task and for the approach.
   - *How*: the key design choices and any alternatives considered.
   Then **stop and wait for explicit approval.**
3. **Implement only what was approved.** Keep the change small. No extra refactoring, features or files beyond the agreed scope. If something else needs changing, mention it and ask.
4. **Verify.** Run `./gradlew build` (or the relevant tests) and report the real result.
5. **Walk through the result.** Explain how the new code works, file by file, in plain language.
6. **Leave changes uncommitted.** Tick the task in `docs/tasks.md` with a short note (decisions made, anything surprising), then stop. The developer reviews the diff in their editor and commits, or explicitly asks Claude to commit.
7. **Branch per task.** Each task is done on its own branch (`feature/…`, `chore/…`, `bugfix/…`) created from an up-to-date `main`, and merged into `main` through a pull request.
8. If a task turns out too big to review in one sitting, propose splitting it before starting.
9. If the developer says "guide me", do not edit files: explain each step and the code to write so they can type it themselves, then review what they wrote.

## Stack

- Java 21, Spring Boot 4.2, Gradle (use the wrapper `./gradlew`, never a global `gradle`)
- Spring Web MVC, Spring Data JPA, Bean Validation, Actuator
- PostgreSQL with Flyway migrations
- Tests: JUnit 5, Spring Boot Test, Testcontainers (PostgreSQL)
- Base package: `com.mohamedrks.insurancepolicyassistant` (do not create new top-level packages elsewhere)

## Commands

```bash
./gradlew build          # compile + run all tests
./gradlew test           # tests only (needs Docker running for Testcontainers)
./gradlew bootTestRun    # run the app locally against a Testcontainers Postgres
./gradlew bootRun        # run the app against the configured datasource
```

Run `./gradlew build` before declaring any task done. Do not mark work complete if tests fail.

## Architecture

Package by feature, layered inside each feature:

```
com.mohamedrks.insurancepolicyassistant
├── policy/
│   ├── PolicyController.java     # REST layer: HTTP mapping, validation, DTO <-> service
│   ├── PolicyService.java        # business logic, transactions
│   ├── PolicyRepository.java     # Spring Data JPA
│   ├── Policy.java               # JPA entity
│   └── dto/                      # request/response records
├── common/                       # shared exceptions, error handling, utilities
└── config/                       # Spring configuration classes
```

- Controllers call services only. Never inject a repository into a controller.
- Business logic lives in services, not in controllers or entities' getters/setters.
- Never expose JPA entities in the REST API. Use DTOs (Java `record`s) for requests and responses.
- Map between entities and DTOs explicitly (static factory methods or a small mapper class). No reflection-based mappers unless agreed.
- Use constructor injection only. No `@Autowired` on fields.
- Keep classes small and focused. Prefer composition over inheritance.

## Coding Standards

- Use Java 21 features where they make code clearer: `record`, `var` for obvious local types, switch expressions, pattern matching, text blocks.
- Classes are `final` by default unless designed for extension (JPA entities excepted).
- No `null` returns from public methods. Return `Optional<T>` for "may be absent" lookups, empty collections for lists.
- No wildcard imports. No unused imports or dead code.
- No `System.out.println` or `printStackTrace()`. Use SLF4J (`private static final Logger log = LoggerFactory.getLogger(...)`).
- Do not catch `Exception` or `Throwable` broadly unless rethrowing or at a top-level boundary.
- Name things for the domain (`PolicyRenewalService`, not `PolicyHelper` / `PolicyUtils`).
- Comments explain *why*, not *what*. Public service methods get a short Javadoc if behavior is non-obvious.

## REST API

- Base path: `/api/v1/...`. Plural resource nouns: `/api/v1/policies/{id}`.
- Use correct status codes: `200` read/update, `201` create (with `Location` header), `204` delete, `400` validation, `404` not found, `409` conflict.
- Validate all input with Bean Validation (`@Valid`, `@NotNull`, `@Size`, ...) on request DTOs.
- Errors are returned as RFC 9457 Problem Details (`ProblemDetail`) from a single `@RestControllerAdvice` in `common/`. Never leak stack traces or internal messages to clients.
- List endpoints must be paginated (`Pageable`). Never return unbounded lists.
- Do not make breaking changes to an existing endpoint; add a new version instead.

## Persistence

- All schema changes go through Flyway: `src/main/resources/db/migration/V{n}__{description}.sql`.
- **Never edit a migration that has already been committed.** Add a new one.
- Set `spring.jpa.hibernate.ddl-auto=validate`. Hibernate must never create or alter the schema.
- Use `@Transactional` on service methods, not on controllers or repositories. Mark read-only methods `@Transactional(readOnly = true)`.
- Default to `FetchType.LAZY` for associations. Watch for N+1 queries; use fetch joins or entity graphs where needed.
- Use `BigDecimal` for money, never `double`/`float`. Use `java.time` types (`Instant`, `LocalDate`), never `java.util.Date`.
- Entities include audit columns: `created_at`, `updated_at` (and `created_by`, `updated_by` once auth exists).
- Use optimistic locking (`@Version`) on entities that can be updated concurrently.

## Testing

- Every new feature or bug fix comes with tests. Bug fixes include a test that fails without the fix.
- Unit tests for service logic (plain JUnit + Mockito, no Spring context).
- Slice tests for web layer (`@WebMvcTest`) and repositories (`@DataJpaTest` with Testcontainers).
- Integration tests use `@SpringBootTest` + `TestcontainersConfiguration`. Never use H2 or another in-memory DB as a Postgres substitute.
- Test names describe behavior: `shouldReturn404WhenPolicyDoesNotExist()`.
- Do not delete, skip (`@Disabled`), or weaken a failing test to make the build pass.

## Security

- Never commit secrets, passwords, API keys, or tokens. Use environment variables or externalized config (`${DB_PASSWORD}`).
- Never log personal data (names, emails, policy holder details, IDs that identify a person) or credentials.
- Use parameterized queries / Spring Data methods only. No string-concatenated SQL or JPQL.
- Only expose safe Actuator endpoints (`health`, `info`) publicly. Everything else stays internal.
- Do not add a new dependency without stating why and checking it is actively maintained.

## Configuration

- `application.properties` holds defaults only. Environment-specific values come from profiles (`application-{profile}.properties`) or environment variables.
- Use `@ConfigurationProperties` records for grouped settings instead of scattered `@Value` fields.

## Git & Workflow

- Do not commit or push unless asked.
- Branch names: `feature/<short-description>`, `bugfix/<short-description>`, `chore/<short-description>`.
- Commit messages: imperative mood, short summary line (≤ 72 chars), e.g. `Add policy renewal endpoint`.
- Keep changes focused. Do not reformat or refactor unrelated code in the same change.
- Never commit `build/`, `bin/`, `.gradle/`, IDE files, or `.env` files.

## General Working Habits

- Read the relevant existing code before changing it; follow the patterns already in use.
- Every task includes its tests in the same step.
- Report anything left undone or uncertain.
