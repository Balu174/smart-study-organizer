# 07 — Viva Questions and Answers (50 questions)

All answers refer to the real code. Java paths start with `backend/src/main/java/com/smartstudy/`.

---

## A. Java OOP basics

**1. What are the four pillars of OOP?**
Encapsulation, inheritance, polymorphism and abstraction. All four are used in my backend:
- Encapsulation: `AppException`.
- Inheritance: the exception and repository hierarchies.
- Polymorphism: question evaluators and AI providers.
- Abstraction: `AiProvider`, `BaseJdbcRepository`, `AbstractPlanner`.

**2. What is a class and what is an object? Give an example from your project.**
- A class is a blueprint; an object is an instance created from it.
- `ChoiceEvaluators.Mcq` is a class. `new ChoiceEvaluators.Mcq()` in `practice/eval/EvaluatorFactory.java` line 11 creates an object.

**3. Where have you implemented encapsulation?**
- Main example: `common/exception/AppException.java`.
  - The fields `status` and `code` are `private final` (lines 14–15).
  - They are set only in the constructor and read only through `getStatus()` and `getCode()` (lines 29–35).
  - There are no setters.
- Also: Java records such as `user/model/User.java`, and `ValidationException`, which stores an unmodifiable copy of its list (`List.copyOf`, line 20).

**4. Why don't you have setters in your model classes?**
- The models are records, which are immutable.
- To change data, a repository method runs an SQL UPDATE, for example `UserRepository.updateProfile` (line 95), and a fresh object is read.
- Immutable objects are safer: no class can change them by accident, and they are safe to share between threads.

**5. Which class demonstrates inheritance?**
- `NotFoundException extends AppException` (`common/exception/NotFoundException.java`, line 9). There are 11 exception subclasses in total.
- `UserRepository extends BaseJdbcRepository<User, UUID>` (`user/repository/UserRepository.java`, line 23).
- `ExamPlanner` and `SkillPlanner` extend `AbstractPlanner`.

**6. What does `super(...)` do in `NotFoundException`?**
It calls the parent `AppException` constructor and passes `HttpStatus.NOT_FOUND`, the code `"NOT_FOUND"` and the message. The parent then stores them in its private fields.

**7. Does Java support multiple inheritance?**
- Not for classes: only one `extends` is allowed.
- A class may implement several interfaces, for example `AppUserPrincipal implements UserDetails, CredentialsContainer` (`common/security/AppUserPrincipal.java`, line 19).

**8. Where do you use polymorphism?**
- **Runtime:**
  - `PracticeService.java` line 440 calls `evaluators.forType(type).evaluate(...)`, and the actual evaluator class (MCQ, TrueFalse and others) decides the behaviour.
  - `AiGateway.java` line 74 calls `provider.complete(...)` on whichever `AiProvider` was created.
- **Compile-time:** overloaded methods such as `AiGateway.completeJson` (lines 82, 87, 92).

**9. What is the difference between overloading and overriding?**
- **Overloading:** same method name, different parameters, in the same class; chosen at compile time. Example: `AbstractPlanner.sessions(int)` and `sessions(int, int)`.
- **Overriding:** a child class replaces a parent or interface method with the same signature; chosen at runtime. Example: `NotFoundException.getTitle()` overrides `AppException.getTitle()`.

**10. What does `@Override` do?**
It asks the compiler to check that the method really overrides a parent or interface method. If I misspell the name, compilation fails instead of silently creating a new method.

**11. Where have you used abstraction?**
- Interface `ai/AiProvider.java`: callers know *what* (`complete`, `stream`) but not *how* (vendor URL, API key header).
- Abstract classes:
  - `BaseJdbcRepository` hides JDBC details.
  - `AbstractPlanner` fixes the planning steps and leaves `days()` and `compose()` abstract.
  - `HttpProviderSupport` holds the shared HTTP code and leaves `authorize()` abstract.

**12. What is the difference between abstraction and encapsulation?**
- Encapsulation is about **protecting data**: private fields, controlled access (`AppException`).
- Abstraction is about **hiding implementation complexity** behind a simple contract (`AiProvider`).
- Encapsulation answers "who can touch this data?". Abstraction answers "what does the caller need to know?".

**13. What is the difference between an interface and an abstract class? Which do you use where?**
- An interface declares a contract. A class can implement many interfaces. I use interfaces for swappable parts: `AiProvider`, `QuestionEvaluator`, `CodeRunner`, `StorageService`.
- An abstract class can have fields, constructors and finished methods. A class can extend only one. I use abstract classes to share code: `BaseJdbcRepository`, `AbstractPlanner`, `AppException`.

**14. Can you create an object of an abstract class?**
No. For example, `new AbstractPlanner<>()` would not compile. You create a concrete subclass such as `ExamPlanner`.

**15. What is the Template Method pattern in your project?**
- In `planner/AbstractPlanner.java`, the `final` method `plan()` (line 19) defines the steps: `days()`, then `compose()`.
- Subclasses implement those two abstract methods.
- `final` prevents a subclass from changing the order of the steps.

**16. What is the Strategy pattern in your project?**
- Each `QuestionEvaluator` implementation is a grading strategy.
- `EvaluatorFactory.forType(...)` chooses one at runtime. To add a new question type, I add a new class without changing `PracticeService`.

## B. Other Java concepts

**17. What are `static` and `final`? Give examples.**
- `static` belongs to the class, not to an object. Examples: `MasteryEngine.apply(...)`, `AuthService.normalizeEmail(...)`.
- `final` cannot change: a final variable is assigned once, a final method cannot be overridden, a final class cannot be extended.
- Examples: `public static final double ALPHA = 0.3;` (`MasteryEngine.java`, line 19), `public final PlanResult plan(...)`, `public final class MasteryEngine`.

**18. What is a static block and where is one?**
- Code that runs once, when the class is loaded.
- `mastery/MasteryEngine.java` lines 26–34 fill the `ALLOWED` map of valid state transitions.

**19. What is a record?**
- A compact immutable data class (Java 16+). Java generates private final fields, the constructor, accessors, `equals`, `hashCode` and `toString`.
- Examples: `User`, `RegisterRequest`, `Evaluation`, `AttemptGradedEvent`.

**20. What is an enum? Where is it used?**
- A fixed set of named constants.
- `mastery/MasteryState.java` has seven learning states, each with a label set through an enum constructor. `user/model/Role.java` has STUDENT and ADMIN.

**21. Which collections do you use and why?**
- `Map` / `LinkedHashMap` / `HashMap`, `Set` / `LinkedHashSet` and `Deque` / `ArrayDeque` in `mastery/DependencyGraph.java`, for the prerequisite graph and Kahn's algorithm.
- `EnumMap` and `EnumSet` in `MasteryEngine`.
- `List.of(...)` in `SpacedReview` (1, 3, 7, 14, 30, 60 days).
- `ConcurrentHashMap` in `AiGateway`, which is thread-safe for the per-user rate limit.

**22. Where do you use generics?**
- `BaseJdbcRepository<T, ID>`.
- `UserRepository extends BaseJdbcRepository<User, UUID>`.
- `AbstractPlanner<I>`.
- The generic method `<T> T completeJson(AiRequest, Class<T>)` in `AiGateway`.
- Generics give type safety without casting.

**23. Where do you use lambda expressions and streams?**
- `EvaluatorFactory.java` line 16: `evaluators.stream().filter(e -> e.supports(type)).findFirst()`.
- `GlobalExceptionHandler.java` lines 49–52: `stream().map(...).sorted(...).toList()`.
- Lambdas in `SecurityConfig`, for example `.csrf(csrf -> csrf.spa())`.
- Method references such as `UserRepository::mapRow`.

**24. How do you handle exceptions?**
- Custom unchecked exceptions all extend `AppException`.
- Services throw them, for example `throw new NotFoundException("Account")`.
- One `@RestControllerAdvice` class, `GlobalExceptionHandler`, converts every exception into an RFC 7807 JSON problem with a `code`.
- `try/catch` is used where a low-level error must be translated, for example `DuplicateKeyException` → `EMAIL_TAKEN` (`AuthService.java`, lines 89–94).

**25. Checked vs unchecked exceptions: which do you use?**
- My own exceptions are unchecked: they extend `RuntimeException` through `AppException`. Methods therefore do not need `throws` clauses, and Spring rolls back transactions on runtime exceptions by default.
- JDBC's `SQLException` is checked. It appears only in `mapRow(...) throws SQLException`, and Spring handles it.

**26. What are annotations? Name some you used.**
- Annotations are metadata read by the compiler or Spring.
- Examples:
  - `@RestController`, `@PostMapping`, `@Valid`, `@RequestBody`
  - `@Service`, `@Repository`, `@Transactional`
  - `@Override`, `@Bean`, `@EventListener`, `@Scheduled`
  - validation rules: `@NotBlank`, `@Email`, `@Size`

**27. What is dependency injection? Where is it?**
- Spring creates the objects and passes them into constructors instead of the class creating them with `new`.
- Example: the `AuthService` constructor (lines 53–67) receives `UserRepository`, `PasswordEncoder` and others.
- It makes classes loosely coupled and easy to test.

## C. Backend architecture

**28. Explain your backend architecture.**
A layered Spring Boot application, organised by feature package:
- **Controller** (HTTP, JSON, validation)
- **Service** (business rules, transactions)
- **Repository** (SQL through JDBC)
- **PostgreSQL**

Cross-cutting code (security, exceptions, JDBC base, time) is in `common/`.

**29. Which Java class handles user registration?**
- `auth/controller/AuthController.java`, method `register` (line 52), receives `POST /api/auth/register`.
- The logic is in `auth/service/AuthService.java`, method `register` (line 80).
- The SQL is in `user/repository/UserRepository.java`, method `insert` (line 73).

**30. What happens when a user registers?** (step by step)
1. React posts JSON.
2. Spring Security checks the CSRF token.
3. `@Valid` checks `RegisterRequest`.
4. `AuthService.register` normalises the email, checks the password policy and checks for a duplicate.
5. The password is hashed with BCrypt.
6. `UserRepository.insert` runs the INSERT, and default preferences and companion settings are inserted, all in one transaction.
7. A session is started (stored in PostgreSQL).
8. 201 Created is returned with `UserResponse` (no password hash).

**31. How is login secured?**
- `AuthService.authenticate` checks the password through Spring Security's `AuthenticationManager` with BCrypt.
- `LoginRateLimiter` blocks an email + IP pair after 5 failed attempts within 15 minutes (`application.yml`: `max-failures: 5`, `window-minutes: 15`), so the 6th attempt is refused.
- Sessions are server-side, and the cookie is HttpOnly.

**32. How does the backend know which user is making a request?**
- The session cookie identifies a server-side session that holds the authenticated principal.
- `common/security/CurrentUser.java` line 16, `id()`, reads it from `SecurityContextHolder`.
- Controllers pass `currentUser.id()` to services, for example `PracticeController.java` line 59. The id is never taken from the request body.

**33. How do you stop one student from seeing another student's data?**
- Every query on owned data includes `WHERE user_id = :userId` with the signed-in user's id.
- If the row belongs to someone else, nothing is found and a 404 `NotFoundException` is returned, so even the existence of the record is not revealed.
- An integration test, `CrossUserIsolationIntegrationTest`, checks this.

**34. What is `@Transactional` and why use it?**
- It runs the method in one database transaction: commit if it succeeds, roll back if a runtime exception occurs.
- In `AuthService.register`, the user, preferences and companion settings are saved together or not at all.

**35. What are events in your project?**
- After grading, `PracticeService` publishes `AttemptGradedEvent` (line 450). This is the Observer pattern.
- `MasteryService.onAttemptGraded` (`@EventListener`) updates mastery in the same transaction.
- `MotivationListener.onAttempt` (`@TransactionalEventListener`) awards XP after commit.

## D. JDBC

**36. Why did you use JDBC instead of JPA/Hibernate?**
- To write and control every SQL query explicitly. This makes it easy to see that each query filters by `user_id`, and to use PostgreSQL features such as `RETURNING` and `jsonb`.
- Spring's `NamedParameterJdbcTemplate` removes the boilerplate: opening and closing connections and statements.

**37. Where is the database connection established?**
- It is configured in `backend/src/main/resources/application.yml` lines 13–22: JDBC URL `jdbc:postgresql://localhost:5432/smartstudy`, username, password from `${DB_PASSWORD}`, and the HikariCP pool.
- Spring Boot creates the connection pool (`DataSource`) at startup. Repositories borrow connections through `NamedParameterJdbcTemplate`.
- There is no manual `DriverManager.getConnection` call in my code.

**38. What is a connection pool and why use one?**
- A set of already-open database connections that are reused.
- Opening a new connection for every query is slow. HikariCP keeps 2–10 ready (`minimum-idle: 2`, `maximum-pool-size: 10`).

**39. What is a PreparedStatement? How does it prevent SQL injection?**
- A precompiled SQL statement with placeholders whose values are sent separately.
- Because user input is never part of the SQL text, it cannot change the query.
- My named parameters (`:email`) are turned into PreparedStatement placeholders by Spring.

**40. What is a `ResultSet` and where do you use it?**
- JDBC's object for the rows returned by a query.
- `UserRepository.mapRow` (lines 33–48) reads `rs.getString("email")` and similar values and builds a `User`.

**41. What is a RowMapper?**
- A function that converts one `ResultSet` row into one Java object.
- `UserRepository` passes `UserRepository::mapRow` to its parent constructor (line 30).

**42. What is optimistic locking?**
- Editable rows have a `version` column.
- `BaseJdbcRepository.updateWithVersion` (lines 71–76) updates only if the version is unchanged. If 0 rows change, someone else edited the row first, so it throws `ConflictException` with code `CONFLICT_VERSION` (HTTP 409) instead of overwriting.

## E. SQL, PostgreSQL and storage

**43. Where is the actual data stored?**
- In the PostgreSQL database `smartstudy`, in tables such as `users`, `concepts`, `attempts` and `concept_mastery`.
- PostgreSQL saves them in its data directory on disk. With Docker, that is the volume `smartstudy-pgdata`.
- Uploaded files are stored on disk under `STORAGE_DIR` by `storage/LocalFileStorageService.java`. Only their metadata is kept in the database.

**44. How are the tables created?**
- By **Flyway**: 11 SQL migration files in `backend/src/main/resources/db/migration/` (`V1__baseline.sql` … `V11__motivation_resources.sql`) run automatically at startup.
- They create 64 tables.
- An applied migration is never edited; changes go into a new migration.

**45. Show the `users` table. What constraints does it have?**
- `V1__baseline.sql` line 7.
- Primary key `id uuid DEFAULT gen_random_uuid()`.
- `NOT NULL` columns.
- `CHECK` constraints on `role` and `status`.
- A check that the email is lower-case.
- `CREATE UNIQUE INDEX users_email_uq ON users (email)` (line 26).

**46. How is the password stored?**
- As a BCrypt hash (strength 12) in `users.password_hash`, set up in `SecurityConfig.java` lines 91–95.
- The plain password is never stored or logged, and `UserResponse` never contains the hash.

**47. Where are login sessions stored?**
- In PostgreSQL tables `spring_session` and `spring_session_attributes` (created in `V1__baseline.sql`) by Spring Session JDBC.
- Sessions therefore survive a backend restart.

**48. What is Docker's role?**
- It is optional. `docker-compose.yml` can start PostgreSQL 16 in a container with one command.
- On my Windows laptop, I installed PostgreSQL directly. The Java code is the same either way, because it only needs the JDBC URL.

## F. Project flow and honesty questions

**49. What happens when a student answers a practice question?**
1. `PracticeController` receives the request.
2. `PracticeService.answer` checks ownership.
3. The answer is graded with the polymorphic evaluator.
4. The attempt is saved.
5. `AttemptGradedEvent` is published.
6. `MasteryEngine` updates the score with `s + 0.3·(outcome − s)` and the state.
7. After commit, XP and streak are awarded.
8. JSON is returned.

**50. Does the AI work in your demo? What is tested and what is not?**
- No AI key is configured, so `DisabledAiProvider` is active and AI features say "not connected". Everything else works.
- Measured results:
  - 252 backend tests: 0 failures, 1 skipped (live Judge0).
  - 56 frontend tests passed.
  - 31 browser end-to-end tests passed, 1 skipped by design.
- Not done:
  - live AI calls;
  - live code execution;
  - testing with real students.

---

### Bonus quick answers

- **Where is `main`?** In `SmartStudyApplication.java`, line 21.
- **Which port does the backend use?** 8080 (`application.yml`: `server.port`). PostgreSQL uses 5432. The frontend dev server uses 5173.
- **Which Java version?** 21 is the target. It also ran on Java 26 on my laptop.
- **What is JSON?** The text format used between the frontend and the backend. Spring converts Java records to and from JSON automatically, using Jackson.
- **What is REST?** An API style that uses HTTP methods (GET, POST, PUT, DELETE) on URLs such as `/api/auth/register`. The project documents 135 API paths.
