package com.smartstudy.demo;

import com.smartstudy.academic.ExamDtos.ExamInput;
import com.smartstudy.academic.ExamService;
import com.smartstudy.auth.service.AuthService;
import com.smartstudy.auth.service.UserLoggedInEvent;
import com.smartstudy.common.config.AppProperties;
import com.smartstudy.common.exception.ValidationException;
import com.smartstudy.common.jdbc.JsonbSupport;
import com.smartstudy.common.security.PasswordPolicy;
import com.smartstudy.companion.repository.CompanionSettingsRepository;
import com.smartstudy.user.model.PrimaryIntent;
import com.smartstudy.user.model.Role;
import com.smartstudy.user.repository.PreferencesRepository;
import com.smartstudy.user.repository.UserRepository;
import com.smartstudy.user.service.UserCalendar;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.sql.Date;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/**
 * Demo profile only ({@code app.demo-data=true}): loads "Demo University — B.Com Semester 1", clearly labelled
 * "SAMPLE DATA — not a real curriculum", and a demo student whose password comes from APP_DEMO_PASSWORD
 * (there is no default password). The sample internal exam is dated 20 days after the demo student's first sign-in.
 * Idempotent: running it again finds the rows it created before.
 */
@Component
@Order(20)
@ConditionalOnProperty(name = "app.demo-data", havingValue = "true")
public class DemoDataLoader implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataLoader.class);
    public static final String DEMO_EMAIL = "demo@smartstudy.local";
    static final ZoneId DEMO_ZONE = ZoneId.of("Asia/Kolkata");

    public record DemoFile(String label, String university, String programme, String regulation, int semester,
                           List<Subject> subjects, List<Event> events, Exam exam, List<Question> questions) {}

    public record Subject(String key, String code, String name, String category, String mapMode, List<Unit> units, List<Marks> marks) {}

    public record Unit(int number, String title, List<Topic> topics) {}

    public record Topic(String key, String title, String kind, int minutes, List<String> prerequisites, String summary) {}

    public record Marks(String component, String label, int maxMarks, int weight) {}

    public record Event(String type, String title, int offsetDays, String subject) {}

    public record Exam(String name, String kind, String subject, int offsetDaysFromFirstLogin, int durationMinutes, int totalMarks,
                       List<Integer> unitNumbers) {}

    public record RubricPoint(String point, int marks) {}

    public record Question(String key, String subject, int unit, String topic, String type, int marks, String stem, String answer,
                           List<RubricPoint> rubric) {}

    private final NamedParameterJdbcTemplate jdbc;
    private final JsonMapper mapper;
    private final JsonbSupport json;
    private final AppProperties props;
    private final UserRepository users;
    private final PreferencesRepository preferences;
    private final CompanionSettingsRepository companion;
    private final PasswordEncoder encoder;
    private final PasswordPolicy policy;
    private final ExamService exams;
    private final UserCalendar calendar;
    private final Clock clock;

    public DemoDataLoader(NamedParameterJdbcTemplate jdbc, JsonMapper mapper, JsonbSupport json, AppProperties props, UserRepository users,
                          PreferencesRepository preferences, CompanionSettingsRepository companion, PasswordEncoder encoder,
                          PasswordPolicy policy, ExamService exams, UserCalendar calendar, Clock clock) {
        this.jdbc = jdbc;
        this.mapper = mapper;
        this.json = json;
        this.props = props;
        this.users = users;
        this.preferences = preferences;
        this.companion = companion;
        this.encoder = encoder;
        this.policy = policy;
        this.exams = exams;
        this.calendar = calendar;
        this.clock = clock;
    }

    DemoFile file() throws IOException {
        try (InputStream in = new ClassPathResource("seed/demo-academic.json").getInputStream()) {
            return mapper.readValue(in, DemoFile.class);
        }
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) throws IOException {
        DemoFile f = file();
        LocalDate today = LocalDate.now(clock.withZone(DEMO_ZONE));
        Sample s = loadCurriculum(f, today);
        Optional<UUID> student = demoStudent();
        student.ifPresent(id -> personalise(f, s, id, today));
        log.warn("DEMO DATA loaded: {} (SAMPLE DATA — not a real curriculum).{}", f.university(),
                student.isPresent() ? " Demo student: " + DEMO_EMAIL : " No demo student: set APP_DEMO_PASSWORD to create one.");
    }

    /** Ids of the shared sample rows. */
    record Sample(UUID university, UUID programme, UUID regulation, UUID curriculum, Map<String, UUID> subjects,
                  Map<String, Map<Integer, UUID>> units) {}

    private Sample loadCurriculum(DemoFile f, LocalDate today) {
        UUID uni = find("SELECT id FROM institutions WHERE is_sample AND name = :n", Map.of("n", f.university())).orElseGet(() ->
                insert("INSERT INTO institutions (name, type, is_sample) VALUES (:n, 'UNIVERSITY', true) RETURNING id",
                        Map.of("n", f.university())));
        UUID prog = find("SELECT id FROM programmes WHERE is_sample AND institution_id = :i AND name = :n",
                Map.of("i", uni, "n", f.programme())).orElseGet(() ->
                insert("""
                        INSERT INTO programmes (institution_id, name, level, duration_semesters, is_sample)
                        VALUES (:i, :n, 'UG', 6, true) RETURNING id""", Map.of("i", uni, "n", f.programme())));
        UUID reg = find("SELECT id FROM curriculum_regulations WHERE is_sample AND programme_id = :p AND code = :c",
                Map.of("p", prog, "c", f.regulation())).orElseGet(() ->
                insert("""
                        INSERT INTO curriculum_regulations (programme_id, code, description, is_sample)
                        VALUES (:p, :c, :d, true) RETURNING id""", Map.of("p", prog, "c", f.regulation(), "d", f.label())));
        UUID cur = find("SELECT id FROM curricula WHERE is_sample AND programme_id = :p AND semester_no = :s",
                Map.of("p", prog, "s", f.semester())).orElseGet(() ->
                insert("""
                        INSERT INTO curricula (university_id, programme_id, regulation_id, semester_no, academic_year, visibility, is_sample)
                        VALUES (:u, :p, :r, :s, :ay, 'SHARED', true) RETURNING id""",
                        Map.of("u", uni, "p", prog, "r", reg, "s", f.semester(), "ay", academicYear(today))));

        Map<String, UUID> subjects = new HashMap<>();
        Map<String, Map<Integer, UUID>> units = new HashMap<>();
        Map<String, UUID> topics = new HashMap<>();
        for (int si = 0; si < f.subjects().size(); si++) {
            Subject sub = f.subjects().get(si);
            UUID subjectId = find("SELECT id FROM subjects WHERE curriculum_id = :c AND code = :code", Map.of("c", cur, "code", sub.code()))
                    .orElseGet(() -> insert("""
                            INSERT INTO subjects (curriculum_id, code, name, subject_category, map_mode, order_index)
                            VALUES (:c, :code, :n, :cat, :mode, :o) RETURNING id""",
                            Map.of("c", cur, "code", sub.code(), "n", sub.name(), "cat", sub.category(), "mode", sub.mapMode(),
                                    "o", 0)));
            jdbc.update("UPDATE subjects SET order_index = :o WHERE id = :id", Map.of("o", si, "id", subjectId));
            subjects.put(sub.key(), subjectId);
            for (Unit u : sub.units()) {
                UUID unitId = find("SELECT id FROM units WHERE subject_id = :s AND number = :n", Map.of("s", subjectId, "n", u.number()))
                        .orElseGet(() -> insert("""
                                INSERT INTO units (subject_id, number, title, order_index) VALUES (:s, :n, :t, :n) RETURNING id""",
                                Map.of("s", subjectId, "n", u.number(), "t", u.title())));
                units.computeIfAbsent(sub.key(), k -> new HashMap<>()).put(u.number(), unitId);
                for (int ti = 0; ti < u.topics().size(); ti++) {
                    Topic t = u.topics().get(ti);
                    topics.put(t.key(), insert("""
                            INSERT INTO concepts (domain, unit_id, title, summary, kind, estimated_minutes, order_index, stable_key)
                            VALUES ('ACADEMIC', :u, :t, :s, :k, :m, :o, :key)
                            ON CONFLICT (stable_key) DO UPDATE SET title = EXCLUDED.title, summary = EXCLUDED.summary,
                                kind = EXCLUDED.kind, estimated_minutes = EXCLUDED.estimated_minutes, updated_at = now()
                            RETURNING id""",
                            Map.of("u", unitId, "t", t.title(), "s", t.summary(), "k", t.kind(), "m", t.minutes(), "o", ti, "key", t.key())));
                }
            }
            for (Unit u : sub.units()) {
                for (Topic t : u.topics()) {
                    for (String p : t.prerequisites()) {
                        jdbc.update("""
                                INSERT INTO concept_prerequisites (concept_id, prerequisite_concept_id, strength, source, confirmed)
                                VALUES (:c, :p, 'REQUIRED', 'CURATED', true) ON CONFLICT DO NOTHING""",
                                Map.of("c", topics.get(t.key()), "p", topics.get(p)));
                    }
                }
            }
        }
        for (Question q : f.questions()) {
            jdbc.update("""
                    INSERT INTO questions (origin, visibility, domain, subject_id, unit_id, primary_concept_id, question_type, marks,
                        stem_md, model_answer_md, rubric, verified, is_sample, stable_key)
                    VALUES ('CURATED', 'PUBLIC_CURATED', 'ACADEMIC', :s, :u, :c, :type, :marks, :stem, :answer, :rubric, true, true, :key)
                    ON CONFLICT (stable_key) DO UPDATE SET stem_md = EXCLUDED.stem_md, model_answer_md = EXCLUDED.model_answer_md,
                        rubric = EXCLUDED.rubric, marks = EXCLUDED.marks, updated_at = now()""",
                    new MapSqlParameterSource("s", subjects.get(q.subject())).addValue("u", units.get(q.subject()).get(q.unit()))
                            .addValue("c", topics.get(q.topic())).addValue("type", q.type()).addValue("marks", BigDecimal.valueOf(q.marks()))
                            .addValue("stem", q.stem()).addValue("answer", q.answer()).addValue("rubric", json.toJsonb(q.rubric()))
                            .addValue("key", q.key()));
        }
        return new Sample(uni, prog, reg, cur, subjects, units);
    }

    /** The demo student, created only when APP_DEMO_PASSWORD is set and meets the password rules. */
    private Optional<UUID> demoStudent() {
        var existing = users.findByEmail(DEMO_EMAIL);
        if (existing.isPresent()) {
            return Optional.of(existing.get().id());
        }
        String password = props.demoPassword();
        if (password == null || password.isBlank()) {
            log.warn("Demo student not created: APP_DEMO_PASSWORD is empty.");
            return Optional.empty();
        }
        try {
            policy.check(password, DEMO_EMAIL);
        } catch (ValidationException e) {
            log.warn("Demo student not created: APP_DEMO_PASSWORD does not meet the password rules ({}).", e.getMessage());
            return Optional.empty();
        }
        UUID id = users.insert(DEMO_EMAIL, encoder.encode(password), "Demo Student", Role.STUDENT, DEMO_ZONE.getId(),
                props.consentVersion(), clock.instant());
        preferences.insertDefaults(id);
        companion.insertDefaults(id);
        users.completeOnboarding(id, PrimaryIntent.BOTH);
        return Optional.of(id);
    }

    /** Profile, calendar and marks distribution for the demo student (only once). */
    private void personalise(DemoFile f, Sample s, UUID userId, LocalDate today) {
        UUID profile = find("SELECT id FROM academic_profiles WHERE user_id = :u AND active", Map.of("u", userId)).orElse(null);
        if (profile == null) {
            profile = insert("""
                    INSERT INTO academic_profiles (user_id, university_id, programme_id, regulation_id, regulation_confirmed,
                        current_year, current_semester, academic_year)
                    VALUES (:u, :uni, :p, :r, true, 1, :sem, :ay) RETURNING id""",
                    Map.of("u", userId, "uni", s.university(), "p", s.programme(), "r", s.regulation(), "sem", f.semester(),
                            "ay", academicYear(today)));
        }
        jdbc.update("""
                INSERT INTO academic_profile_curricula (academic_profile_id, curriculum_id) VALUES (:p, :c) ON CONFLICT DO NOTHING""",
                Map.of("p", profile, "c", s.curriculum()));
        boolean hasEvents = Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM academic_events WHERE user_id = :u AND is_sample)", Map.of("u", userId), Boolean.class));
        if (!hasEvents) {
            for (Event e : f.events()) {
                jdbc.update("""
                        INSERT INTO academic_events (user_id, academic_profile_id, event_type, title, start_date, subject_id, is_sample)
                        VALUES (:u, :p, :t, :title, :d, :s, true)""",
                        new MapSqlParameterSource("u", userId).addValue("p", profile).addValue("t", e.type()).addValue("title", e.title())
                                .addValue("d", Date.valueOf(today.plusDays(e.offsetDays())))
                                .addValue("s", e.subject() == null ? null : s.subjects().get(e.subject())));
            }
            for (Subject sub : f.subjects()) {
                for (Marks m : sub.marks()) {
                    jdbc.update("""
                            INSERT INTO marks_components (user_id, subject_id, component, label, max_marks, weight_percent, is_sample)
                            VALUES (:u, :s, :c, :l, :m, :w, true)""",
                            new MapSqlParameterSource("u", userId).addValue("s", s.subjects().get(sub.key())).addValue("c", m.component())
                                    .addValue("l", m.label()).addValue("m", m.maxMarks()).addValue("w", BigDecimal.valueOf(m.weight())));
                }
            }
        }
    }

    /** The sample internal exam is dated 20 days after the demo student's first sign-in. */
    @EventListener
    public void onLogin(UserLoggedInEvent e) {
        try {
            var user = users.findById(e.userId()).orElse(null);
            if (user == null || !DEMO_EMAIL.equals(AuthService.normalizeEmail(user.email()))) {
                return;
            }
            boolean hasExam = Boolean.TRUE.equals(jdbc.queryForObject(
                    "SELECT EXISTS (SELECT 1 FROM exams WHERE user_id = :u AND is_sample)", Map.of("u", e.userId()), Boolean.class));
            if (hasExam) {
                return;
            }
            DemoFile f = file();
            Exam x = f.exam();
            UUID subjectId = subjectId(x.subject());
            List<UUID> unitIds = jdbc.queryForList("SELECT id FROM units WHERE subject_id = :s AND number IN (:n) ORDER BY number",
                    Map.of("s", subjectId, "n", x.unitNumbers()), UUID.class);
            exams.create(e.userId(), new ExamInput(x.name(), x.kind(), subjectId, calendar.today(e.userId()).plusDays(x.offsetDaysFromFirstLogin()),
                    null, x.durationMinutes(), x.totalMarks(), null, unitIds, List.of(), null), "STUDENT_UPLOADED", true);
        } catch (Exception ex) {
            log.warn("Could not create the sample exam for the demo student: {}", ex.getMessage());
        }
    }

    private UUID subjectId(String key) throws IOException {
        Subject sub = file().subjects().stream().filter(x -> x.key().equals(key)).findFirst().orElseThrow();
        return jdbc.queryForObject("""
                SELECT s.id FROM subjects s JOIN curricula c ON c.id = s.curriculum_id WHERE c.is_sample AND s.code = :code LIMIT 1""",
                Map.of("code", sub.code()), UUID.class);
    }

    /** "2026-27" from June onwards, otherwise the year that started last June. */
    static String academicYear(LocalDate today) {
        int start = today.getMonthValue() >= 6 ? today.getYear() : today.getYear() - 1;
        return start + "-" + String.format("%02d", (start + 1) % 100);
    }

    private Optional<UUID> find(String sql, Map<String, ?> params) {
        return jdbc.queryForList(sql, params, UUID.class).stream().findFirst();
    }

    private UUID insert(String sql, Map<String, ?> params) {
        return jdbc.queryForObject(sql, params, UUID.class);
    }
}
