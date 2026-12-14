# 05 — How Java Works in My Project: Backend, JDBC and Database Flow

## 1. The parts and what each one is (in my project)

| Part | What it is | Where it is in my project | Runs where / on which port |
|---|---|---|---|
| **Frontend** | The screens the student sees, written in React + TypeScript. It runs in the browser. | `frontend/src/` (for example `features/auth/RegisterPage.tsx`) | Browser. During development, served by Vite at `http://localhost:5173` |
| **Backend** | The program that holds all the rules and talks to the database | `backend/` | Java process at `http://localhost:8080` |
| **Java** | The programming language and the JVM (runtime) that executes the backend | All `.java` files under `backend/src/main/java/com/smartstudy/` | Java 21 (also ran with Java 26 on your laptop) |
| **Spring Boot** | The framework on top of Java. It gives the web server, dependency injection, security, transactions and JDBC helpers. | `backend/pom.xml`, annotations such as `@RestController` | Inside the Java process |
| **JDBC** | Java's standard API for talking to relational databases: connections, SQL statements and `ResultSet`. I use it through Spring's `NamedParameterJdbcTemplate`. | Repositories, for example `user/repository/UserRepository.java` | Inside the Java process, using the PostgreSQL JDBC driver |
| **PostgreSQL** | The database server that actually stores the data in tables | Tables defined in `backend/src/main/resources/db/migration/V1…V11__*.sql` | Separate server process on port 5432 |
| **Docker** | Optional tool that runs PostgreSQL inside a container | `docker-compose.yml` (the `postgres` service, image `postgres:16-alpine`) | On your Windows laptop you did **not** use Docker; you installed PostgreSQL 16 directly. Both work the same for Java. |
| **Flyway** | Creates and updates the tables automatically when the backend starts | `db/migration/V1__baseline.sql` … `V11__motivation_resources.sql` | Inside the Java process at startup |

Key sentence:

> "The browser never talks to the database. The browser talks to Java over HTTP using JSON. Only Java talks to PostgreSQL, using JDBC and SQL."

```
Browser (React)  --HTTP + JSON-->  Java / Spring Boot (port 8080)  --JDBC + SQL-->  PostgreSQL (port 5432)
                 <---JSON---------                                  <---rows--------
```

## 2. Step-by-step: what happens when a student registers

### Step 1. The user acts in the frontend

File: `frontend/src/features/auth/RegisterPage.tsx`, line 28

```ts
28      await register.mutateAsync({ ...form, email: form.email.trim(), displayName: form.displayName.trim(), timezone });
29      navigate('/app/onboarding', { replace: true });
```

The student fills in the form and clicks **Create account**. Line 28 sends the data; line 29 moves to onboarding if the request succeeded.

### Step 2. The request travels to the Java backend

File: `frontend/src/lib/api/endpoints.ts`, line 20

```ts
20      register: (body: RegisterRequest) => api.post<User>('/api/auth/register', body),
```

File: `frontend/src/lib/api/client.ts`, lines 15–23: the axios HTTP client

```ts
15  export const http = axios.create({
16    baseURL: import.meta.env.VITE_API_BASE_URL || '',
17    withCredentials: true,
```

- `withCredentials: true` sends the session cookie.
- For every POST, the client also adds the `X-XSRF-TOKEN` header. It first gets the token from `GET /api/auth/csrf` (lines 33–40).
- In development, `frontend/vite.config.ts` lines 16–17 forward every `/api` request to `http://localhost:8080`, which is the Java backend.

### Step 3. Security checks, then the controller receives the request

File: `common/security/SecurityConfig.java`, lines 57 and 61–64

```java
57                  .csrf(csrf -> csrf.spa())
 ...
61                  .authorizeHttpRequests(auth -> auth
62                          .requestMatchers("/api/auth/csrf", "/api/auth/register", "/api/auth/login").permitAll()
63                          .requestMatchers("/api/admin/**").hasRole("ADMIN")
64                          .requestMatchers("/api/**").authenticated()
```

- Spring Security checks the CSRF token.
- `/api/auth/register` is allowed without logging in (line 62). Most other `/api` URLs need a logged-in session (line 64).

File: `auth/controller/AuthController.java`, lines 29–30 and 50–54

```java
29  @RestController
30  @RequestMapping("/api/auth")
 ...
50      @PostMapping("/register")
52      public ResponseEntity<UserResponse> register(@Valid @RequestBody RegisterRequest body,
53                                                   HttpServletRequest request, HttpServletResponse response) {
54          User user = authService.register(body);
```

- `@RequestBody` makes Spring (with Jackson) convert the JSON into a `RegisterRequest` Java record.
- `@Valid` runs the validation annotations in `auth/dto/RegisterRequest.java`: `@NotBlank`, `@Email`, `@Size(min = 8)` and `@AssertTrue` (18+ and privacy accepted).
- If any rule fails, the controller method never runs. `GlobalExceptionHandler.handleInvalidBody` (line 48) returns 400 with the list of field errors.

### Step 4. The service runs the business logic

File: `auth/service/AuthService.java`, lines 79–99

```java
79      @Transactional
80      public User register(RegisterRequest request) {
81          String email = normalizeEmail(request.email());
82          passwordPolicy.check(request.password(), email);
83          if (users.existsByEmail(email)) {
84              throw emailTaken();
85          }
86          String timezone = request.timezone() != null && UserTimeService.isValidZone(request.timezone())
87                  ? request.timezone() : UserTimeService.DEFAULT_ZONE.getId();
88          UUID id;
89          try {
90              id = users.insert(email, encoder.encode(request.password()), request.displayName().trim(), Role.STUDENT,
91                      timezone, props.consentVersion(), clock.instant());
92          } catch (DuplicateKeyException e) {
93              throw emailTaken();      // two registrations raced; the unique index caught it
94          }
95          preferences.insertDefaults(id);
96          companionSettings.insertDefaults(id);
97          log.info("New student account created");
98          return users.findById(id).orElseThrow();
99      }
```

The rules, line by line:
- Line 81: trim and lower-case the email.
- Line 82: check the password rules.
- Line 83: refuse a duplicate email.
- Line 86: use a valid time zone, or the default.
- Line 90: `encoder.encode(...)` hashes the password with **BCrypt, strength 12**, which is configured in `SecurityConfig.java` lines 91–95. The plain password is never stored.
- Lines 95–96: create default preferences and companion settings.
- Line 79: `@Transactional` makes the inserts **one transaction**. If any step fails, all of them are rolled back.

### Step 5. How JDBC connects to the database

The connection is **configured**, not hand-coded. File: `backend/src/main/resources/application.yml`, lines 13–22

```yaml
13    datasource:
14      url: ${DB_URL:jdbc:postgresql://localhost:5432/smartstudy}
15      username: ${DB_USERNAME:smartstudy}
16      password: ${DB_PASSWORD:}
17      hikari:
18        pool-name: SmartStudyPool
19        maximum-pool-size: 10
20        minimum-idle: 2
21        connection-timeout: 10000
22        max-lifetime: 1800000
```

What these settings mean:
- The JDBC URL `jdbc:postgresql://localhost:5432/smartstudy` means: driver = PostgreSQL, host = this computer, port = 5432, database = `smartstudy`.
- `${DB_PASSWORD:}` reads the value from the `.env` file. The real password is never written in the code.
- **HikariCP** is a connection pool:
  - At startup it opens a few JDBC connections (`minimum-idle: 2`) and keeps up to 10.
  - Each query borrows a connection and returns it afterwards. This is much faster than opening a new connection every time.
- You saw this in your own startup log:

  ```
  SmartStudyPool - Added connection org.postgresql.jdbc.PgConnection
  ```

  `PgConnection` is the PostgreSQL driver's JDBC `Connection` object.

Spring Boot creates a `DataSource` (the pool) from these settings, then a `NamedParameterJdbcTemplate` that uses it. That template is injected into every repository's constructor, for example `UserRepository.java` line 29.

**Honest note:** there is no `DriverManager.getConnection(...)` line in my code. Spring and HikariCP do that inside the framework, which is the standard professional approach.

### Step 6. How the SQL query is executed

File: `user/repository/UserRepository.java`, lines 73–88

```java
75          MapSqlParameterSource p = new MapSqlParameterSource()
76                  .addValue("email", email)
77                  .addValue("hash", passwordHash)
 ...
83          return jdbc.queryForObject("""
84                  INSERT INTO users (email, password_hash, display_name, role, timezone, age_confirmed_18_plus,
85                                     consent_version, consent_at)
86                  VALUES (:email, :hash, :name, :role, :tz, true, :consentVersion, :consentAt)
87                  RETURNING id""", p, UUID.class);
```

Inside `NamedParameterJdbcTemplate`, the following happens:
1. The named parameters (`:email`) are converted to `?` placeholders, which creates a JDBC **`PreparedStatement`**.
2. A connection is borrowed from the pool. Because of `@Transactional`, it is the same connection for the whole `register` method.
3. The values are **bound** to the placeholders. They are never pasted into the SQL text, so **SQL injection is not possible**.
4. The statement is executed. PostgreSQL's `RETURNING id` sends back the generated UUID.

### Step 7. How data is stored and read back

**Stored:** PostgreSQL writes the row into the `users` table. The table was created by `V1__baseline.sql`, lines 7–26:

```sql
 7  CREATE TABLE users (
 8      id                    uuid PRIMARY KEY DEFAULT gen_random_uuid(),
 9      email                 text NOT NULL,
10      password_hash         text NOT NULL,
 ...
26  CREATE UNIQUE INDEX users_email_uq ON users (email);
```

- The unique index guarantees one account per email, even if two requests arrive at the same instant.
- Physically, the data lives in PostgreSQL's data folder on disk. With Docker, that is the volume `smartstudy-pgdata` in `docker-compose.yml`. On your Windows install, it is the PostgreSQL data directory chosen during installation.

**Read back:** `users.findById(id)` on line 98. This calls the inherited `queryOne` in `BaseJdbcRepository` (lines 44–47), which runs the SELECT. The `mapRow` method (`UserRepository.java` lines 33–48) converts the JDBC **`ResultSet`** row into a `User` record:

```java
37                  rs.getString("email"),
38                  rs.getString("password_hash"),
```

When the method ends without an exception, Spring **commits** the transaction.

### Step 8. How the backend sends the response

File: `auth/controller/AuthController.java`, lines 55–61

```java
55          AppUserPrincipal principal = AppUserPrincipal.from(user);
56          principal.eraseCredentials();
 ...
59          sessions.startSession(auth, false, request, response);
60          authService.recordLogin(user.id());
61          return ResponseEntity.status(HttpStatus.CREATED).body(UserResponse.from(user));
```

- `startSession` (`auth/service/SessionLoginHelper.java` line 35) logs the new student in.
  - The session is stored **in PostgreSQL** by Spring Session JDBC, in the `spring_session` tables.
  - The browser gets a cookie with the session id.
- `UserResponse.from(user)` copies only safe fields: id, email, name, role and so on. **The password hash is not included.**
- Spring/Jackson converts the record to JSON, and the status is **201 Created**.
- If anything failed earlier, `GlobalExceptionHandler` would instead return a JSON error, for example 409 `EMAIL_TAKEN`.

## 3. A second flow: answering a practice question (shows events)

| Step | File and line | What happens |
|---|---|---|
| 1 | `practice/PracticeController.java:56–59` | `POST /api/practice/sessions/{id}/answers` calls `practice.answer(currentUser.id(), id, body)`. The user id comes from the session (`common/security/CurrentUser.java:16`), never from the request body. |
| 2 | `practice/PracticeService.java:373` | Loads the session with the user id in the SQL. If it belongs to someone else, a 404 `NotFoundException` is thrown. |
| 3 | `practice/PracticeService.java:440` | `evaluators.forType(q.type()).evaluate(...)` grades the answer (polymorphism). |
| 4 | `practice/PracticeService.java:446` | `repo.saveResult(...)` stores the attempt (JDBC). |
| 5 | `practice/PracticeService.java:450` | Publishes an `AttemptGradedEvent` (a record, `practice/AttemptGradedEvent.java`). |
| 6 | `mastery/MasteryService.java:32–34` | `@EventListener onAttemptGraded` runs in the **same transaction** and updates `concept_mastery` using `MasteryEngine.apply` (line 46 formula). |
| 7 | `motivation/MotivationListener.java:46–48` | `@TransactionalEventListener onAttempt` runs **after commit** and awards XP and the streak. If it fails, the learning record is still saved. |
| 8 | `practice/PracticeService.java:456–459` | Returns a `Map` that Spring turns into JSON (`"status": "GRADED"` + the result). |

## 4. Summary to say

> "The React frontend sends JSON over HTTP to my Spring Boot backend on port 8080. Spring Security checks the session and CSRF token, then a controller method receives the request, validates it and calls a service. The service contains the business rules and runs inside a transaction. The service calls a repository, which uses Spring JDBC: it borrows a connection from the HikariCP pool configured in application.yml, sends SQL as a PreparedStatement with bound parameters, and maps the ResultSet back into Java objects. PostgreSQL stores the data on disk. Finally the controller returns a Java object, which Spring converts to JSON for the frontend. Docker is optional; it is just one way of running PostgreSQL."
