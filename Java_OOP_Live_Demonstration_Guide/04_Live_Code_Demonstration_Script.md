# 04 — Live Code Demonstration Script (follow this in VS Code)

## Before you start (2 minutes before the viva)

1. Open the project folder `smart-study-organizer` in VS Code: **File → Open Folder**.
2. In the Explorer, expand `backend/src/main/java/com/smartstudy/` so the package names are visible.
3. Increase the font so faculty can read it: press **Ctrl + =** two or three times.
4. **Do NOT open `.env`.** It contains your real database password. If faculty ask about the password, show `application.yml` line 16 instead, which only contains `${DB_PASSWORD:}` (a variable, not the value).
5. Useful keys:

| Key | What it does |
|---|---|
| **Ctrl + P** | Open a file by name |
| **Ctrl + G** | Go to a line |
| **F12** | Go to the definition of the class or method under the cursor |
| **Shift + F12** | Find all references |
| **Ctrl + Shift + O** | List the methods in this file |
| **Ctrl + click** | Same as F12 |

6. Optional: have the app running (backend + frontend) so you can show the register page at the end.

## File order (designed to avoid jumping around)

| # | File | Topic |
|---|---|---|
| 1 | `SmartStudyApplication.java` | Entry point, packages |
| 2 | `common/exception/AppException.java` | **Encapsulation** |
| 3 | `common/exception/NotFoundException.java` → `ValidationException.java` | **Inheritance**, overriding, constructor overloading |
| 4 | `common/exception/GlobalExceptionHandler.java` | **Runtime polymorphism**, exception handling |
| 5 | `common/jdbc/BaseJdbcRepository.java` | **Abstraction (abstract class)**, generics, overloading |
| 6 | `user/repository/UserRepository.java` | Inheritance + **JDBC** |
| 7 | `ai/AiProvider.java` → `DisabledAiProvider.java` → `HttpProviderSupport.java` → `AnthropicProvider.java` → `AiConfig.java` → `AiGateway.java` | **Abstraction (interface)** + **polymorphism** + overloading |
| 8 | `practice/eval/QuestionEvaluator.java` → `ChoiceEvaluators.java` → `EvaluatorFactory.java` → `practice/PracticeService.java` | **Polymorphism (Strategy)**, streams, lambdas |
| 9 | `planner/AbstractPlanner.java` → `ExamPlanner.java` | Template method, `final`, `static` |
| 10 | `mastery/MasteryState.java` → `MasteryEngine.java` → `DependencyGraph.java` | Enum, static block, collections |
| 11 | `auth/controller/AuthController.java` → `auth/service/AuthService.java` → back to `UserRepository.java` → `application.yml` → `V1__baseline.sql` | Full **register flow** with JDBC |

The files in steps 2–6 are in `common/` and `user/`, then you move to `ai/`, `practice/`, `planner/` and `mastery/`. Each folder is visited only once, except `UserRepository` at the very end.

All Java paths below start with `backend/src/main/java/com/smartstudy/`.

---

### Demonstration 1: Project entry point and package structure

**Step 1 — What to open:**
- The Explorer tree for `backend/src/main/java/com/smartstudy/`.
- Then `backend/src/main/java/com/smartstudy/SmartStudyApplication.java`.

**Step 2 — What code to show:**

```java
15  @SpringBootApplication
16  @ConfigurationPropertiesScan
17  @EnableAsync
18  @EnableScheduling
19  public class SmartStudyApplication {
20
21      public static void main(String[] args) {
22          SpringApplication.run(SmartStudyApplication.class, args);
23      }
24  }
```

**Step 3 — What to highlight:**
- The folders `auth`, `user`, `practice`, `mastery`, `planner`, `ai`, `common`.
- Line 21: `public static void main`.
- Line 15: `@SpringBootApplication`.

**Step 4 — What to explain:**
- Every Java program starts at `main`.
- `SpringApplication.run(...)` starts the embedded web server on port 8080, connects to PostgreSQL, runs the database migrations and creates the objects of all my classes marked `@Service`, `@Repository`, `@Component` and `@RestController`.
- The folders are Java **packages**. I grouped the code by feature.

**Step 5 — What to speak:**
> "This is the backend's starting point. Like every Java program it begins at the main method. SpringApplication.run starts a web server on port 8080, connects to the PostgreSQL database and creates the objects of my classes. On the left you can see the packages. I organised the code by feature: auth for login, practice for questions, mastery for progress, and common for shared code such as exceptions and the JDBC base class."

**Step 6 — Possible faculty questions:**
- *Why is `main` static?* The JVM calls it before any object exists, so it must belong to the class, not to an object.
- *What does `@SpringBootApplication` do?* It switches on auto-configuration and tells Spring to scan the `com.smartstudy` package for classes to manage.
- *How many Java files are there?* 231 main source files in 24 feature packages.

---

### Demonstration 2: Encapsulation

**Step 1 — What to open:** `common/exception/AppException.java`

**Step 2 — What code to show:**

```java
12  public abstract class AppException extends RuntimeException {
13
14      private final HttpStatus status;
15      private final String code;
16
17      protected AppException(HttpStatus status, String code, String message) {
18          super(message);
19          this.status = status;
20          this.code = code;
21      }
 ...
29      public HttpStatus getStatus() {
30          return status;
31      }
32
33      public String getCode() {
34          return code;
35      }
36
37      /** Short human title shown in the ProblemDetail "title" field. */
38      public String getTitle() {
39          return status.getReasonPhrase();
40      }
```

**Step 3 — What to highlight:**
- `private final` on lines 14 and 15.
- `this.status = status;` on lines 19 and 20.
- `public` getters on lines 29 and 33.
- Point out that **there are no setters** in the file. Press Ctrl + Shift + O to show the method list.

**Step 4 — What to explain:**
- Line 14 `private`: only this class can see the field.
- Line 14 `final`: the value can be assigned only once.
- Line 17: the constructor is the only place where the values are set. It is `protected`, so only subclasses can call it.
- Line 18: `super(message)` passes the message to Java's `RuntimeException`.
- Lines 29–35: public "getter" methods give **read-only** access.
- No setter exists, so the error's status can never be changed after it is created.

**Step 5 — What to speak:**
> "This class demonstrates encapsulation. The fields status and code are private and final. Private means no other class can read or change them directly; final means they can be set only once. The only way in is the constructor, and the only way out is through the getter methods getStatus and getCode. There are no setters, on purpose. An error that says 404 should never be changed to 200 by another class. So the data is hidden and access is controlled."

**Step 6 — Possible faculty questions:**
- *Why not make the fields public?* Any class could then change them, for example turn a 404 into a 200 by accident. Private + getter means read-only from outside.
- *Where are the setters?* Intentionally not written. The object is immutable, which is safer and thread-safe.
- *Who calls these getters?* `GlobalExceptionHandler.java` line 43: `ex.getStatus()`, `ex.getCode()`, `ex.getTitle()`. Press **Shift + F12** on `getCode` to show the references.
- *Is a `record` encapsulation too?* Yes. For example `user/model/User.java`: a record's fields are automatically `private final`, with accessor methods and no setters.

---

### Demonstration 3: Inheritance (and overriding)

**Step 1 — What to open:**
- `common/exception/NotFoundException.java`.
- Then `common/exception/ValidationException.java`.

**Step 2 — What code to show:**

```java
 9  public class NotFoundException extends AppException {
10      public NotFoundException(String what) {
11          super(HttpStatus.NOT_FOUND, "NOT_FOUND", what + " was not found.");
12      }
13
14      @Override
15      public String getTitle() {
16          return "Not found";
17      }
18  }
```

Then `ValidationException.java`:

```java
10  public class ValidationException extends AppException {
12      private final List<FieldError> fieldErrors;
14      public ValidationException(String message) {
15          this(message, List.of());
16      }
18      public ValidationException(String message, List<FieldError> fieldErrors) {
19          super(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", message);
20          this.fieldErrors = List.copyOf(fieldErrors);
21      }
 ...
31      @Override
32      public String getTitle() {
33          return "Some fields need attention";
34      }
```

**Step 3 — What to highlight:**
- `extends AppException` (line 9 and line 10).
- `super(...)` (line 11 and line 19).
- `@Override` (line 14 and line 31).
- In `ValidationException`, the two constructors (lines 14 and 18) and `this(...)` on line 15.
- Optional: in the Explorer, show the 11 classes in the `exception` folder. All of them extend `AppException`.

**Step 4 — What to explain:**
- `extends` makes `NotFoundException` a child of `AppException`. It automatically has the `status` and `code` fields and the `getStatus()` / `getCode()` methods, without writing them again.
- `super(...)` calls the parent's constructor and sets status 404 and code `"NOT_FOUND"`.
- `@Override getTitle()` replaces the parent's version with a more specific title.
- `ValidationException` adds its own extra field, `fieldErrors`. A child can add new things, not just reuse old ones.
- It also has two constructors (constructor **overloading**). The short one calls the long one with `this(...)`.
- The full chain is `NotFoundException` → `AppException` → `RuntimeException` → `Exception` → `Throwable` → `Object`. This is **multilevel inheritance**.

**Step 5 — What to speak:**
> "This shows inheritance. NotFoundException extends AppException, so it gets the status and code fields and the getters for free. In the constructor I call super, which runs the parent constructor with 404 and the code NOT_FOUND. I also override getTitle to give a more specific title. I have eleven exception classes like this. They all share one parent, so the error handling code can treat them all the same way. ValidationException also adds its own field for the list of field errors, and it has two overloaded constructors."

**Step 6 — Possible faculty questions:**
- *Can the child read `status` directly?* No. It is `private` in the parent. The child inherits it but must use `getStatus()`. That is encapsulation and inheritance working together.
- *Does Java support multiple inheritance?* Not for classes: one `extends` only. A class can `implement` many interfaces, for example `AppUserPrincipal implements UserDetails, CredentialsContainer` (`common/security/AppUserPrincipal.java:19`).
- *Where is `NotFoundException` used?* For example `AuthService.java:127` and `PracticeService.java:373`. A student requesting another student's session gets 404.
- *Why is `AppException` abstract?* A generic "app error" makes no sense on its own; only specific errors should be created.

---

### Demonstration 4: Runtime polymorphism with exceptions

**Step 1 — What to open:** `common/exception/GlobalExceptionHandler.java`

**Step 2 — What code to show:**

```java
31  @RestControllerAdvice
32  public class GlobalExceptionHandler {
 ...
36      @ExceptionHandler(AppException.class)
37      ProblemDetail handleApp(AppException ex) {
38          List<ValidationException.FieldError> errors =
39                  ex instanceof ValidationException ve ? ve.getFieldErrors() : List.of();
40          if (ex.getStatus().is5xxServerError()) {
41              log.warn("{}: {}", ex.getCode(), ex.getMessage());
42          }
43          return ProblemFactory.create(ex.getStatus(), ex.getCode(), ex.getTitle(), ex.getMessage(), errors);
44      }
```

**Step 3 — What to highlight:**
- The parameter type `AppException ex` (line 37).
- The call `ex.getTitle()` (line 43).
- Line 39: `instanceof ... ve` (pattern matching).

**Step 4 — What to explain:**
- The parameter type is the **parent** `AppException`, but the object that actually arrives is a child: `NotFoundException`, `ValidationException` and so on.
- When line 43 calls `ex.getTitle()`, Java looks at the real object at **runtime** and runs that class's overridden version:
  - `"Not found"` for a `NotFoundException`;
  - `"Some fields need attention"` for a `ValidationException`.
- This is **dynamic method dispatch**.
- One method handles all eleven exception types.
- `@RestControllerAdvice` + `@ExceptionHandler` tells Spring: "whenever any controller throws an `AppException`, call this method".

**Step 5 — What to speak:**
> "This is runtime polymorphism. handleApp takes the parent type AppException. When I call ex.getTitle on line 43, Java runs the version of the actual object: 'Not found' for NotFoundException, 'Some fields need attention' for ValidationException. So one method handles every error type, and the browser always receives the same JSON format."

**Step 6 — Possible faculty questions:**
- *Compile-time or runtime polymorphism?* Runtime. The compiler only knows the type `AppException`. The JVM picks the method from the real object.
- *What does `instanceof ValidationException ve` do?* It checks the type and, if it matches, creates the variable `ve` already cast. This is Java 16+ pattern matching.
- *What happens to unexpected errors such as a NullPointerException?* There is a separate catch-all handler further down in this file. The response never includes stack traces (`include-stacktrace: never` in `application.yml`).

---

### Demonstration 5: Abstraction with an abstract class + generics + overloading

**Step 1 — What to open:** `common/jdbc/BaseJdbcRepository.java`

**Step 2 — What code to show:**

```java
29  public abstract class BaseJdbcRepository<T, ID> {
30
31      protected final NamedParameterJdbcTemplate jdbc;
32      private final RowMapper<T> rowMapper;
33
34      protected BaseJdbcRepository(NamedParameterJdbcTemplate jdbc, RowMapper<T> rowMapper) {
35          this.jdbc = jdbc;
36          this.rowMapper = rowMapper;
37      }
 ...
44      protected Optional<T> queryOne(String sql, SqlParameterSource params) {
45          List<T> rows = jdbc.query(sql, params, rowMapper);
46          return rows.isEmpty() ? Optional.empty() : Optional.of(rows.getFirst());
47      }
48
49      protected Optional<T> queryOne(String sql, Map<String, ?> params) {
50          return queryOne(sql, new MapSqlParameterSource(params));
51      }
 ...
71      protected void updateWithVersion(String sql, SqlParameterSource params) {
72          int updated = jdbc.update(sql, params);
73          if (updated == 0) {
74              throw ConflictException.versionMismatch();
75          }
76      }
```

**Step 3 — What to highlight:**
- `abstract` and `<T, ID>` on line 29.
- `protected` on lines 31 and 44.
- The two `queryOne` methods on lines 44 and 49.
- `Optional<T>` on line 44.
- The class comment on lines 18–28, which mentions PreparedStatements.

**Step 4 — What to explain:**
- `abstract`: you cannot create a `BaseJdbcRepository` directly. It is a base for real repositories.
- `<T, ID>` (**generics**): `T` will become `User`, `ID` will become `UUID` in the child class. The same code works for every table and stays type-safe.
- `protected`: only child repositories can call these helpers. Controllers and services cannot.
- Lines 44–47: run a query and return either one result or "empty". `Optional` avoids returning `null`.
- Lines 44 and 49 are **overloading**: same name, different parameter types. The second one just converts a `Map` and calls the first.
- Lines 71–76 are **optimistic locking**. If nobody's row was updated because the version number had changed, another tab saved first, so a 409 conflict is thrown instead of overwriting.

**Step 5 — What to speak:**
> "This is an abstract class, so it cannot be instantiated. It holds the JDBC code that every repository needs: run a query, return one row as an Optional, count rows, and update with a version check. It is generic: T is the type of object and ID is the key type. Child repositories just call queryOne and don't need to know these details; that is abstraction. queryOne is also overloaded: one version takes a SqlParameterSource, the other a Map."

**Step 6 — Possible faculty questions:**
- *Abstract class vs interface?*
  - An abstract class can have fields, constructors and finished methods (like these).
  - An interface mainly declares what must be done.
  - A class can extend only one abstract class but implement many interfaces.
- *This abstract class has no abstract methods. Is that allowed?* Yes. `abstract` here only stops direct instantiation. The part each child must supply is the `RowMapper` passed to the constructor.
- *Why `Optional`?* So the caller is forced to handle "not found", for example `.orElseThrow(...)`, instead of risking a `NullPointerException`.

---

### Demonstration 6: Inheritance in practice + JDBC repository

**Step 1 — What to open:** `user/repository/UserRepository.java`

**Step 2 — What code to show:**

```java
22  @Repository
23  public class UserRepository extends BaseJdbcRepository<User, UUID> {
24
25      private static final String COLUMNS = """
26              id, email, password_hash, display_name, role, timezone, status, must_change_password,
27              onboarding_completed, primary_intent, last_login_at, created_at""";
28
29      public UserRepository(NamedParameterJdbcTemplate jdbc) {
30          super(jdbc, UserRepository::mapRow);
31      }
32
33      private static User mapRow(ResultSet rs, int rowNum) throws SQLException {
34          String intent = rs.getString("primary_intent");
35          return new User(
36                  uuid(rs, "id"),
37                  rs.getString("email"),
 ...
47                  instant(rs, "created_at"));
48      }
49
50      /** Looks up the signed-in user's own row. (Users only ever read themselves through this.) */
51      public Optional<User> findById(UUID id) {
52          return queryOne("SELECT " + COLUMNS + " FROM users WHERE id = :id", Map.of("id", id));
53      }
 ...
59      public boolean existsByEmail(String normalizedEmail) {
60          return count("SELECT count(*) FROM users WHERE email = :email",
61                  new MapSqlParameterSource("email", normalizedEmail)) > 0;
62      }
```

**Step 3 — What to highlight:**
- Line 23: `extends BaseJdbcRepository<User, UUID>`.
- Line 30: `super(jdbc, UserRepository::mapRow)`.
- Line 52: `queryOne(...)` and line 60: `count(...)`. Both are **inherited** methods.
- Line 36: `uuid(...)`, an inherited static helper.
- `:id` and `:email` in the SQL.

**Step 4 — What to explain:**
- Line 23: the child fills in the generic types. Now `queryOne` returns `Optional<User>`.
- Line 30: calls the parent constructor and passes a **method reference** (`UserRepository::mapRow`), meaning "use my `mapRow` method to turn each row into a `User`".
- Lines 33–48: JDBC gives a `ResultSet` (one database row). The code reads each column by name and builds a `User` object.
- Line 52: real SQL. `:id` is a **named parameter**. The value is bound separately, never pasted into the SQL text, which prevents SQL injection.
- Lines 25–27: a `static final` text block shared by all queries.

**Step 5 — What to speak:**
> "UserRepository is the child of BaseJdbcRepository with T = User and ID = UUID. It does not write any connection or Optional code itself. findById just calls the inherited queryOne, and existsByEmail calls the inherited count. mapRow converts one JDBC ResultSet row into a User object. All queries use named parameters like :email, which Spring sends as a PreparedStatement, so SQL injection is not possible."

**Step 6 — Possible faculty questions:**
- *Where is the connection opened?* Not in this class. Spring's `NamedParameterJdbcTemplate` borrows a connection from the HikariCP pool, which is configured in `application.yml` lines 13–22. See Demonstration 11.
- *What is a `ResultSet`?* JDBC's cursor over the rows a query returns. `rs.getString("email")` reads one column.
- *Why not JPA/Hibernate?* It was a design decision to write explicit SQL, so I can see and control every query. That matters for checking that each student only sees their own data.

---

### Demonstration 7: Abstraction with an interface + runtime polymorphism (AI providers)

**Step 1 — What to open, in this order** (all in the `ai/` folder):
1. `ai/AiProvider.java`
2. `ai/DisabledAiProvider.java`
3. `ai/HttpProviderSupport.java`
4. `ai/AnthropicProvider.java`
5. `ai/AiConfig.java`
6. `ai/AiGateway.java`

**Step 2 — What code to show:**

`AiProvider.java`, the interface (the **what**):

```java
 9  public interface AiProvider {
11      boolean isConfigured();
13      String name();
16      String model(AiRequest.Tier tier);
18      AiResponse complete(AiRequest request);
21      AiResponse stream(AiRequest request, Consumer<String> onText);
22  }
```

`DisabledAiProvider.java`, implementation 1:

```java
 7  public class DisabledAiProvider implements AiProvider {
 9      @Override public boolean isConfigured() { return false; }
11      @Override public String name() { return "none"; }
15      @Override public AiResponse complete(AiRequest request) { throw AiUnavailableException.notConfigured(); }
```

`HttpProviderSupport.java`, the shared abstract parent of the real providers:

```java
19  abstract class HttpProviderSupport implements AiProvider {
21      protected final AiProperties props;
 ...
38      protected abstract HttpRequest.Builder authorize(HttpRequest.Builder b);
```

`AnthropicProvider.java`, implementation 2:

```java
14  public class AnthropicProvider extends HttpProviderSupport {
22      @Override public String name() { return "anthropic"; }
29      @Override
30      protected HttpRequest.Builder authorize(HttpRequest.Builder b) {
31          return b.header("x-api-key", props.apiKey()).header("anthropic-version", "2023-06-01");
32      }
51      @Override
52      public AiResponse complete(AiRequest r) {
53          JsonNode j = send(build(url(), body(r, false)));
```

`AiConfig.java`, which object is created:

```java
13      public AiProvider aiProvider(AiProperties props, JsonMapper mapper) {
14          if (!props.isConfigured()) {
15              return new DisabledAiProvider();
16          }
17          return "anthropic".equalsIgnoreCase(props.provider())
18                  ? new AnthropicProvider(props, mapper)
19                  : new OpenAiCompatibleProvider(props, mapper);
20      }
```

`AiGateway.java`, the user of the abstraction:

```java
37      private final AiProvider provider;
 ...
73      public AiResponse complete(AiRequest request) {
74          return run(request, () -> provider.complete(request));
75      }
 ...
82      public <T> T completeJson(AiRequest request, Class<T> type) {
83          return completeJson(request, type, true);
84      }
87      public <T> T completeJson(AiRequest request, Class<T> type, boolean validate) {
88          return completeJson(request, type, validate, v -> { });
89      }
92      public <T> T completeJson(AiRequest request, Class<T> type, boolean validate, java.util.function.Consumer<T> check) {
```

**Step 3 — What to highlight:**
- `interface` (`AiProvider.java` line 9).
- `implements AiProvider` (`DisabledAiProvider.java` line 7).
- `abstract` + `protected abstract authorize` (`HttpProviderSupport.java` lines 19 and 38).
- `extends HttpProviderSupport` (`AnthropicProvider.java` line 14).
- The return type `AiProvider` and the three different `new` objects (`AiConfig.java` lines 13–19).
- `private final AiProvider provider;` (`AiGateway.java` line 37).
- The three `completeJson` methods (`AiGateway.java` lines 82, 87, 92).

**Step 4 — What to explain:**
- **Abstraction:** `AiProvider` lists *what* any AI provider must do. *How* is hidden inside each class: URLs, the API-key header and JSON formats.
- **Implementations:**
  - `DisabledAiProvider` implements the interface directly. Every call says "not configured", which is the case on my laptop because there is no API key.
  - `HttpProviderSupport` is an **abstract class that implements the interface**. It holds the shared HTTP code and leaves one abstract method, `authorize`, because each vendor sends its key differently.
  - `AnthropicProvider` **extends** it and fills in `authorize` and `complete`. This is multilevel: interface → abstract class → concrete class.
- **Runtime polymorphism:**
  - `AiConfig` returns the type `AiProvider`, but the real object depends on configuration.
  - `AiGateway` always calls `provider.complete(...)` (line 74), and Java runs the matching class's method.
- **Overloading:** `completeJson` has three versions with 2, 3 and 4 parameters. The short ones fill in default values and call the longest one.
- **Generics:** `<T> T completeJson(..., Class<T> type)` returns an object of whatever class you ask for.

**Step 5 — What to speak:**
> "AiProvider is an interface. It only says what an AI provider must do, like complete a request. It does not say how. There are three implementations: DisabledAiProvider, used when no key is configured, which is the case now; AnthropicProvider; and OpenAiCompatibleProvider. The two real ones share an abstract class, HttpProviderSupport, which contains the common HTTP and timeout code and leaves only authorize abstract, because each company sends the key in a different header. AiConfig decides at startup which object to create, but the return type is just AiProvider. AiGateway only holds an AiProvider and calls provider.complete, so the same line behaves differently depending on the real object. That is abstraction plus runtime polymorphism. And completeJson is overloaded three times with different parameters."

**Step 6 — Possible faculty questions:**
- *What is the benefit?*
  - To add another AI company I write one new class.
  - `AiGateway` and all features that use AI do not change.
  - When there is no key, the app still works, because the disabled provider is used.
- *Is AI actually working in your demo?* No API key is configured, so `DisabledAiProvider` is active. The app shows "AI not connected" and everything else works. The real providers were tested against a fake local HTTP server, not a live AI service.
- *Why is `HttpProviderSupport` not public?* It is package-private, so only classes in the `ai` package can use it. That is extra hiding.
- *Overloading vs overriding here?* `completeJson` ×3 in the same class is overloading. `AnthropicProvider.complete` replacing the interface method is overriding.

---

### Demonstration 8: Polymorphism through the Strategy pattern (grading answers)

**Step 1 — What to open, in this order:**
1. `practice/eval/QuestionEvaluator.java`
2. `practice/eval/ChoiceEvaluators.java`
3. `practice/eval/EvaluatorFactory.java`
4. `practice/PracticeService.java` (press Ctrl + G and type 440)

**Step 2 — What code to show:**

```java
 6  public interface QuestionEvaluator {
 8      boolean supports(String questionType);
10      Evaluation evaluate(QuestionSpec question, JsonNode response);
11  }
```

```java
39      public static class Mcq implements QuestionEvaluator {
40          @Override public boolean supports(String t) { return "MCQ".equals(t); }
41
42          @Override
43          public Evaluation evaluate(QuestionSpec q, JsonNode response) {
44              Set<String> correct = strings(q.key().path("correct"));
45              Set<String> chosen = strings(response.path("selected"));
46              if (chosen.size() != 1) {
47                  return Evaluation.of(0, q.marks(), "Choose one answer.", "UNKNOWN");
48              }
49              String pick = chosen.iterator().next();
50              if (correct.contains(pick)) {
51                  return Evaluation.of(q.marks(), q.marks(), "Correct.", "NONE");
52              }
 ...
89      public static class TrueFalse implements QuestionEvaluator {
90          @Override public boolean supports(String t) { return "TRUE_FALSE".equals(t); }
```

```java
11      private final List<QuestionEvaluator> evaluators = List.of(new ChoiceEvaluators.Mcq(), new ChoiceEvaluators.MultiSelect(),
12              new ChoiceEvaluators.TrueFalse(), new TextEvaluators.FillBlank(), new TextEvaluators.Numerical(), new TextEvaluators.Ordering(),
13              new JournalEntryEvaluator(), new RubricEvaluator(), new CodeEvaluator());
14
15      public QuestionEvaluator forType(String type) {
16          return evaluators.stream().filter(e -> e.supports(type)).findFirst()
17                  .orElseThrow(() -> new ValidationException("This question type cannot be graded yet."));
18      }
```

```java
440             ev = evaluators.forType(q.type()).evaluate(q.spec(), response);
```

**Step 3 — What to highlight:**
- The interface method `evaluate` (line 10).
- `implements QuestionEvaluator` on `Mcq` (line 39) and `TrueFalse` (line 89).
- `List<QuestionEvaluator>` holding nine different objects (`EvaluatorFactory.java` line 11).
- The stream + lambda (line 16).
- The single call on `PracticeService.java` line 440.

**Step 4 — What to explain:**
- Each evaluator is a **strategy**, one grading algorithm per answer type.
- The list is declared as `List<QuestionEvaluator>`, the interface type, but contains `Mcq`, `TrueFalse` and other objects. Any implementation can be stored as the interface type.
- `forType` uses a stream: go through the list, keep the one whose `supports(type)` is true, take the first. Line 17 throws if none exists.
- `PracticeService` line 440 does not know the concrete class. Java calls the correct `evaluate` at runtime.
- `Mcq` and `TrueFalse` are **static nested classes** inside `ChoiceEvaluators`, which groups related classes in one file.

**Step 5 — What to speak:**
> "This is where polymorphism does real work. Every answer type has its own evaluator class that implements the same interface, QuestionEvaluator. MCQ checks that exactly one option was chosen; true/false compares a boolean. The factory keeps all nine objects in one List of the interface type and uses a stream with a lambda to find the right one. Then PracticeService grades every question with this single line. The same evaluate call behaves differently for each question type, and to add a new type I only add a new class."

**Step 6 — Possible faculty questions:**
- *Why not an if/else chain on the type?* It would grow with every type and mix all grading rules in one method. Separate classes are easier to test (see `EvaluatorsTest`) and to extend.
- *Is grading done in the browser?* No. Grading is always on the server, in Java. The browser never receives the correct answers before you submit.
- *What happens after grading?* `PracticeService.java:450` publishes an `AttemptGradedEvent`. `MasteryService` updates the mastery state, and after the database commit `MotivationListener` awards XP. This is the Observer pattern.

---

### Demonstration 9: Template Method (abstract methods, `final`, `static final`)

**Step 1 — What to open:**
- `planner/AbstractPlanner.java`.
- Then `planner/ExamPlanner.java` (press Ctrl + G and type 39, then 56).

**Step 2 — What code to show:**

```java
13  public abstract class AbstractPlanner<I> {
15      public static final int MIN_SESSION = 25;
16      public static final int MAX_SESSION = 50;
17      public static final double SLACK = 0.15;
18
19      public final PlanResult plan(I input) {
20          List<LocalDate> days = days(input);
21          return compose(input, days);
22      }
25      protected abstract List<LocalDate> days(I input);
27      protected abstract PlanResult compose(I input, List<LocalDate> days);
```

```java
39  public class ExamPlanner extends AbstractPlanner<PlanInput> {
 ...
56      @Override
57      protected List<LocalDate> days(PlanInput in) {
58          List<LocalDate> days = new ArrayList<>();
59          for (LocalDate d = in.today(); d.isBefore(in.examDate()); d = d.plusDays(1)) {
60              days.add(d);
61          }
62          return days;
63      }
```

**Step 3 — What to highlight:**
- `abstract` methods with no body (lines 25 and 27).
- `public final` on `plan` (line 19).
- `static final` constants (lines 15–17).
- `extends` and `@Override` in `ExamPlanner`.

**Step 4 — What to explain:**
- `plan()` is the **template**: first get the days, then compose the plan. It is `final`, so no child can change the order of the steps.
- `days()` and `compose()` are `abstract`. Every child **must** write them:
  - `ExamPlanner.days()` returns every day until the exam.
  - `SkillPlanner.days()` (`SkillPlanner.java:41`) returns one entry per week for skill learning.
- The constants mean sessions are 25–50 minutes and 15% of each day is kept free.

**Step 5 — What to speak:**
> "AbstractPlanner uses the Template Method pattern. The plan method is final, so the steps are fixed: first find the days, then fill them. But days and compose are abstract, so each planner decides the details. ExamPlanner plans every day until the exam; SkillPlanner plans week by week. The constants say sessions are 25 to 50 minutes and 15% of the time is kept as a buffer."

**Step 6 — Possible faculty questions:**
- *What if `ExamPlanner` did not implement `days()`?* It would not compile, unless `ExamPlanner` itself were declared abstract.
- *Why make `plan` final?* So every planner follows the same safe steps, including the 15% buffer.

---

### Demonstration 10: Enum, static block, collections

**Step 1 — What to open:**
1. `mastery/MasteryState.java`
2. `mastery/MasteryEngine.java`
3. `mastery/DependencyGraph.java`

**Step 2 — What code to show:**
- `MasteryState.java` lines 6–25: the enum with a `label` field and a constructor.
- `MasteryEngine.java` lines 16–34: `final class`, `private` constructor, `static final ALPHA = 0.3`, `EnumMap` and `static { ... }`.
- `MasteryEngine.java` line 46:

```java
46          m.score = round(clamp(m.score + alpha * (e.outcome() - m.score)));
```

- `DependencyGraph.java` lines 21–22 (`Map<UUID, Set<UUID>>`) and lines 92–103 (`topologicalOrder` with `Deque` and `ArrayList`).

**Step 3 — What to highlight:**
- Enum constants with labels.
- `static final`.
- The `static` block.
- The formula on line 46.
- `Map`, `Set` and `Deque`.

**Step 4 — What to explain:**
- **The enum** fixes the seven allowed learning states.
- **The `ALLOWED` map** lists which state can move to which. Any other change throws `IllegalStateException` (line 194).
- **The score update (line 46)** is an exponential moving average: `new = old + 0.3 × (result − old)`. Recent answers matter more, but one answer cannot change everything.
- **`DependencyGraph`**:
  - stores each topic's prerequisites in a `Map` of `Set`s;
  - refuses cycles (`addEdge`, line 34);
  - orders topics so prerequisites come first, using Kahn's algorithm with a queue (`Deque`).

**Step 5 — What to speak:**
> "MasteryState is an enum with seven fixed states, each with a readable label. MasteryEngine is a final utility class with only static methods. Its static block fills an EnumMap with the allowed state changes, so an invalid change is impossible. Line 46 updates the score with a moving average, with alpha 0.3. DependencyGraph uses a Map of Sets to store prerequisites and a Deque to sort topics so prerequisites always come first."

**Step 6 — Possible faculty questions:**
- *Why `EnumMap` instead of `HashMap`?* It is designed for enum keys, so it is faster and keeps enum order.
- *When does the static block run?* Once, when the JVM first loads the class.
- *Can one perfect quiz mark a topic as mastered?* No. Mastery also needs a retention check passed at least 7 days later and evidence on at least 2 different days. The unit test `onePerfectQuizIsNeverMastered` proves it.

---

### Demonstration 11: The complete register flow (frontend → Java → JDBC → PostgreSQL)

**Step 1 — What to open, in this order:**
1. `frontend/src/lib/api/endpoints.ts`, line 20
2. `auth/controller/AuthController.java`, lines 50–62
3. `auth/dto/RegisterRequest.java`
4. `auth/service/AuthService.java`, lines 79–99
5. `user/repository/UserRepository.java`, lines 73–88
6. `backend/src/main/resources/application.yml`, lines 13–22
7. `backend/src/main/resources/db/migration/V1__baseline.sql`, lines 7–26

**Step 2 — What code to show:**

Frontend (`endpoints.ts` line 20):

```ts
20      register: (body: RegisterRequest) => api.post<User>('/api/auth/register', body),
```

Controller:

```java
50      @PostMapping("/register")
51      @Operation(summary = "Create a student account and sign in")
52      public ResponseEntity<UserResponse> register(@Valid @RequestBody RegisterRequest body,
53                                                   HttpServletRequest request, HttpServletResponse response) {
54          User user = authService.register(body);
 ...
59          sessions.startSession(auth, false, request, response);
60          authService.recordLogin(user.id());
61          return ResponseEntity.status(HttpStatus.CREATED).body(UserResponse.from(user));
62      }
```

Service: `AuthService.java` lines 79–99. Show `normalizeEmail`, `passwordPolicy.check`, `existsByEmail`, `encoder.encode(...)` (BCrypt hashing) and the `try/catch`.

Repository: `UserRepository.insert` (lines 73–88), the `INSERT INTO users ... RETURNING id` statement.

Configuration (`application.yml`):

```yaml
13    datasource:
14      url: ${DB_URL:jdbc:postgresql://localhost:5432/smartstudy}
15      username: ${DB_USERNAME:smartstudy}
16      password: ${DB_PASSWORD:}
17      hikari:
18        pool-name: SmartStudyPool
19        maximum-pool-size: 10
```

Table (`V1__baseline.sql`): `CREATE TABLE users (...)` (line 7) and `CREATE UNIQUE INDEX users_email_uq ON users (email);` (line 26).

**Step 3 — What to highlight:**
- The URL `/api/auth/register` in both the frontend and Java (`@RequestMapping("/api/auth")` + `@PostMapping("/register")`).
- `@Valid`.
- `encoder.encode(...)`.
- `INSERT ... RETURNING id`.
- `jdbc:postgresql://localhost:5432/smartstudy`.
- The unique index.

**Step 4 — What to explain:** see `05_Backend_JDBC_Database_Flow.md` for the full eight steps. Short version:
1. React sends JSON to `/api/auth/register`.
2. `AuthController` receives it; `@Valid` checks the rules in `RegisterRequest`.
3. `AuthService.register` lower-cases the email, checks the password policy and makes sure the email is not taken.
4. It hashes the password with BCrypt.
5. `UserRepository.insert` runs the SQL through JDBC using a pooled connection to PostgreSQL. PostgreSQL returns the new id.
6. Default preferences are saved. All of this is one `@Transactional` unit, so either everything is saved or nothing is.
7. A session is started, and the response is HTTP 201 with the user as JSON, without the password hash.

**Step 5 — What to speak:**
> "Let me follow one real action, registration, through all layers. The React page calls api.post on /api/auth/register. In Java, AuthController's register method receives it; @Valid checks the rules written as annotations in RegisterRequest. The controller calls AuthService.register, which normalises the email, checks the password rules and makes sure the email is not already used. The password is never stored as plain text: encoder.encode hashes it with BCrypt. Then UserRepository.insert runs an INSERT statement through Spring JDBC. The connection comes from the HikariCP pool configured in application.yml, which points to the PostgreSQL database smartstudy on port 5432. The users table was created by this Flyway migration, and its unique index guarantees one account per email. Finally the controller returns 201 Created with the user as JSON."

**Step 6 — Possible faculty questions:**
- *Where is the password stored?* Only as a BCrypt hash in the column `users.password_hash`. `UserResponse` never includes it.
- *Where is the database password?* In the `.env` file, which is never committed. `application.yml` only references `${DB_PASSWORD}`.
- *What if the email already exists?* There is a 409 `EMAIL_TAKEN` error, either from the check on line 83 or from the unique index caught on line 92.
- *Where is the data physically stored?* In the PostgreSQL server's data directory, either on the Windows installation or in the Docker volume `smartstudy-pgdata`, depending on how PostgreSQL was installed.
