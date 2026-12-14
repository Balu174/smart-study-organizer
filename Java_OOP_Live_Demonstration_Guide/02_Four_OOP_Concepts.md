# 02 — The Four OOP Concepts in My Actual Code

All four concepts are genuinely implemented in this project. For each one, this file gives the best real example first and then a second supporting example.

Paths are relative to `backend/src/main/java/com/smartstudy/`.

---

## 1. Encapsulation

**Meaning in simple words:** keep an object's data private, and let other classes reach it only through methods that the class chooses to offer. The class protects its own data.

### Main example: `common/exception/AppException.java` (lines 12–41)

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
41  }
```

**Lines to highlight**
- Lines 14–15: `private final`
- Lines 17–21: the constructor that sets the fields
- Lines 29–35: the public getters

**Why the variables are private**
- `status` is the HTTP status, such as 404. `code` is the machine-readable error code, such as `"NOT_FOUND"`.
- Every error response the browser receives is built from these two values, so no other class should be able to change them by mistake.
- `private` means only `AppException` itself can touch them.
- `final` means they are set once, in the constructor, and can never change afterwards.

**How other classes access the data**
- They can only **read** it, through `getStatus()`, `getCode()` and `getTitle()`.
- There are deliberately **no setters**. An error object is created once and is read-only after that.
- For example, `GlobalExceptionHandler` (line 43) calls `ex.getStatus()`, `ex.getCode()` and `ex.getTitle()`.

**What to say:**
> "Here in AppException, the two fields status and code are private and final. No other class can change them; they are set once in the constructor. Other classes, like our GlobalExceptionHandler, read them only through the public getter methods. I did not add setters on purpose, because an error should not change after it is created. That is encapsulation: the data is hidden and access is controlled."

### Supporting example: `common/exception/ValidationException.java` (lines 12–29)

```java
12      private final List<FieldError> fieldErrors;
 ...
18      public ValidationException(String message, List<FieldError> fieldErrors) {
19          super(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", message);
20          this.fieldErrors = List.copyOf(fieldErrors);
21      }
 ...
27      public List<FieldError> getFieldErrors() {
28          return fieldErrors;
29      }
```

Line 20 is a deeper level of encapsulation. `List.copyOf(...)` stores an **unmodifiable copy** of the list. Two things follow from this:
- The caller cannot change the list later through its own reference.
- A class that calls the getter cannot add or remove items from the returned list either.

### Supporting example: `user/model/User.java` (a Java `record`, lines 46–63)

```java
46  public record User(
47          UUID id,
48          String email,
49          String passwordHash,
 ...
58          Instant createdAt) {
59
60      public boolean isAdmin() {
61          return role == Role.ADMIN;
62      }
63  }
```

A `record` is a short way to write an encapsulated, immutable class. Java automatically makes each component a `private final` field. It also creates a public **accessor** method for each one, named `email()` rather than `getEmail()`.

Records have **no setters**. To change a user, the code calls an SQL update in `UserRepository` (for example `updateProfile(...)` at line 95) and then reads a fresh `User`.

### Be honest about this (in case faculty ask)

- `mastery/MasteryRow.java` (lines 9–30) has **public** fields such as `public double score;`. This is a deliberate exception: it is a short-lived working copy used only inside the mastery engine while it calculates. It is **not** a good encapsulation example, so do not show it as one.
- The project has no classic `setName(...)` style JavaBean setters on model classes. Its style is "immutable objects + getters/accessors". That is still encapsulation, and it is the stricter form.

---

## 2. Inheritance

**Meaning:** a child class reuses and extends a parent class (`extends`), or a class promises to provide the methods of an interface (`implements`).

Inheritance is genuinely used. Here are three real hierarchies.

### Main example A: the exception hierarchy

```
java.lang.RuntimeException          (Java's own class)
        ▲ extends
AppException  (abstract)            common/exception/AppException.java:12
        ▲ extends
NotFoundException, ConflictException, ValidationException, UnauthorizedException,
ForbiddenException, RateLimitedException, AiUnavailableException, AiBudgetExceededException,
StorageException, ExtractionFailedException, ComingLaterException     (11 subclasses)
```

`common/exception/NotFoundException.java` (lines 9–18):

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

**Lines to highlight**
- Line 9: `extends AppException`
- Line 11: `super(...)`
- Lines 14–17: `@Override`

**What is inherited**
- The private fields `status` and `code`. They exist inside every `NotFoundException` object, but the child cannot touch them directly.
- The getters `getStatus()` and `getCode()`.
- Everything from Java's `RuntimeException`: `getMessage()`, the stack trace, and the ability to be thrown.

**How the child adds its own behaviour**
- Line 11: `super(...)` calls the parent constructor with 404 and `"NOT_FOUND"`.
- Lines 14–17 override `getTitle()`.

**How it is used:** in `auth/service/AuthService.java` line 127:

```java
return users.findById(userId).map(UserResponse::from).orElseThrow(() -> new NotFoundException("Account"));
```

### Main example B: repositories inherit from a generic base class

`user/repository/UserRepository.java` (lines 23–31):

```java
23  public class UserRepository extends BaseJdbcRepository<User, UUID> {
 ...
29      public UserRepository(NamedParameterJdbcTemplate jdbc) {
30          super(jdbc, UserRepository::mapRow);
31      }
```

**What is inherited from `BaseJdbcRepository`**
- The `jdbc` field (`protected`, so children can use it).
- The helper methods `queryOne`, `queryList`, `count`, `updateWithVersion`.
- The column readers `uuid(...)` and `instant(...)`.

**How the child uses them**
- `UserRepository.findById` (line 52) simply calls the inherited `queryOne(...)`.
- `existsByEmail` (line 60) calls the inherited `count(...)`.

Seven repositories extend this base class:
- `UserRepository`
- `PreferencesRepository`
- `CompanionSettingsRepository`
- `CurriculumRepository`
- `AcademicProfileRepository`
- `DocumentRepository`
- `ExtractionJobRepository`

### Main example C: planners

`planner/ExamPlanner.java:39` and `planner/SkillPlanner.java:27`:

```java
public class ExamPlanner extends AbstractPlanner<PlanInput> {
public class SkillPlanner extends AbstractPlanner<SkillPlanner.SkillInput> {
```

Both inherit from `AbstractPlanner`:
- the `final` method `plan(...)`;
- the constants `MIN_SESSION`, `MAX_SESSION`, `SLACK`;
- the helpers `capacity(...)` and `sessions(...)`.

### Interface inheritance (`implements`)

| Interface | Implementations (real files) |
|---|---|
| `ai/AiProvider.java` | `DisabledAiProvider`; `HttpProviderSupport` (abstract), which is extended by `AnthropicProvider` and `OpenAiCompatibleProvider` |
| `practice/eval/QuestionEvaluator.java` | `ChoiceEvaluators.Mcq`, `.MultiSelect`, `.TrueFalse`, `TextEvaluators.FillBlank`, `.Numerical`, `.Ordering`, `JournalEntryEvaluator`, `RubricEvaluator`, `CodeEvaluator` |
| `practice/code/CodeRunner.java` | `Judge0CodeRunner`, `DisabledCodeRunner` |
| `storage/StorageService.java` | `LocalFileStorageService` |
| `document/DraftStructurer.java` | `AiDraftStructurer` |
| Spring's `UserDetails` | `common/security/AppUserPrincipal.java:19` (`implements UserDetails, CredentialsContainer`) |

`AnthropicProvider` shows **multilevel inheritance**:
- `AnthropicProvider` extends `HttpProviderSupport`;
- `HttpProviderSupport` implements `AiProvider`.

**What to say:**
> "Inheritance is used in three places. First, all my error classes extend one abstract parent, AppException. NotFoundException calls super with status 404 and reuses the parent's fields and getters. Second, my repositories, like UserRepository, extend BaseJdbcRepository and reuse its query methods instead of repeating JDBC code. Third, ExamPlanner and SkillPlanner extend AbstractPlanner. This avoids duplicate code."

---

## 3. Polymorphism

**Meaning:** "many forms". The same method call behaves differently depending on which object actually receives it.

### Main example (runtime polymorphism through an interface): question evaluators

**Step 1. The interface:** `practice/eval/QuestionEvaluator.java` (lines 6–11)

```java
 6  public interface QuestionEvaluator {
 8      boolean supports(String questionType);
10      Evaluation evaluate(QuestionSpec question, JsonNode response);
11  }
```

**Step 2. Different implementations:** `practice/eval/ChoiceEvaluators.java`

```java
39      public static class Mcq implements QuestionEvaluator {
40          @Override public boolean supports(String t) { return "MCQ".equals(t); }
 ...
43          public Evaluation evaluate(QuestionSpec q, JsonNode response) {   // exactly one choice must be right
 ...
89      public static class TrueFalse implements QuestionEvaluator {
90          @Override public boolean supports(String t) { return "TRUE_FALSE".equals(t); }
 ...
93          public Evaluation evaluate(QuestionSpec q, JsonNode response) {   // compares true/false
```

**Step 3. One list holds all of them as the interface type:** `practice/eval/EvaluatorFactory.java` (lines 11–18)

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

**Step 4. One single call grades every type:** `practice/PracticeService.java` line 440

```java
440             ev = evaluators.forType(q.type()).evaluate(q.spec(), response);
```

**Explanation**
- `PracticeService` does not know or care whether the question is an MCQ or a true/false question. It just calls `evaluate(...)`.
- Java decides **at runtime** which class's `evaluate` method runs. This is called dynamic method dispatch.
- To add a new question type, you add one new class. `PracticeService` does not change.

### Second runtime example: the AI provider is chosen at startup

`ai/AiConfig.java` (lines 12–20):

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

`ai/AiGateway.java` line 74 always calls:

```java
74          return run(request, () -> provider.complete(request));
```

What `provider.complete(...)` does depends on which object was created:
- **`DisabledAiProvider`** (line 15) throws "AI not configured". This is what happens on your laptop, because there is no key.
- **`AnthropicProvider`** (lines 51–62) sends an HTTP request to Anthropic.

### Method overriding (compile-time declaration, runtime behaviour)

- `NotFoundException.getTitle()` (line 15) returns `"Not found"`.
- `ValidationException.getTitle()` (line 32) returns `"Some fields need attention"`.
- The parent `AppException.getTitle()` (line 38) returns the default HTTP phrase.

`GlobalExceptionHandler` line 43 calls `ex.getTitle()` on an `AppException` variable. Whichever subclass object was actually thrown, that subclass's version runs.

### Method overloading (compile-time polymorphism)

Overloading means the same method name with different parameter lists. Real examples:

| File | Overloaded methods |
|---|---|
| `ai/AiGateway.java` lines 82, 87, 92 | `completeJson(request, type)`, `completeJson(request, type, validate)`, `completeJson(request, type, validate, check)`. Each shorter one calls the longer one with defaults. |
| `common/jdbc/BaseJdbcRepository.java` lines 44 and 49 | `queryOne(String, SqlParameterSource)` and `queryOne(String, Map<String, ?>)` |
| `planner/AbstractPlanner.java` lines 41 and 46 | `sessions(int minutes)` and `sessions(int minutes, int max)` |
| `common/exception/ValidationException.java` lines 14 and 18 | Two constructors (constructor overloading) |

**What to say:**
> "My best polymorphism example is grading. QuestionEvaluator is an interface, and there are nine evaluator classes, one per answer type. PracticeService has just one line: `evaluators.forType(type).evaluate(...)`. At runtime Java runs the evaluate method of the actual object: MCQ, true/false and so on. That is runtime polymorphism. I also use overloading, for example the three completeJson methods in AiGateway with different parameters."

---

## 4. Abstraction

**Meaning:** show *what* something does and hide *how* it does it. In Java this is done with interfaces and abstract classes.

### Main example: interface `ai/AiProvider.java` (lines 9–22)

```java
 9  public interface AiProvider {
11      boolean isConfigured();
13      String name();
16      String model(AiRequest.Tier tier);
18      AiResponse complete(AiRequest request);
21      AiResponse stream(AiRequest request, Consumer<String> onText);
22  }
```

**What is exposed:** five methods. "Are you configured? What is your name? Complete this request."

**What is hidden**
- Which company's API is called.
- The URL and the HTTP headers. For example, the API key header is set only in `AnthropicProvider.authorize(...)`, line 31.
- The JSON format and the timeouts.

**How the rest of the project uses it**
- `AiGateway` (line 37) stores only `private final AiProvider provider;`. It never mentions Anthropic or OpenAI.
- The companion, lesson generator and document structurer all call `AiGateway`, never a vendor class.

### Abstract class example 1: `common/jdbc/BaseJdbcRepository.java` (lines 29–47)

```java
29  public abstract class BaseJdbcRepository<T, ID> {
31      protected final NamedParameterJdbcTemplate jdbc;
32      private final RowMapper<T> rowMapper;
 ...
44      protected Optional<T> queryOne(String sql, SqlParameterSource params) {
45          List<T> rows = jdbc.query(sql, params, rowMapper);
46          return rows.isEmpty() ? Optional.empty() : Optional.of(rows.getFirst());
47      }
```

- `abstract` means nobody can write `new BaseJdbcRepository(...)`. It exists only to be extended.
- Child repositories just write `queryOne("SELECT ...", params)`. They do not have to repeat how rows are mapped, or how "zero or one row" is turned into an `Optional`.

### Abstract class example 2: `planner/AbstractPlanner.java` (lines 13–27), the Template Method pattern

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

- Line 19 `plan(...)` is `final`: the steps ("find the days, then fill them") are fixed for every planner.
- Lines 25 and 27 are `abstract` methods. They have no body here, and each child **must** provide one:
  - `ExamPlanner.days(...)` (line 57) returns every day up to the exam.
  - `SkillPlanner.days(...)` (line 41) returns one entry per week.

### Abstract class + interface together: `ai/HttpProviderSupport.java` (lines 19–38)

```java
19  abstract class HttpProviderSupport implements AiProvider {
 ...
38      protected abstract HttpRequest.Builder authorize(HttpRequest.Builder b);
```

This class holds the shared HTTP code: the timeout (line 28), sending the request (lines 47–60) and error mapping. Each vendor only fills in `authorize(...)`, because each vendor sends its API key differently.

### Abstraction vs encapsulation (a very common viva question)

| | Encapsulation | Abstraction |
|---|---|---|
| Question it answers | "Who may touch this data?" | "What does the user of this class need to know?" |
| Tool in Java | `private` fields + getters | `interface`, `abstract class` |
| My example | `AppException`'s private `status` and `code` | `AiProvider` hides which AI vendor is used |

**What to say:**
> "Abstraction means the caller only knows what a class can do, not how. AiProvider is an interface with methods like complete. AiGateway uses only this interface, so it does not know whether the real object talks to Anthropic, to an OpenAI-compatible server, or is the disabled provider. I also have abstract classes: BaseJdbcRepository hides the JDBC details, and AbstractPlanner fixes the planning steps but leaves days() and compose() abstract for each planner."
