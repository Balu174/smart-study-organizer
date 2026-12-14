# 06 — Complete Presentation Script (about 12–14 minutes)

**How to use this script**
- Read each "Say" block aloud while practising. After two or three practices, speak from memory using the "Show" column.
- Times are approximate. If you are short of time, skip the parts marked *(optional)*.
- Java paths start with `backend/src/main/java/com/smartstudy/`.

**Before you begin**
- VS Code is open on the project with a large font.
- `.env` is **closed**.
- Optional: backend and frontend are running, and the browser is open at `http://localhost:5173`.

---

## Section 1 — Project introduction (1.5 min)

| | |
|---|---|
| **Do** | Show the app's landing or dashboard page in the browser. If it is not running, show `README.md` in VS Code. |
| **Show** | Browser: dashboard with "Next up" and the Must do / Should do / Explore lanes |
| **Faculty should understand** | What the project is and who it is for |

**Say:**
> "Good morning. Our project is the Smart Study Organizer, an AI-assisted adaptive learning web application for college students.
> A student has two kinds of learning at the same time: the university syllabus and exams, and personal skills like Python or Excel. Usually these are managed with separate tools, and none of them knows what the student has actually understood.
> Our app brings both into one account. It organises the syllabus, gives lessons and practice questions, grades answers on the server, tracks mastery of each topic based on evidence, makes an exam study plan, and recommends what to do next.
> The AI features are optional; the whole app works without an AI key, as you can see now.
> In this presentation I will focus on the Java backend and show how we used Java OOP concepts in the real code."

---

## Section 2 — Project architecture (1.5 min)

| | |
|---|---|
| **Do** | Switch to VS Code. Collapse everything, then expand only `frontend/src` and `backend/src/main/java/com/smartstudy`. |
| **Show** | The folder tree. Optionally `docker-compose.yml` and `backend/src/main/resources/application.yml`. |
| **Faculty should understand** | Three tiers: React → Java → PostgreSQL. The browser never talks to the database. |

**Say:**
> "The project has three parts.
> First, the frontend, in this frontend folder, written in React and TypeScript. It only shows screens and sends requests.
> Second, the backend, written in Java 21 with Spring Boot. It contains all the business rules and is the only part that talks to the database.
> Third, the PostgreSQL database, which stores everything: 64 tables created automatically by 11 Flyway migration scripts.
> The frontend sends JSON over HTTP to the backend on port 8080. The backend uses JDBC to run SQL on PostgreSQL on port 5432. Docker is optional; it is just one way to run PostgreSQL. On my laptop I installed PostgreSQL directly."

---

## Section 3 — Java backend explanation (1.5 min)

| | |
|---|---|
| **Do** | Open `SmartStudyApplication.java`. Then expand the `auth` folder to show `controller`, `dto` and `service`. |
| **Show** | `main` method at line 21. The packages. |
| **Faculty should understand** | Where Java starts, and the Controller → Service → Repository layering |

**Say:**
> "This is the backend's entry point, the main method. SpringApplication.run starts an embedded web server, connects to the database and creates the objects of my classes.
> There are 231 Java files, organised by feature into packages: auth for login, user, practice for questions, mastery for progress tracking, planner, ai and so on. Shared code is in common.
> Each feature follows the same layers: a Controller receives the HTTP request, a Service holds the business logic, and a Repository runs SQL through JDBC. Data is carried in model classes and DTOs, mostly Java records."

---

## Section 4 — Four OOP concepts with live code (5 min)

### 4a. Encapsulation (1 min)

| | |
|---|---|
| **Do** | Open `common/exception/AppException.java`. Point at lines 14–15, then 29–35. Press Ctrl+Shift+O to show there are no setters. |
| **Faculty should understand** | Private final fields with getters only, which makes the object read-only from outside |

**Say:**
> "Encapsulation. In AppException, the fields status and code are private and final. Only this class can see them, and they can be set only once, in the constructor. Other classes read them through the public getters getStatus and getCode. There are deliberately no setters, so an error can never be changed after it is created. My model classes like User are Java records, which are also encapsulated: their fields are private and final automatically."

### 4b. Inheritance (1 min)

| | |
|---|---|
| **Do** | Open `common/exception/NotFoundException.java`. Point at `extends` on line 9, `super` on line 11 and `@Override` on line 14. Then open `user/repository/UserRepository.java` line 23. |
| **Faculty should understand** | A child reuses the parent's fields and methods and adds or overrides its own |

**Say:**
> "Inheritance. NotFoundException extends AppException. It reuses the parent's fields and getters, calls the parent constructor with super, giving status 404, and overrides getTitle. I have eleven exception classes with this same parent.
> Another example: UserRepository extends BaseJdbcRepository with the types User and UUID. It inherits helper methods like queryOne and count, so it doesn't repeat any JDBC code."

### 4c. Polymorphism (1.5 min)

| | |
|---|---|
| **Do** | Open `practice/eval/QuestionEvaluator.java` → `ChoiceEvaluators.java` (lines 39 and 89) → `EvaluatorFactory.java` (lines 11–17) → `practice/PracticeService.java` line 440. |
| **Faculty should understand** | One interface, many implementations; the same call behaves differently at runtime |

**Say:**
> "Polymorphism. QuestionEvaluator is an interface with an evaluate method. Each answer type has its own class: MCQ, true/false, multi-select, numerical and so on, nine in total. EvaluatorFactory keeps all of them in a List of the interface type and picks the right one with a stream.
> In PracticeService, one single line grades every question: evaluators.forType(type).evaluate(...). At runtime Java calls the evaluate method of the actual object. That is runtime polymorphism.
> I also use overloading, for example two sessions methods in AbstractPlanner with different parameters, and overriding, like getTitle in my exceptions."

### 4d. Abstraction (1.5 min)

| | |
|---|---|
| **Do** | Open `ai/AiProvider.java` → `ai/AiConfig.java` (lines 13–19) → `ai/AiGateway.java` (lines 37 and 74). Then, *(optional)*, `planner/AbstractPlanner.java` lines 19–27. |
| **Faculty should understand** | The interface exposes *what*, and the hidden classes decide *how* |

**Say:**
> "Abstraction. AiProvider is an interface. It says what an AI provider must do: complete a request, stream text, report its name. It hides how: the URL, the API key header and the JSON format.
> AiConfig creates one of three implementations depending on configuration: the disabled provider when there is no key, Anthropic, or an OpenAI-compatible server. AiGateway only knows the interface; it calls provider.complete.
> I also use abstract classes. AbstractPlanner has a final plan method that fixes the steps, and two abstract methods, days and compose, which ExamPlanner and SkillPlanner each implement differently. That is the Template Method pattern."

---

## Section 5 — Other Java concepts (1.5 min)

| | |
|---|---|
| **Do** | Open `mastery/MasteryEngine.java` lines 16–34 → line 46. Then `mastery/DependencyGraph.java` lines 21–22. Then `auth/service/AuthService.java` lines 89–94. |
| **Faculty should understand** | static/final, enum, collections, exception handling, generics, lambdas, annotations |

**Say:**
> "A few more Java concepts.
> MasteryEngine is a final class with static final constants. ALPHA is 0.3, the weight of the newest answer. Its static block fills an EnumMap that lists which mastery state may change to which, using the MasteryState enum. Line 46 is the score update: the old score plus 0.3 times the difference.
> DependencyGraph uses collections: a Map from each topic to a Set of its prerequisites, and a Deque for Kahn's topological sort, so prerequisites are always studied first.
> For exception handling, AuthService catches DuplicateKeyException when two people register the same email at once, and turns it into a friendly error. All errors are converted to one JSON format by GlobalExceptionHandler.
> I also use generics in BaseJdbcRepository, lambdas and streams in EvaluatorFactory, and many annotations like @RestController, @Transactional and @Valid."

---

## Section 6 — JDBC and database (1.5 min)

| | |
|---|---|
| **Do** | Open `user/repository/UserRepository.java` lines 73–88 and 33–48. Then `backend/src/main/resources/application.yml` lines 13–22. Then `backend/src/main/resources/db/migration/V1__baseline.sql` lines 7–26. |
| **Faculty should understand** | Where the connection is configured, how SQL runs, how rows become objects, where data lives |

**Say:**
> "We use JDBC through Spring's NamedParameterJdbcTemplate. We do not use JPA or Hibernate, so all SQL is written by us.
> Here is the INSERT for a new user. The values are bound to named parameters like :email. Spring turns this into a PreparedStatement, so SQL injection is impossible.
> The connection is configured in application.yml: the JDBC URL points to the smartstudy database on localhost port 5432. The username comes from configuration and the password from an environment file, never from the code. HikariCP keeps a pool of up to 10 connections.
> mapRow reads each column from the JDBC ResultSet and builds a User object.
> The tables are created by Flyway migrations like this one. The unique index on email guarantees one account per email. The data itself is stored by PostgreSQL on disk."

---

## Section 7 — Actual execution flow (1.5 min)

| | |
|---|---|
| **Do** | *(If running)* register a new test account in the browser. Then walk through: `frontend/src/lib/api/endpoints.ts` line 20 → `auth/controller/AuthController.java` lines 50–61 → `auth/service/AuthService.java` lines 79–99 → `UserRepository.insert`. |
| **Faculty should understand** | The full path of one real request |

**Say:**
> "Let me follow one real action. When I click Create account, the React code calls api.post on /api/auth/register.
> Spring Security checks the CSRF token. AuthController's register method receives the JSON as a RegisterRequest record, and @Valid checks rules like a valid email and a password of at least 8 characters.
> The controller calls AuthService.register. It normalises the email, checks the password policy and checks that the email is free. It hashes the password with BCrypt, so the plain password is never stored. Then it calls UserRepository.insert, and also creates default preferences, all in one transaction.
> Finally the controller starts a session, stored in PostgreSQL, and returns 201 Created with the user as JSON, without the password hash. The frontend then moves to the onboarding page."

---

## Section 8 — Conclusion (45 sec)

| | |
|---|---|
| **Do** | Return to the browser dashboard, or leave VS Code on the file tree. |
| **Faculty should understand** | What was achieved, what was tested, and what is honestly not done yet |

**Say:**
> "To conclude: the Smart Study Organizer is a working full-stack application. The Java backend uses all four OOP concepts in real code: encapsulation in AppException and records, inheritance in the exception and repository hierarchies, polymorphism in the question evaluators and AI providers, and abstraction through interfaces and abstract classes like AiProvider and AbstractPlanner. It uses JDBC with parameterised SQL on PostgreSQL.
> We ran 252 backend tests with 0 failures and one intentionally skipped, plus 56 frontend tests and 31 browser tests.
> Honestly, the live AI features and the code runner were not tested with real services, and we have not yet tested the app with real students. Those are our next steps. Thank you; I am happy to answer questions."

---

## Timing summary

| Section | Minutes |
|---|---|
| 1 Introduction | 1.5 |
| 2 Architecture | 1.5 |
| 3 Java backend | 1.5 |
| 4 Four OOP concepts | 5 |
| 5 Other concepts | 1.5 |
| 6 JDBC and database | 1.5 |
| 7 Execution flow | 1.5 |
| 8 Conclusion | 0.75 |
| **Total** | **≈ 14** |

To make it about 10 minutes, skip the optional items and shorten Section 5 to just MasteryEngine.

## If something goes wrong during the demo

- **App not running:** say "I'll show it in the code instead" and continue with VS Code. Every section works without the browser.
- **Cannot find a file:** press Ctrl + P and type the class name.
- **Asked about AI output:** "No AI key is configured in this demo, so the app shows 'AI not connected'. This is by design: the app never fakes AI output."
- **Asked to show the database password:** "It is kept in a .env file that is never committed or shared. The code only references the variable DB_PASSWORD." Do not open the file.
