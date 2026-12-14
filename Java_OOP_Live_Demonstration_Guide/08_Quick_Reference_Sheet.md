# 08 — Quick Reference Sheet

Java paths start with `backend/src/main/java/com/smartstudy/`. Press **Ctrl + P** in VS Code, type the class name, then press **Ctrl + G** and type the line number.

## The four OOP concepts

| Concept | File to open | Code to highlight | One-line explanation |
|---|---|---|---|
| **Encapsulation** | `common/exception/AppException.java` | Lines 14–15 `private final status, code`; lines 29–35 getters; no setters | Data is private and read-only from outside; access only through getters |
| Encapsulation (extra) | `common/exception/ValidationException.java` | Line 20 `List.copyOf(fieldErrors)` | Stores an unmodifiable copy so nobody can change the list from outside |
| Encapsulation (extra) | `user/model/User.java` | Line 46 `public record User(...)` | A record is automatically private + final with accessors and no setters |
| **Inheritance** | `common/exception/NotFoundException.java` | Line 9 `extends AppException`; line 11 `super(...)`; line 14 `@Override` | The child reuses the parent's fields and methods and overrides `getTitle()` |
| Inheritance (extra) | `user/repository/UserRepository.java` | Line 23 `extends BaseJdbcRepository<User, UUID>`; line 30 `super(...)`; line 52 `queryOne` | The repository inherits JDBC helper methods |
| Inheritance (extra) | `planner/ExamPlanner.java` / `SkillPlanner.java` | Line 39 / line 27 `extends AbstractPlanner<...>` | Two planners share one parent |
| **Polymorphism (runtime)** | `practice/eval/EvaluatorFactory.java` → `practice/PracticeService.java` | Factory lines 11–17 `List<QuestionEvaluator>`; service line 440 `evaluators.forType(...).evaluate(...)` | One call, nine behaviours, chosen at runtime |
| Polymorphism (runtime) | `ai/AiConfig.java` → `ai/AiGateway.java` | AiConfig lines 13–19 return different `new ...Provider`; AiGateway line 74 `provider.complete(...)` | The same call runs Disabled, Anthropic or OpenAI code |
| Polymorphism (overriding) | `common/exception/GlobalExceptionHandler.java` | Line 37 `handleApp(AppException ex)`; line 43 `ex.getTitle()` | Parent-type variable, child's method runs |
| Polymorphism (overloading) | `ai/AiGateway.java` | Lines 82, 87, 92: three `completeJson(...)` | Same name, different parameters |
| **Abstraction (interface)** | `ai/AiProvider.java` | Line 9 `public interface AiProvider`; lines 11–21 method declarations | Shows *what* an AI provider does, hides *how* |
| Abstraction (abstract class) | `common/jdbc/BaseJdbcRepository.java` | Line 29 `public abstract class BaseJdbcRepository<T, ID>`; lines 44–47 | Hides JDBC details from the child repositories |
| Abstraction (abstract methods) | `planner/AbstractPlanner.java` | Line 19 `public final PlanResult plan`; lines 25, 27 `protected abstract` | Template Method: fixed steps, children fill in the details |
| Abstraction (abstract class + interface) | `ai/HttpProviderSupport.java` | Line 19 `abstract class ... implements AiProvider`; line 38 `abstract authorize` | Shared HTTP code; each vendor supplies only its auth header |

## Other Java concepts

| Concept | File to open | Code to highlight | One-line explanation |
|---|---|---|---|
| `main` method | `SmartStudyApplication.java` | Line 21 | Program entry point; starts Spring Boot |
| Packages / imports | `user/repository/UserRepository.java` | Lines 1–16 | Code organised by feature; imports bring in other classes |
| Constructor + injection | `auth/service/AuthService.java` | Lines 53–67 | Spring passes the dependencies into the constructor |
| Constructor overloading / `this(...)` | `common/exception/ValidationException.java` | Lines 14–21 | Two constructors; the short one calls the long one |
| Enum with a constructor | `mastery/MasteryState.java` | Lines 6–25 | Seven fixed states, each with a label |
| `static final` constants | `mastery/MasteryEngine.java` | Lines 19–21 `ALPHA = 0.3` | One shared value that cannot change |
| Static block | `mastery/MasteryEngine.java` | Lines 26–34 | Runs once when the class loads; fills the allowed transitions |
| `final` class + private constructor | `mastery/MasteryEngine.java` | Lines 16–17 | Utility class: cannot be extended or instantiated |
| Static method | `auth/service/AuthService.java` | Lines 69–71 `normalizeEmail` | Belongs to the class; needs no object |
| Access modifiers | `HttpProviderSupport.java` line 19 (package-private); `BaseJdbcRepository` line 44 (`protected`) | — | Control who can see what |
| Collections | `mastery/DependencyGraph.java` | Lines 21–22 `Map<UUID, Set<UUID>>`; lines 92–101 `Deque`, `ArrayList` | Prerequisite graph and topological order |
| Generics | `common/jdbc/BaseJdbcRepository.java`; `ai/AiGateway.java` | Line 29 `<T, ID>`; line 82 `<T> T completeJson` | Type-safe reusable code |
| Lambda + stream | `practice/eval/EvaluatorFactory.java` | Line 16 `.stream().filter(e -> e.supports(type)).findFirst()` | Find the matching evaluator in one line |
| Stream map/sort | `common/exception/GlobalExceptionHandler.java` | Lines 49–52 | Convert and sort validation errors |
| Method reference | `user/repository/UserRepository.java` | Line 30 `UserRepository::mapRow` | Pass a method as a value |
| try/catch | `auth/service/AuthService.java` | Lines 89–94 `catch (DuplicateKeyException e)` | Turn a database duplicate into a friendly 409 |
| Multiple catch blocks | `ai/HttpProviderSupport.java` | Lines 48–59 | Timeout vs network vs interrupt errors |
| Central exception handling | `common/exception/GlobalExceptionHandler.java` | Lines 31–44 `@RestControllerAdvice`, `@ExceptionHandler` | Every error becomes the same JSON |
| Records | `practice/eval/Evaluation.java` | Line 9; line 11 static factory `of(...)` | Compact immutable data class |
| Annotations | `auth/controller/AuthController.java` | Lines 29–30, 50, 52 | Map URLs, read JSON, validate |
| Validation annotations | `auth/dto/RegisterRequest.java` | Lines 10–23 | `@NotBlank`, `@Email`, `@Size`, `@AssertTrue` |
| `@Transactional` | `auth/service/AuthService.java` | Line 79 | All-or-nothing database work |
| Events (Observer) | `practice/PracticeService.java` → `mastery/MasteryService.java` | Line 450 `publishEvent`; lines 32–34 `@EventListener` | One action notifies other modules |
| Switch expression | `motivation/MotivationListener.java` | Lines 150–154 | `case "MOCK_EXAM" -> 40;` |
| Pattern-matching `instanceof` | `common/security/CurrentUser.java` | Line 22 | Type check and cast in one step |

## JDBC and database

| Concept | File to open | Code to highlight | One-line explanation |
|---|---|---|---|
| DB connection settings | `backend/src/main/resources/application.yml` | Lines 13–22 | JDBC URL, user, `${DB_PASSWORD}` and HikariCP pool |
| INSERT with parameters | `user/repository/UserRepository.java` | Lines 73–88 | Named parameters become a PreparedStatement, so no SQL injection |
| SELECT | `user/repository/UserRepository.java` | Line 52 `findById` | Calls the inherited `queryOne` |
| ResultSet → object | `user/repository/UserRepository.java` | Lines 33–48 `mapRow` | Reads columns and builds a `User` |
| Optimistic locking | `common/jdbc/BaseJdbcRepository.java` | Lines 71–76 | 0 rows updated means a 409 conflict |
| Table definition | `backend/src/main/resources/db/migration/V1__baseline.sql` | Lines 7–26 | `users` table and its unique email index |
| Password hashing | `common/security/SecurityConfig.java` | Lines 91–95 | BCrypt strength 12 |
| Login rate limit (JDBC) | `common/security/LoginRateLimiter.java` | Lines 35–46 | Counts failed attempts in SQL |
| Docker (optional) | `docker-compose.yml` | `postgres` service | Runs PostgreSQL 16 in a container |

## Register flow in one line

`RegisterPage.tsx:28` → `endpoints.ts:20` (`POST /api/auth/register`) → `SecurityConfig` (CSRF, `permitAll`) → `AuthController.register:52` (`@Valid RegisterRequest`) → `AuthService.register:80` (normalise, policy, duplicate check, BCrypt) → `UserRepository.insert:73` (JDBC INSERT) → PostgreSQL `users` table → `201 Created` + `UserResponse` JSON

## Five sentences to remember

1. "Encapsulation: private final fields with getters only, in AppException."
2. "Inheritance: eleven exceptions extend AppException; repositories extend BaseJdbcRepository."
3. "Polymorphism: one `evaluate` call grades nine question types; one `complete` call works for three AI providers."
4. "Abstraction: the AiProvider interface and the abstract classes BaseJdbcRepository and AbstractPlanner."
5. "JDBC: NamedParameterJdbcTemplate with a HikariCP pool configured in application.yml, PreparedStatements, and a RowMapper that maps the ResultSet to records."
