# 01 — Project File Map (real files only)

## How to find files in VS Code

All Java backend files are under this folder:

```
backend/src/main/java/com/smartstudy/
```

In this guide, a path such as `common/exception/AppException.java` means:

```
backend/src/main/java/com/smartstudy/common/exception/AppException.java
```

To open a file quickly in VS Code, press **Ctrl + P**, type the file name (for example `AppException`) and press Enter. To jump to a line, press **Ctrl + G** and type the line number.

The line numbers in this guide were read from the source code on the date this guide was written. If you edit a file, the numbers may move by a few lines.

## Project facts

These numbers were counted from the real project:

- **231** Java files in the main source, organised into 24 feature packages plus the main class.
- **Spring Boot 4.2, Java 21.** You also ran it successfully on your own laptop with Java 26.
- **Spring JDBC** with `NamedParameterJdbcTemplate`. The project does **not** use JPA or Hibernate, so there are no `@Entity` classes.
- **PostgreSQL 16.** The tables are created by 11 Flyway SQL migration files in `backend/src/main/resources/db/migration/`.
- **Frontend:** React + TypeScript in `frontend/src/`, which is a separate program from the Java backend.

## Packages and how many Java files each holds

| Package | Files | What it is for |
|---|---|---|
| `common` | 34 | Shared code: exceptions, JDBC base class, security, time, web filters |
| `practice` | 20 | Practice sessions, grading of answers (evaluators), code runner |
| `academic` | 21 | College syllabus, exams, calendar |
| `mastery` | 18 | Mastery engine, dependency graph, gap check |
| `user` | 18 | User model, preferences, profile |
| `planner` | 13 | Exam and skill study planners |
| `companion` | 13 | AI companion chat settings and conversations |
| `ai` | 12 | AI providers and the AI gateway |
| `document` | 10 | Upload and syllabus text extraction |
| `auth` | 9 | Register, login, logout |
| `skills` | 9 | Skill tracks, goals, roadmaps, projects |
| `motivation` | 8 | XP, streaks, badges |
| `studio` | 7 | Lessons |
| `question`, `intelligence`, `system` | 6, 5, 5 | Question bank, dashboard ranking, status page |
| `catalog`, `resource` | 4 each | College catalogue, learning resources |
| `admin`, `storage`, `seed` | 3 each | Admin tools, file storage, curated content |
| `account`, `connections` | 2 each | Data export/deletion, topic connections |
| `demo` | 1 | Sample data (only with the `demo` profile) |

## Layers: how the backend is organised

Most features follow the same pattern. Using **auth/user** as the example:

| Layer | Job | Real example |
|---|---|---|
| Controller | Receives the HTTP request (URL + JSON) | `auth/controller/AuthController.java` |
| DTO (Data Transfer Object) | Shape of the JSON coming in or going out | `auth/dto/RegisterRequest.java`, `auth/dto/UserResponse.java` |
| Service | Business rules | `auth/service/AuthService.java` |
| Repository | SQL through JDBC | `user/repository/UserRepository.java` |
| Model | Java object for one database row | `user/model/User.java` |

## File map: the files used in this guide

| Java file (under `backend/src/main/java/com/smartstudy/`) | Class name | Purpose | Important concepts |
|---|---|---|---|
| `SmartStudyApplication.java` | `SmartStudyApplication` | Starting point (`main` method) of the backend | `main`, annotations, Spring Boot |
| `common/exception/AppException.java` | `AppException` | Parent of all the app's own errors | **Encapsulation**, **abstract class**, `extends RuntimeException`, protected constructor overloading |
| `common/exception/NotFoundException.java` | `NotFoundException` | "Record not found" error (HTTP 404) | **Inheritance**, `super(...)`, **overriding** `getTitle()` |
| `common/exception/ConflictException.java` | `ConflictException` | Duplicate or version-conflict error (HTTP 409) | Inheritance, static factory method |
| `common/exception/ValidationException.java` | `ValidationException` | Invalid input error (HTTP 400) | Constructor overloading, `this(...)`, defensive copy, nested `record` |
| `common/exception/GlobalExceptionHandler.java` | `GlobalExceptionHandler` | Turns any exception into one JSON error format | **Runtime polymorphism**, `@ExceptionHandler`, streams, lambdas |
| `common/jdbc/BaseJdbcRepository.java` | `BaseJdbcRepository<T, ID>` | Shared JDBC helper methods for repositories | **Abstraction**, **generics**, method overloading, `protected`, JDBC `ResultSet` |
| `user/repository/UserRepository.java` | `UserRepository` | SQL for the `users` table | **Inheritance**, JDBC, named parameters, method reference, text blocks |
| `user/model/User.java` | `User` (record) | One registered person | Record = immutable class (encapsulation) |
| `user/model/Role.java` | `Role` (enum) | STUDENT or ADMIN | Enum |
| `auth/dto/RegisterRequest.java` | `RegisterRequest` (record) | JSON body of the register request | Validation annotations |
| `auth/controller/AuthController.java` | `AuthController` | `/api/auth/register`, `/login`, `/logout`, `/me` | Annotations, constructor injection, `ResponseEntity` |
| `auth/service/AuthService.java` | `AuthService` | Register and login logic | `try/catch`, `@Transactional`, `final` fields, static method |
| `common/security/SecurityConfig.java` | `SecurityConfig` | Which URLs need login; password hashing | Lambdas, builder pattern, `@Bean` |
| `common/security/LoginRateLimiter.java` | `LoginRateLimiter` | Blocks repeated wrong passwords | JDBC queries, `@Transactional`, `@Scheduled` |
| `common/security/CurrentUser.java` | `CurrentUser` | Gives the signed-in user's id | `instanceof` pattern matching |
| `ai/AiProvider.java` | `AiProvider` (interface) | One interface for any AI vendor | **Abstraction (interface)** |
| `ai/DisabledAiProvider.java` | `DisabledAiProvider` | Used when no AI key is set | `implements`, `@Override` |
| `ai/HttpProviderSupport.java` | `HttpProviderSupport` (abstract) | Shared HTTP code for the AI providers | Abstract class + abstract method, exception handling |
| `ai/AnthropicProvider.java` | `AnthropicProvider` | Talks to the Anthropic API | `extends`, overriding, collections |
| `ai/OpenAiCompatibleProvider.java` | `OpenAiCompatibleProvider` | Talks to OpenAI-compatible APIs | `extends`, overriding |
| `ai/AiConfig.java` | `AiConfig` | Chooses which AI provider object to create | **Runtime polymorphism**, `@Bean` |
| `ai/AiGateway.java` | `AiGateway` | Every AI call goes through here | Uses the interface, **overloading** of `completeJson`, generics `<T>`, lambdas, `ConcurrentHashMap` |
| `practice/eval/QuestionEvaluator.java` | `QuestionEvaluator` (interface) | "Grade one answer type" | Interface, Strategy pattern |
| `practice/eval/ChoiceEvaluators.java` | `Mcq`, `MultiSelect`, `TrueFalse` (nested classes) | Grade MCQ, multi-select and true/false answers | **Interface polymorphism**, static nested classes, `Set` |
| `practice/eval/EvaluatorFactory.java` | `EvaluatorFactory` | Picks the right evaluator | `List`, stream + lambda, `Optional` |
| `practice/eval/Evaluation.java` | `Evaluation` (record) | Result of grading one answer | Record, static factory method |
| `practice/PracticeService.java` | `PracticeService` | Practice session logic; `answer(...)` grades answers | Polymorphic call `evaluators.forType(...).evaluate(...)`, events |
| `practice/PracticeController.java` | `PracticeController` | `/api/practice/...` endpoints | `@PostMapping`, `@PathVariable` |
| `practice/code/CodeRunner.java` | `CodeRunner` (interface) | Run student code | Interface with a nested record |
| `practice/code/Judge0CodeRunner.java`, `DisabledCodeRunner.java` | — | Two implementations of `CodeRunner` | Polymorphism |
| `storage/StorageService.java` | `StorageService` (interface) | Save and read uploaded files | Interface |
| `storage/LocalFileStorageService.java` | `LocalFileStorageService` | Saves files on the disk | `implements` |
| `planner/AbstractPlanner.java` | `AbstractPlanner<I>` | Shared skeleton for study planners | **Abstract class**, Template Method, `final` method, `static final` constants, overloading |
| `planner/ExamPlanner.java` | `ExamPlanner` | Exam study plan | `extends AbstractPlanner<PlanInput>`, overriding |
| `planner/SkillPlanner.java` | `SkillPlanner` | Skill roadmap plan | `extends AbstractPlanner<SkillInput>`, overriding |
| `mastery/MasteryState.java` | `MasteryState` (enum) | The 7 learning states | Enum with constructor and field |
| `mastery/MasteryEngine.java` | `MasteryEngine` | Updates mastery after each answer | `static`, `final`, `EnumMap`, static block |
| `mastery/MasteryRow.java` | `MasteryRow` | Mutable working copy of one mastery row | Public fields (counter-example to encapsulation) |
| `mastery/MasteryService.java` | `MasteryService` | Listens to graded answers | `@EventListener` (Observer pattern) |
| `mastery/DependencyGraph.java` | `DependencyGraph` | Prerequisite graph; cycle check; topological order | `Map`, `Set`, `Deque`, `ArrayList`, private inner class |
| `motivation/MotivationListener.java` | `MotivationListener` | Gives XP and streaks after a graded answer | `@TransactionalEventListener`, `try/catch` |
| `practice/AttemptGradedEvent.java` | `AttemptGradedEvent` (record) | Message: "an answer was graded" | Record used as an event |

## Non-Java files that matter for the demo

| File | Why it matters |
|---|---|
| `backend/src/main/resources/application.yml` | Database URL, username and password variable, and connection pool (HikariCP). The JDBC connection is configured here. |
| `backend/src/main/resources/db/migration/V1__baseline.sql` | Creates the `users` table (line 7) and the unique email index (line 26). |
| `docker-compose.yml` (project root) | Starts PostgreSQL in Docker (optional). On your Windows laptop you installed PostgreSQL directly instead. |
| `.env` (project root, never shown or committed) | Holds the real database password. **Do not open it on the projector.** |
| `frontend/src/lib/api/client.ts` | The frontend's HTTP client (axios): sends the session cookie and the CSRF header. |
| `frontend/src/lib/api/endpoints.ts` | Line 20: `register: (body) => api.post('/api/auth/register', body)`. This is where the frontend calls Java. |
| `frontend/vite.config.ts` | Lines 16–19: during development, sends `/api` requests to `http://localhost:8080` (Java). |

## What the project does NOT contain (say this honestly if asked)

- **No JPA/Hibernate `@Entity` classes.** Model classes are mostly Java `record`s filled by hand from SQL results.
- **No classic JavaBean setters** like `setName(String)` on model objects. Records cannot be changed after creation. Methods named `setStatus(...)` in repositories (for example `academic/ExamRepository.java:94`) are SQL UPDATE methods, not field setters.
- **No direct `DriverManager.getConnection(...)` call.** The connection is opened by the HikariCP connection pool, configured in `application.yml`, and used through Spring's `NamedParameterJdbcTemplate`.
