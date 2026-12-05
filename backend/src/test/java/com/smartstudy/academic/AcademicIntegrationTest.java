package com.smartstudy.academic;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import com.smartstudy.support.ApiClient;
import com.smartstudy.support.IntegrationTestBase;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** College setup through the real API and database: catalogue, profile, matching, syllabus, exams, calendar, marks. */
@RecordApplicationEvents
class AcademicIntegrationTest extends IntegrationTestBase {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    ApplicationEvents events;

    record Setup(ApiClient client, String email, String universityId, String programmeId, String regulationId) {}

    private static String body(MvcResult r) throws Exception {
        return r.getResponse().getContentAsString();
    }

    private static String read(MvcResult r, String path) throws Exception {
        Object v = JsonPath.read(body(r), path);
        return v == null ? null : v.toString();
    }

    private static MvcResult expect(MvcResult r, int status) throws Exception {
        assertThat(r.getResponse().getStatus()).as(body(r)).isEqualTo(status);
        return r;
    }

    /** A student who adds a (test-only) university, programme and regulation and saves a profile for semester 1. */
    private Setup studentWithProfile(boolean withRegulation) throws Exception {
        ApiClient c = new ApiClient(mvc);
        String email = c.registerNewStudent("Student");
        String uni = read(expect(c.postJson("/api/catalog/institutions", """
                {"name":"Test University %s","type":"UNIVERSITY","city":"Testville"}""".formatted(UUID.randomUUID())), 201), "$.id");
        String prog = read(expect(c.postJson("/api/catalog/programmes", """
                {"institutionId":"%s","name":"B.Com","level":"UG","durationSemesters":6}""".formatted(uni)), 201), "$.id");
        String reg = read(expect(c.postJson("/api/catalog/regulations", """
                {"programmeId":"%s","code":"R2023","effectiveFromAcademicYear":"2023-24"}""".formatted(prog)), 201), "$.id");
        expect(c.putJson("/api/academic/profile", """
                {"institutionId":"%s","programmeId":"%s","regulationId":%s,"currentYear":1,"currentSemester":1,"academicYear":"2026-27"}"""
                .formatted(uni, prog, withRegulation ? "\"" + reg + "\"" : "null")), 200);
        return new Setup(c, email, uni, prog, reg);
    }

    private String sharedCurriculum(Setup s, String regulationId, int semester, String year) {
        return jdbc.queryForObject("""
                INSERT INTO curricula (university_id, programme_id, regulation_id, semester_no, academic_year,
                    verification_status, visibility) VALUES (?::uuid, ?::uuid, ?::uuid, ?, ?, 'STUDENT_UPLOADED', 'SHARED') RETURNING id""",
                String.class, s.universityId(), s.programmeId(), regulationId, semester, year);
    }

    @Test
    void profileIsSavedAndSurvivesSigningInAgain() throws Exception {
        Setup s = studentWithProfile(true);
        s.client().forgetSession();
        expect(s.client().get("/api/academic/profile"), 401);
        s.client().login(s.email(), ApiClient.PASSWORD, false);
        MvcResult r = expect(s.client().get("/api/academic/profile"), 200);
        assertThat(read(r, "$.programmeName")).isEqualTo("B.Com");
        assertThat(read(r, "$.regulationCode")).isEqualTo("R2023");
        assertThat(read(r, "$.catalogueVerified")).isEqualTo("false");
    }

    @Test
    void newStudentHasNoProfileYet() throws Exception {
        ApiClient c = new ApiClient(mvc);
        c.registerNewStudent("New");
        expect(c.get("/api/academic/profile"), 204);
    }

    @Test
    void onlyAnExactMatchIsOfferedAndADifferentRegulationIsNot() throws Exception {
        Setup s = studentWithProfile(true);
        String otherReg = read(expect(s.client().postJson("/api/catalog/regulations", """
                {"programmeId":"%s","code":"R2019"}""".formatted(s.programmeId())), 201), "$.id");
        String exact = sharedCurriculum(s, s.regulationId(), 1, "2026-27");
        sharedCurriculum(s, otherReg, 1, "2026-27");
        sharedCurriculum(s, s.regulationId(), 2, "2026-27");
        sharedCurriculum(s, s.regulationId(), 1, "2025-26");

        MvcResult r = expect(s.client().get("/api/academic/curricula/matches"), 200);
        List<String> ids = JsonPath.read(body(r), "$[*].curriculum.id");
        assertThat(ids).containsExactly(exact);
        assertThat(read(r, "$[0].matchKind")).isEqualTo("EXACT");

        expect(s.client().postJson("/api/academic/curricula/" + exact + "/use", "{}"), 200);
        assertThat(jdbc.queryForObject("SELECT confirmations_count FROM curricula WHERE id = ?::uuid", Integer.class, exact))
                .isEqualTo(1);
    }

    @Test
    void unknownRegulationRequiresExplicitConfirmation() throws Exception {
        Setup s = studentWithProfile(false);
        String candidate = sharedCurriculum(s, s.regulationId(), 1, "2026-27");
        MvcResult r = expect(s.client().get("/api/academic/curricula/matches"), 200);
        assertThat(read(r, "$[0].matchKind")).isEqualTo("NEEDS_REGULATION_CONFIRMATION");

        MvcResult refused = expect(s.client().postJson("/api/academic/curricula/" + candidate + "/use", "{}"), 409);
        assertThat(read(refused, "$.code")).isEqualTo("REGULATION_CONFIRMATION_REQUIRED");
        assertThat(read(refused, "$.detail")).contains("R2023");

        expect(s.client().postJson("/api/academic/curricula/" + candidate + "/use", "{\"confirmRegulation\":true}"), 200);
        MvcResult profile = expect(s.client().get("/api/academic/profile"), 200);
        assertThat(read(profile, "$.regulationCode")).isEqualTo("R2023");
        assertThat(read(profile, "$.regulationConfirmed")).isEqualTo("true");
    }

    @Test
    void sharedSyllabusCannotBeEditedButOwnSyllabusCan() throws Exception {
        Setup s = studentWithProfile(true);
        String shared = sharedCurriculum(s, s.regulationId(), 1, "2026-27");
        expect(s.client().postJson("/api/academic/curricula/" + shared + "/use", "{}"), 200);
        expect(s.client().postJson("/api/academic/curricula/" + shared + "/subjects", "{\"name\":\"Hack\"}"), 403);

        String own = read(expect(s.client().postJson("/api/academic/curricula", ""), 201), "$.id");
        expect(s.client().postJson("/api/academic/curricula/" + own + "/subjects",
                "{\"name\":\"Financial Accounting\",\"category\":\"ACCOUNTING\"}"), 201);
        List<String> names = JsonPath.read(body(expect(s.client().get("/api/academic/subjects"), 200)), "$[*].name");
        assertThat(names).contains("Financial Accounting");
    }

    /** Creates an own syllabus with one subject, one unit and two topics. Returns [subjectId, unitId, topicA, topicB]. */
    private String[] ownSubject(ApiClient c) throws Exception {
        String own = read(expect(c.postJson("/api/academic/curricula", ""), 201), "$.id");
        String subject = read(expect(c.postJson("/api/academic/curricula/" + own + "/subjects",
                "{\"name\":\"Financial Accounting\",\"category\":\"ACCOUNTING\"}"), 201), "$.id");
        MvcResult u = expect(c.postJson("/api/academic/subjects/" + subject + "/units", "{\"title\":\"Basics\"}"), 201);
        String unit = read(u, "$.units[0].id");
        expect(c.postJson("/api/academic/units/" + unit + "/topics", "{\"title\":\"Journal entries\"}"), 201);
        MvcResult t = expect(c.postJson("/api/academic/units/" + unit + "/topics", "{\"title\":\"Ledger posting\"}"), 201);
        assertThat(read(t, "$.mapMode")).isEqualTo("PREREQUISITE_GRAPH");
        return new String[] {subject, unit, read(t, "$.units[0].topics[0].id"), read(t, "$.units[0].topics[1].id")};
    }

    @Test
    void prerequisiteCyclesAreRefused() throws Exception {
        Setup s = studentWithProfile(true);
        String[] ids = ownSubject(s.client());
        expect(s.client().postJson("/api/academic/topics/" + ids[3] + "/prerequisites", "{\"prerequisiteId\":\"%s\"}".formatted(ids[2])), 200);
        MvcResult cycle = expect(s.client().postJson("/api/academic/topics/" + ids[2] + "/prerequisites",
                "{\"prerequisiteId\":\"%s\"}".formatted(ids[3])), 400);
        assertThat(read(cycle, "$.code")).isEqualTo("VALIDATION_FAILED");
    }

    private String examJson(String subject, LocalDate date, String unitId, int totalMarks) {
        return """
                {"name":"Internal 1","examKind":"INTERNAL","subjectId":"%s","examDate":"%s","durationMinutes":90,"totalMarks":%d,
                 "pattern":[{"name":"Part A","questionCount":10,"marksEach":2},{"name":"Part B","questionCount":8,"marksEach":10,"attemptAny":3}],
                 "unitIds":["%s"]}""".formatted(subject, date, totalMarks, unitId);
    }

    @Test
    void examCrudWithDaysLeftVersionCheckAndChangeEvent() throws Exception {
        Setup s = studentWithProfile(true);
        String[] ids = ownSubject(s.client());
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Kolkata"));   // the test student's timezone

        // Pattern must add up: 10×2 + 3×10 = 50
        MvcResult bad = expect(s.client().postJson("/api/academic/exams", examJson(ids[0], today.plusDays(12), ids[1], 60)), 400);
        assertThat(read(bad, "$.errors[0].field")).isEqualTo("pattern");

        MvcResult created = expect(s.client().postJson("/api/academic/exams", examJson(ids[0], today.plusDays(12), ids[1], 50)), 201);
        String exam = read(created, "$.id");
        assertThat(read(created, "$.daysLeft")).isEqualTo("12");
        assertThat(read(created, "$.verificationStatus")).isEqualTo("STUDENT_UPLOADED");
        assertThat(read(created, "$.portions.labels[0]")).contains("Basics");

        int version = Integer.parseInt(read(created, "$.version"));
        expect(s.client().putJson("/api/academic/exams/" + exam, examJson(ids[0], today.plusDays(5), ids[1], 50), version + 7), 409);
        MvcResult moved = expect(s.client().putJson("/api/academic/exams/" + exam, examJson(ids[0], today.plusDays(5), ids[1], 50), version), 200);
        assertThat(read(moved, "$.daysLeft")).isEqualTo("5");
        assertThat(read(moved, "$.version")).isEqualTo(String.valueOf(version + 1));
        assertThat(events.stream(ExamChangedEvent.class).filter(e -> e.examId().toString().equals(exam)))
                .singleElement().matches(ExamChangedEvent::dateChanged);

        MvcResult cal = expect(s.client().get("/api/academic/calendar?from=" + today + "&to=" + today.plusDays(30)), 200);
        assertThat(read(cal, "$[0].kind")).isEqualTo("EXAM");
        assertThat(read(cal, "$[0].source")).isEqualTo("Added by you");

        expect(s.client().delete("/api/academic/exams/" + exam), 204);
        expect(s.client().get("/api/academic/exams/" + exam), 404);
    }

    @Test
    void calendarEventsAndMarksValidation() throws Exception {
        Setup s = studentWithProfile(true);
        String[] ids = ownSubject(s.client());
        LocalDate day = LocalDate.of(2027, 1, 10);
        expect(s.client().postJson("/api/academic/events", """
                {"eventType":"ASSIGNMENT_DUE","title":"Ledger assignment","startDate":"%s","subjectId":"%s"}""".formatted(day, ids[0])), 201);
        expect(s.client().postJson("/api/academic/events", """
                {"eventType":"HOLIDAY","title":"Backwards","startDate":"%s","endDate":"%s"}""".formatted(day, day.minusDays(1))), 400);
        MvcResult cal = expect(s.client().get("/api/academic/calendar?from=2027-01-01&to=2027-01-31"), 200);
        assertThat(read(cal, "$[0].title")).isEqualTo("Ledger assignment");
        assertThat(read(cal, "$[0].subjectName")).isEqualTo("Financial Accounting");

        expect(s.client().putJson("/api/academic/subjects/" + ids[0] + "/marks", """
                {"components":[{"component":"INTERNAL_1","maxMarks":25,"weightPercent":60},
                               {"component":"SEMESTER_END","maxMarks":75,"weightPercent":50}]}"""), 400);
        MvcResult marks = expect(s.client().putJson("/api/academic/subjects/" + ids[0] + "/marks", """
                {"components":[{"component":"SEMESTER_END","maxMarks":75,"weightPercent":75},
                               {"component":"INTERNAL_1","maxMarks":25,"weightPercent":25}]}"""), 200);
        assertThat(read(marks, "$[0].component")).isEqualTo("INTERNAL_1");
        assertThat(read(marks, "$.length()")).isEqualTo("2");
    }

    @Test
    void anotherStudentCannotSeeOrChangeMyData() throws Exception {
        Setup a = studentWithProfile(true);
        String[] ids = ownSubject(a.client());
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Kolkata"));
        String exam = read(expect(a.client().postJson("/api/academic/exams", examJson(ids[0], today.plusDays(9), ids[1], 50)), 201), "$.id");
        String event = read(expect(a.client().postJson("/api/academic/events", """
                {"eventType":"OTHER","title":"Private","startDate":"%s"}""".formatted(today)), 201), "$.id");

        Setup b = studentWithProfile(true);
        ApiClient other = b.client();
        expect(other.get("/api/academic/subjects/" + ids[0]), 404);
        expect(other.postJson("/api/academic/subjects/" + ids[0] + "/units", "{\"title\":\"x\"}"), 404);
        expect(other.delete("/api/academic/topics/" + ids[2]), 404);
        expect(other.get("/api/academic/exams/" + exam), 404);
        expect(other.putJson("/api/academic/exams/" + exam, examJson(ids[0], today, ids[1], 50), 0), 404);
        expect(other.delete("/api/academic/exams/" + exam), 404);
        expect(other.delete("/api/academic/events/" + event), 404);
        expect(other.get("/api/academic/subjects/" + ids[0] + "/marks"), 404);
        // B's own exam cannot point at A's subject
        expect(other.postJson("/api/academic/exams", examJson(ids[0], today, ids[1], 50)), 404);
        assertThat(body(expect(other.get("/api/academic/exams?includePast=true"), 200))).isEqualTo("[]");
        assertThat(body(expect(other.get("/api/academic/subjects"), 200))).isEqualTo("[]");
        // A's private syllabus is never offered to B, even with the same profile key
        assertThat(body(expect(other.get("/api/academic/curricula/matches"), 200))).doesNotContain(ids[0]);
    }
}
