# Java concepts map

Where to find each Java and Spring idea in this code base — useful if you are learning Java and want to see the concept
in a real program. Paths are under `backend/src/main/java/com/smartstudy/` unless they start with `backend/`.

## Core Java (Java 21)

| Concept | Where to look | What it does there |
|---|---|---|
| **Records** (immutable data classes) | `*/dto/*.java`, `system/SystemStatus.java`, `practice/PracticeService.StartRequest`, `mastery/MasteryChangedEvent.java` (about 100 records in all) | Request/response shapes and events: fields, constructor, `equals`/`hashCode` and `toString` for free. |
| **Enums with behaviour** | `mastery/MasteryState.java`, `ai/AiFeature.java` | Fixed sets of values; `MasteryState.STRONG` groups states. |
| **`EnumMap`** | `mastery/MasteryEngine.java` (transition table), `planner/ExamPlanService.java` | A fast map whose keys are enum values — the mastery state machine is a table, not a tangle of `if`s. |
| **Switch expressions** (`case X -> …`) | `motivation/BadgeService.java`, `intelligence/NextActivityService.java` (lane priority), `mastery/KnowledgeService.nextStep` | A `switch` that returns a value and cannot forget a case. |
| **Text blocks** (`"""…"""`) | every `*Repository.java` | Multi-line SQL that stays readable. |
| **`Optional`** | `user/repository/UserRepository.findByEmail`, `security/CurrentUser.java` | "Maybe a value" without `null`; `.orElseThrow(...)` turns "not found" into a 404. |
| **Streams and collectors** | `mastery/KnowledgeService.java` (`Collectors.groupingBy`), `practice/eval/*` | Filtering, mapping and grouping collections. |
| **Collections and algorithms** | `common/graph/Dag.java`, `mastery/DependencyGraph.java` | Depth-first search for cycle detection, Kahn's topological sort with an `ArrayDeque`, breadth-first ancestors/descendants, a `PriorityQueue` for stable ordering. |
| **Interfaces + several implementations** | `ai/AiProvider.java` → `AnthropicProvider`, `OpenAiCompatibleProvider`, `DisabledAiProvider`; `practice/code/CodeRunner` → `Judge0CodeRunner`, `DisabledCodeRunner` | Swap a whole integration by configuration; the rest of the code does not change. |
| **`java.time`** | `common/time/UserTimeService.java`, `user/service/UserCalendar.java` | Times stored in UTC (`Instant`), "today" computed in each student's own time zone (`ZoneId`, `LocalDate`). |
| **`Clock` injection** | `auth/service/AuthService.java`, `ai/AiGateway.java`; tests in `backend/src/test/.../planner/ExamPlannerTest.java` | Code asks a `Clock` for "now", so tests can fix the date and stay repeatable. |
| **`java.net.http.HttpClient`** | `ai/HttpProviderSupport.java`, `practice/code/Judge0CodeRunner.java` | Plain HTTP calls to the AI provider and Judge0, no vendor SDK. |
| **Exceptions as a hierarchy** | `common/exception/AppException.java` and its subclasses (`NotFoundException`, `ValidationException`, `ConflictException`, `ComingLaterException` …) | Each carries an HTTP status and a machine-readable `code`. |
| **Virtual threads** | `backend/src/main/resources/application.yml` (`spring.threads.virtual.enabled`) | Each web request runs on a cheap virtual thread (Java 21). |
| **Concurrency-safe maps** | `common/security/LoginRateLimiter.java`, `ai/AiGateway.java` (per-user request windows) | Counting attempts from many requests at once. |

## Design patterns

| Pattern | Where | Why |
|---|---|---|
| **Strategy + Factory** | `practice/eval/QuestionEvaluator.java` (one class per question type), `practice/eval/EvaluatorFactory.java` | Grading MCQ, numerical, fill-in, ordering, journal entries, rubric and code answers — each rule set is separate and unit-tested. |
| **Repository** | `common/jdbc/BaseJdbcRepository.java` and every `*Repository.java` | All SQL lives in one layer; services never write SQL. |
| **Template method / helpers** | `BaseJdbcRepository` (`queryOne`, `updateWithVersion`), `common/jdbc/JsonbSupport.java`, `common/jdbc/SqlBuilder.java` | Shared JDBC plumbing: row mapping, optimistic locking, JSON columns, an allow-list for `ORDER BY`. |
| **Observer (events)** | `practice/AttemptGradedEvent.java` → `mastery/MasteryService` (`@EventListener`, same transaction); `motivation/MotivationListener` and `planner/MasteryReplanListener` (`@TransactionalEventListener`, after commit) | Grading does not know about XP or plans; listeners react. Mastery must agree with the attempt, so it runs inside the transaction; XP may run just after. |
| **State machine** | `mastery/MasteryEngine.java` | Seven knowledge states with explicit, exhaustively tested transitions. |
| **Gateway / facade** | `ai/AiGateway.java` | One door for every AI call: rate limit, budgets, retry, usage log, JSON repair. |
| **Adapter** | `ai/AnthropicProvider.java`, `ai/OpenAiCompatibleProvider.java` | Translate one internal request shape into each provider's HTTP format. |
| **Null object** | `ai/DisabledAiProvider.java`, `practice/code/DisabledCodeRunner.java` | "Not configured" is a real object with honest answers, not `null` checks everywhere. |

## Spring Boot and Spring JDBC

| Concept | Where | Notes |
|---|---|---|
| Dependency injection by constructor | every `@Service`, `@Repository`, `@RestController` | No field injection; easy to test. |
| `@ConfigurationProperties` records | `common/config/AppProperties.java`, `common/config/AiProperties.java` | Type-safe settings bound from `application.yml` / `.env`. |
| Profiles | `backend/src/main/resources/application-{dev,prod,demo,test}.yml` | Different settings per environment; the AI stub exists only in tests. |
| `NamedParameterJdbcTemplate` | every repository | SQL with `:named` parameters — never string concatenation of user input. |
| Transactions (`@Transactional`) | `document/ExtractionService.confirm` (all-or-nothing confirm), `account/AccountService` (delete account) | Rolled back as a whole on any error; tested in `ConfirmRollbackIntegrationTest`. |
| Optimistic locking | `BaseJdbcRepository.updateWithVersion` + `If-Match` header | Two tabs editing the same exam → the second gets `409 CONFLICT_VERSION`. |
| Flyway migrations | `backend/src/main/resources/db/migration/V1…V11` | Versioned SQL; never edit an applied file. |
| Spring Security | `common/security/SecurityConfig.java` | Sessions in PostgreSQL, CSRF for a single-page app, JSON 401/403, BCrypt. |
| Global error handling | `common/exception/GlobalExceptionHandler.java` | Every error becomes an RFC 7807 Problem Details JSON with `code`, `errors[]`, `traceId`. |
| Bean Validation | request DTOs (`@NotBlank`, `@Size`, `@Pattern` …) | Field errors come back to the form. |
| Scheduling | `planner/MissedSessionSweeper.java` (`@Scheduled`) | Hourly check for study sessions missed yesterday. |
| Server-Sent Events | `companion/` (streaming tutor replies) | The answer appears piece by piece. |
| `ApplicationRunner` seed loaders | `seed/StudioSeedLoader.java`, `demo/DemoDataLoader.java` | Idempotent loading of curated lessons and (demo profile only) sample data. |

## Tests

| Kind | Example | Tools |
|---|---|---|
| Pure unit tests with a fixed clock | `planner/ExamPlannerTest`, `mastery/MasteryEngineTest`, `practice/EvaluatorsTest` | JUnit 5, AssertJ |
| Integration tests against a real PostgreSQL | `*IntegrationTest` (base class `support/IntegrationTestBase`) | Testcontainers, MockMvc, Spring Security Test |
| Security and isolation | `common/CrossUserIsolationIntegrationTest`, `common/SecurityIntegrationTest`, `auth/AuthIntegrationTest` | — |
