# 03 — Other Java Concepts Used in My Project

Every concept below appears in the real code. Paths are relative to `backend/src/main/java/com/smartstudy/`.

For each concept you get:
1. the file and line numbers;
2. the real code;
3. a simple explanation;
4. why the project uses it;
5. sentences to say out loud.

---

## 1. Classes and objects

**File:** `practice/eval/EvaluatorFactory.java`, lines 11–13

```java
11      private final List<QuestionEvaluator> evaluators = List.of(new ChoiceEvaluators.Mcq(), new ChoiceEvaluators.MultiSelect(),
12              new ChoiceEvaluators.TrueFalse(), new TextEvaluators.FillBlank(), new TextEvaluators.Numerical(), new TextEvaluators.Ordering(),
13              new JournalEntryEvaluator(), new RubricEvaluator(), new CodeEvaluator());
```

**Explanation:** a class is a blueprint, and an object is one thing built from that blueprint with `new`. Here nine objects are created from nine evaluator classes.

**Why:** each object knows how to grade one kind of answer.

**Say:** "A class is the design and an object is the real thing made from it. In EvaluatorFactory I create nine evaluator objects with the new keyword, one for each question type, and keep them in a list."

Most service and repository objects are not created with `new` in my code. Spring creates one object of each `@Service`, `@Repository` and `@Component` class at startup and passes it to whoever needs it. This is called dependency injection, explained in section 2.

---

## 2. Constructors (and constructor injection)

**File:** `auth/service/AuthService.java`, lines 53–67

```java
53      public AuthService(UserRepository users, PreferencesRepository preferences,
54                         CompanionSettingsRepository companionSettings, PasswordEncoder encoder,
55                         PasswordPolicy passwordPolicy, AuthenticationManager authenticationManager,
56                         LoginRateLimiter rateLimiter, AppProperties props, Clock clock, ApplicationEventPublisher events) {
57          this.users = users;
58          this.preferences = preferences;
 ...
66          this.events = events;
67      }
```

**Explanation:**
- A constructor runs once, when the object is created. It has the same name as the class and no return type.
- `this.users = users` copies the parameter into the field.
- Spring sees this constructor and automatically passes in the `UserRepository` and the other objects it needs. This is **constructor injection**.

**Other constructor examples:**
- `NotFoundException.java:10` calls the parent constructor with `super(...)`.
- `ValidationException.java:14–16` calls another constructor of the same class with `this(message, List.of())`. This is constructor chaining.
- `MasteryState.java:19` is an **enum constructor**: `MasteryState(String label)`.

**Say:** "AuthService gets everything it needs through its constructor. Spring creates the objects and passes them in. This is called constructor injection. It makes the class easy to test, because in tests I can pass different objects."

---

## 3. Methods (instance and static)

**File:** `auth/service/AuthService.java`, lines 69–71 and 79–99

```java
69      public static String normalizeEmail(String email) {
70          return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
71      }
 ...
79      @Transactional
80      public User register(RegisterRequest request) {
81          String email = normalizeEmail(request.email());
82          passwordPolicy.check(request.password(), email);
83          if (users.existsByEmail(email)) {
84              throw emailTaken();
85          }
```

**Explanation:**
- `register(...)` is an instance method. It uses the object's fields (`users`, `passwordPolicy`).
- `normalizeEmail(...)` is `static`. It belongs to the class, not to an object, and uses no fields, so it can be called as `AuthService.normalizeEmail(x)`.

**Say:** "register is an instance method because it uses this object's repositories. normalizeEmail is static because it only trims and lower-cases the text, so it does not need any object."

---

## 4. Access modifiers

| Modifier | Real example | Meaning |
|---|---|---|
| `public` | `AppException.getCode()` (line 33) | Any class may call it |
| `protected` | `BaseJdbcRepository.queryOne(...)` (line 44); `AppException`'s constructor (line 17) | Only subclasses (and the same package) may use it |
| package-private (no word) | `abstract class HttpProviderSupport` (`ai/HttpProviderSupport.java:19`) and its constructor (line 25) | Only classes in the `ai` package may see it |
| `private` | `AppException.status` (line 14); `AuthService.emailTaken()` (line 130) | Only this class may use it |

**Say:** "I use all four levels. Fields are private. Helper methods for child classes are protected, like queryOne in BaseJdbcRepository. HttpProviderSupport has no modifier, so it is package-private: only the AI package can use it. That keeps it hidden from the rest of the project."

---

## 5. `static` and `final`

**File:** `mastery/MasteryEngine.java`, lines 16–34

```java
16  public final class MasteryEngine {
17      private MasteryEngine() {}
18
19      public static final double ALPHA = 0.3;
20      public static final double ALPHA_CARELESS = 0.1;
21      public static final double ALPHA_RETENTION = 0.4;
22
23      /** Every transition the engine may make. Anything else is a bug and throws. */
24      public static final Map<MasteryState, Set<MasteryState>> ALLOWED = new EnumMap<>(MasteryState.class);
25
26      static {
27          ALLOWED.put(NOT_STARTED, EnumSet.of(UPCOMING, CURRENTLY_LEARNING));
 ...
33          ALLOWED.put(NEEDS_REVISION, EnumSet.of(DEMONSTRATED_UNDERSTANDING));
34      }
```

**Explanation:**
- `final class` (line 16): nobody can extend it.
- `private` constructor (line 17): nobody can create an object of it. It is a utility class of static methods only.
- `static final` (lines 19–21): constants. There is one copy for the whole program, and it cannot change.
- `static { ... }` (lines 26–34): a static initialiser block. It runs once, when the class is loaded, and fills the table of allowed state changes.

**More:**
- `final` method: `AbstractPlanner.plan(...)` (`planner/AbstractPlanner.java:19`) cannot be overridden.
- `final` fields: every injected field, for example `private final UserRepository users;` (`AuthService.java:42`).

**Say:** "ALPHA is static final, so it is a constant shared by everyone. 0.3 is the learning rate of the mastery score. MasteryEngine is a final class with a private constructor, because it only has static methods and should never be instantiated or extended."

---

## 6. Method overloading and overriding

**Overloading** means the same name with different parameters, chosen at compile time.
- `ai/AiGateway.java` lines 82, 87, 92: three `completeJson(...)` methods.
- `planner/AbstractPlanner.java` lines 41, 46: two `sessions(...)` methods.
- `common/jdbc/BaseJdbcRepository.java` lines 44, 49, 53, 57: `queryOne` ×2 and `queryList` ×2.

```java
41      public static List<Integer> sessions(int minutes) {
42          return sessions(minutes, MAX_SESSION);
43      }
46      public static List<Integer> sessions(int minutes, int max) {
```

**Overriding** means a child class gives a new body for a parent or interface method, chosen at runtime.
- `NotFoundException.getTitle()` (line 15) overrides `AppException.getTitle()` (line 38).
- `ExamPlanner.days(...)` (line 57) overrides the abstract method from `AbstractPlanner` (line 25).
- Every `@Override` in `ChoiceEvaluators.java` (lines 40, 42, 64, 66, 90, 92) overrides an interface method.

**Say:** "Overloading is two methods with the same name but different parameters in the same class. For example, sessions(minutes) just calls sessions(minutes, 50). Overriding is a child class replacing a parent method, like NotFoundException's getTitle. The @Override annotation makes the compiler check that I really am overriding something."

---

## 7. Exception handling

**File:** `auth/service/AuthService.java`, lines 88–94: **try/catch**

```java
88          UUID id;
89          try {
90              id = users.insert(email, encoder.encode(request.password()), request.displayName().trim(), Role.STUDENT,
91                      timezone, props.consentVersion(), clock.instant());
92          } catch (DuplicateKeyException e) {
93              throw emailTaken();      // two registrations raced; the unique index caught it
94          }
```

**Explanation:**
- Line 83 already checks whether the email exists.
- But if two people register the same email at the same moment, PostgreSQL's unique index (`V1__baseline.sql` line 26) rejects the second insert.
- Spring then throws `DuplicateKeyException`. We catch it and throw our own friendly `ConflictException` instead.

**File:** `ai/HttpProviderSupport.java`, lines 48–59: **multiple catch blocks**

```java
48          try {
49              HttpResponse<String> res = client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
50              check(res.statusCode());
51              return mapper.readTree(res.body());
52          } catch (java.net.http.HttpTimeoutException e) {
53              throw new AiUnavailableException("AI_TIMEOUT", "The AI took too long to answer. Please try again in a moment.", e);
54          } catch (IOException e) {
55              throw new AiUnavailableException("AI_PROVIDER_ERROR", "The AI service could not be reached. Please try again.", e);
56          } catch (InterruptedException e) {
57              Thread.currentThread().interrupt();
58              throw new AiUnavailableException("AI_PROVIDER_ERROR", "The AI request was interrupted.", e);
59          }
```

The order matters. `HttpTimeoutException` is a subclass of `IOException`, so it must be caught first.

**Other exception handling in the project:**
- **Multi-catch** at `ai/AiGateway.java:97`: `catch (JacksonException | IllegalArgumentException e)`.
- **Central handler:** `common/exception/GlobalExceptionHandler.java` lines 31–44.
  - `@RestControllerAdvice` with `@ExceptionHandler(AppException.class)`.
  - Every exception thrown anywhere in the controllers becomes the same JSON error format.
  - Stack traces are never shown (`include-stacktrace: never` in `application.yml`).
- **Custom checked/unchecked:** all our exceptions extend `RuntimeException` (unchecked), so methods do not need `throws` clauses.

**Say:** "When saving a user, I catch DuplicateKeyException, which happens if two people register the same email at the same moment, and turn it into a clear message. All my own exceptions extend AppException. One GlobalExceptionHandler turns any of them into the same JSON error, so the frontend always gets the same format and no internal details leak."

---

## 8. Collections (List, Set, Map, Deque)

**File:** `mastery/DependencyGraph.java`, lines 21–43 and 92–103

```java
21      private final Map<UUID, Set<UUID>> prereqs = new LinkedHashMap<>();   // concept → prerequisites
22      private final Map<UUID, Set<UUID>> dependants = new HashMap<>();      // prerequisite → concepts that need it
 ...
29          prereqs.computeIfAbsent(id, k -> new LinkedHashSet<>());
 ...
92      public List<UUID> topologicalOrder() {
93          Map<UUID, Integer> inDegree = new LinkedHashMap<>();
94          prereqs.forEach((c, ps) -> inDegree.put(c, ps.size()));
95          Deque<UUID> ready = new ArrayDeque<>();
 ...
101         List<UUID> order = new ArrayList<>();
```

**Explanation:**
- `Map` stores key → value. Here: topic id → its prerequisite ids.
- `Set` has no duplicates. A topic cannot list the same prerequisite twice.
- `Deque` is a queue, used for Kahn's topological sort.
- `ArrayList` holds the final ordered list.
- `LinkedHashMap` and `LinkedHashSet` remember insertion order, so the output is predictable.

**Other collections in the project:**

| Collection | Where |
|---|---|
| `List.of(1, 3, 7, 14, 30, 60)` (immutable list) | `mastery/SpacedReview.java:9` |
| `EnumMap`, `EnumSet` | `MasteryEngine.java:24, 27` |
| `HashSet` with `retainAll` (set intersection) | `ChoiceEvaluators.java:73–74` |
| `ConcurrentHashMap` (thread-safe map) for the AI rate limiter | `AiGateway.java:43` |
| `LinkedHashMap` | Builds the JSON body: `AnthropicProvider.java:35` |

**Say:** "In DependencyGraph I store the prerequisite graph as a Map from each topic to a Set of its prerequisites. I use a Set so there are no duplicates, and a Deque as the queue in Kahn's algorithm to put prerequisites first."

---

## 9. Interfaces and abstract classes

These are covered in detail in `02_Four_OOP_Concepts.md`. Summary of real ones:
- **Interfaces:**
  - `ai/AiProvider.java`
  - `practice/eval/QuestionEvaluator.java`
  - `practice/code/CodeRunner.java`
  - `storage/StorageService.java`
  - `document/DraftStructurer.java`
- **Abstract classes:**
  - `common/exception/AppException.java`
  - `common/jdbc/BaseJdbcRepository.java`
  - `planner/AbstractPlanner.java`
  - `ai/HttpProviderSupport.java`

An interface can contain a **nested record**. See `practice/code/CodeRunner.java` line 6:

```java
 6      record Result(String stdout, String stderr, String status, double timeSeconds, boolean ok) {}
```

---

## 10. Packages and imports

**File:** `user/repository/UserRepository.java`, lines 1–16

```java
 1  package com.smartstudy.user.repository;
 3  import com.smartstudy.common.jdbc.BaseJdbcRepository;
 4  import com.smartstudy.user.model.PrimaryIntent;
 ...
14  import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
15  import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
16  import org.springframework.stereotype.Repository;
```

**Explanation:**
- `package` says which folder or namespace the class belongs to. It must match the folder path.
- `import` lets us use classes from other packages by their short name.

**Why:** the project is organised "package by feature": `user`, `auth`, `practice`, `mastery` and so on. Each feature keeps its controller, service and repository together.

**Say:** "Each feature has its own package, for example com.smartstudy.user.repository. The import lines bring in classes from my other packages and from Spring, like NamedParameterJdbcTemplate."

---

## 11. Annotations

| Annotation | Real place | What it tells Spring/Java |
|---|---|---|
| `@SpringBootApplication` | `SmartStudyApplication.java:15` | This is the app; scan `com.smartstudy` for components |
| `@RestController`, `@RequestMapping("/api/auth")` | `AuthController.java:29–30` | This class answers HTTP requests under `/api/auth`, returning JSON |
| `@PostMapping("/register")` | `AuthController.java:50` | This method handles `POST /api/auth/register` |
| `@Valid @RequestBody` | `AuthController.java:52` | Convert the JSON to `RegisterRequest` and validate it |
| `@NotBlank`, `@Email`, `@Size`, `@AssertTrue` | `RegisterRequest.java:10–23` | Validation rules with the messages shown to the user |
| `@Service`, `@Repository`, `@Component` | `AuthService.java:37`, `UserRepository.java:22`, `LoginRateLimiter.java:21` | Spring should create one object of this class |
| `@Transactional` | `AuthService.java:79` | Run the whole method in one database transaction (all or nothing) |
| `@Override` | `NotFoundException.java:14` | The compiler checks that this really overrides a method |
| `@Bean`, `@Configuration` | `AiConfig.java:9, 12` | This method creates an object Spring should manage |
| `@EventListener` | `MasteryService.java:32` | Run this method when an `AttemptGradedEvent` is published |
| `@Scheduled(cron = "0 17 3 * * *")` | `LoginRateLimiter.java:57` | Run every day at 03:17 to delete old login attempts |

**Say:** "Annotations are labels that give extra information to Java or Spring. For example, @PostMapping maps a URL to a method, @Transactional makes the method all-or-nothing in the database, and @NotBlank on RegisterRequest validates the input before my code even runs."

---

## 12. Generics

**File:** `common/jdbc/BaseJdbcRepository.java`, line 29, and `UserRepository.java`, line 23

```java
29  public abstract class BaseJdbcRepository<T, ID> {
 ...
44      protected Optional<T> queryOne(String sql, SqlParameterSource params) {
```

```java
23  public class UserRepository extends BaseJdbcRepository<User, UUID> {
```

**Explanation:**
- `T` and `ID` are type placeholders.
- `UserRepository` fills them with `User` and `UUID`, so its `queryOne(...)` returns `Optional<User>`.
- The compiler checks the types, so no casting is needed.

**More generics in the project:**
- **Generic method:** `public <T> T completeJson(AiRequest request, Class<T> type)` (`AiGateway.java:82`). It returns whatever type you ask for.
- **Generic class:** `AbstractPlanner<I>` (line 13), with `ExamPlanner extends AbstractPlanner<PlanInput>`.

**Say:** "BaseJdbcRepository is generic: T is the row type and ID is the key type. UserRepository says T is User and ID is UUID, so the same helper code returns real User objects without casting."

---

## 13. Lambda expressions, method references and streams

**File:** `practice/eval/EvaluatorFactory.java`, lines 15–18 (stream + lambda)

```java
15      public QuestionEvaluator forType(String type) {
16          return evaluators.stream().filter(e -> e.supports(type)).findFirst()
17                  .orElseThrow(() -> new ValidationException("This question type cannot be graded yet."));
18      }
```

**Explanation:**
- `e -> e.supports(type)` is a lambda: a short anonymous function.
- `.stream().filter(...).findFirst()` means "go through the list and take the first evaluator that supports this type".
- `orElseThrow(...)` throws an error if none matches.

**File:** `common/exception/GlobalExceptionHandler.java`, lines 49–52 (stream with `map`, `sorted`, `toList`)

```java
49          List<ValidationException.FieldError> errors = ex.getBindingResult().getFieldErrors().stream()
50                  .map(fe -> new ValidationException.FieldError(fe.getField(), fe.getDefaultMessage()))
51                  .sorted(Comparator.comparing(ValidationException.FieldError::field))
52                  .toList();
```

**Method references (`Class::method`):**
- `UserRepository::mapRow` (`UserRepository.java:30`) passes a method as the row mapper.
- `UserResponse::from` (`AuthService.java:127`).

**Lambdas in configuration:** `SecurityConfig.java` lines 57–79, for example `.csrf(csrf -> csrf.spa())`.

**Say:** "In EvaluatorFactory I use a stream with a lambda to find the evaluator that supports a question type, in one readable line instead of a loop. In GlobalExceptionHandler a stream converts every validation error into my own FieldError record and sorts them."

---

## 14. JDBC and database connectivity

There is a full explanation in `05_Backend_JDBC_Database_Flow.md`.

**File:** `user/repository/UserRepository.java`, lines 73–88 (INSERT with named parameters)

```java
73      public UUID insert(String email, String passwordHash, String displayName, Role role, String timezone,
74                         String consentVersion, Instant consentAt) {
75          MapSqlParameterSource p = new MapSqlParameterSource()
76                  .addValue("email", email)
77                  .addValue("hash", passwordHash)
 ...
83          return jdbc.queryForObject("""
84                  INSERT INTO users (email, password_hash, display_name, role, timezone, age_confirmed_18_plus,
85                                     consent_version, consent_at)
86                  VALUES (:email, :hash, :name, :role, :tz, true, :consentVersion, :consentAt)
87                  RETURNING id""", p, UUID.class);
88      }
```

**File:** `user/repository/UserRepository.java`, lines 33–48 (`ResultSet` → Java object)

```java
33      private static User mapRow(ResultSet rs, int rowNum) throws SQLException {
34          String intent = rs.getString("primary_intent");
35          return new User(
36                  uuid(rs, "id"),
37                  rs.getString("email"),
 ...
```

**Say:** "I use Spring JDBC, not an ORM. I write real SQL. Values are never glued into the SQL text: they are bound to named parameters like :email, so SQL injection is not possible. The mapRow method reads each column from the JDBC ResultSet and builds a User object."

---

## 15. Enums (with fields and constructors)

**File:** `mastery/MasteryState.java`, lines 6–25

```java
 6  public enum MasteryState {
 7      NOT_STARTED("Not started"),
 8      UPCOMING("Upcoming"),
 ...
13      MASTERED("Mastered");
15      public static final Set<MasteryState> STRONG = Set.of(DEMONSTRATED_UNDERSTANDING, MASTERED);
17      private final String label;
19      MasteryState(String label) {
20          this.label = label;
21      }
23      public String label() {
24          return label;
25      }
```

**Explanation:** an enum is a fixed set of named constants. Each constant here also carries a readable label, set through the enum's private constructor.

**Say:** "MasteryState is an enum with exactly seven values. Each value has a label like 'Needs practice' that the screen shows, so colour is never the only signal."

---

## 16. Records (Java 16+)

**Files:**
- `user/model/User.java:46`
- `auth/dto/RegisterRequest.java:9`
- `practice/eval/Evaluation.java:9`
- `practice/AttemptGradedEvent.java:7`

```java
 9  public record Evaluation(double score, double max, boolean correct, String feedback, String category, Map<String, Object> detail) {
11      public static Evaluation of(double score, double max, String feedback, String categoryWhenWrong) {
```

**Explanation:** a record is a compact class for holding data. Java writes the constructor, the private final fields, the accessors, `equals`, `hashCode` and `toString` automatically. Line 11 adds a **static factory method**, `of(...)`, that rounds the score and decides `correct`.

**Say:** "I use records for data that should not change: request bodies, results and events. They are encapsulated and immutable automatically, with much less code."

---

## 17. Newer Java language features (all genuinely used)

| Feature | Real place |
|---|---|
| Text blocks `"""..."""` for multi-line SQL | `UserRepository.java:83–87`, `LoginRateLimiter.java:37–39` |
| Switch expression with `->` | `motivation/MotivationListener.java:150–154` (`case "MOCK_EXAM" -> 40;`) |
| Pattern matching `instanceof` | `common/security/CurrentUser.java:22` (`auth.getPrincipal() instanceof AppUserPrincipal p`) and `GlobalExceptionHandler.java:39` |
| `var` (local type inference) | `practice/PracticeService.java:407` (`var graded = written.grade(userId, q, text);`) |
| `Optional` instead of returning `null` | `BaseJdbcRepository.java:46`; `AuthService.java:127` `.orElseThrow(...)` |
| Ternary operator `? :` | `AuthService.java:70` |

---

## 18. Design patterns in the code

| Pattern | Real place | One line |
|---|---|---|
| Strategy | `QuestionEvaluator` + evaluators | Each grading algorithm is its own class, swapped at runtime |
| Factory | `EvaluatorFactory.forType(...)`, `AiConfig.aiProvider(...)` | One place decides which object to create or use |
| Template Method | `AbstractPlanner.plan(...)` | Fixed steps; children fill in `days()` and `compose()` |
| Observer (events) | `PracticeService.java:450` publishes `AttemptGradedEvent`; `MasteryService.java:32–34` and `MotivationListener.java:46–48` listen | One action notifies several independent parts |
| Repository | `UserRepository` and others | All SQL for one table lives in one class |
| Dependency Injection | Constructors such as `AuthService.java:53` | Spring passes the needed objects in |

---

## 19. Multithreading / concurrency (light use; mention only if asked)

- `ai/AiGateway.java:43` uses `ConcurrentHashMap`. Many users' requests run at the same time, so the rate-limit map must be thread-safe.
- `application.yml` enables Java virtual threads: `spring.threads.virtual.enabled: true`.
- `HttpProviderSupport.java:57` restores the interrupt flag with `Thread.currentThread().interrupt()`.

I did not write my own `Thread` subclasses. Request threads are managed by the server (Tomcat), and background jobs use Spring's executor.
