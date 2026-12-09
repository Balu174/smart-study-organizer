package com.smartstudy.planner;

import static com.smartstudy.support.TestData.body;
import static com.smartstudy.support.TestData.expect;
import static com.smartstudy.support.TestData.read;
import static com.smartstudy.support.TestData.studentWithProfile;
import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import com.smartstudy.support.ApiClient;
import com.smartstudy.support.IntegrationTestBase;
import com.smartstudy.support.TestData.Student;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** Exam plan through the real API: generate, progress, replan triggers, accept/keep, mode switch, readiness, isolation. */
class PlanIntegrationTest extends IntegrationTestBase {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    MissedSessionSweeper sweeper;

    static final LocalDate TODAY = LocalDate.now(ZoneId.of("Asia/Kolkata"));

    record Setup(Student student, String subjectId, String examId, String unit1, String unit2) {}

    /** Own syllabus: Unit 1 (Journal entries → Ledger posting), Unit 2 (Trial balance needs Ledger posting); exam in 15 days. */
    Setup setup() throws Exception {
        Student s = studentWithProfile(mvc, true);
        ApiClient c = s.client();
        // 90 minutes a day (the default is 30)
        String prefs = body(expect(c.get("/api/me/preferences"), 200));
        expect(c.putJson("/api/me/preferences", prefs.replace("\"dailyStudyMinutes\":30", "\"dailyStudyMinutes\":90")), 200);
        String cur = read(expect(c.postJson("/api/academic/curricula", ""), 201), "$.id");
        String subject = read(expect(c.postJson("/api/academic/curricula/" + cur + "/subjects",
                "{\"name\":\"Financial Accounting\",\"category\":\"ACCOUNTING\"}"), 201), "$.id");
        String u1 = read(expect(c.postJson("/api/academic/subjects/" + subject + "/units", "{\"title\":\"Basics\"}"), 201), "$.units[0].id");
        String u2 = read(expect(c.postJson("/api/academic/subjects/" + subject + "/units", "{\"title\":\"Final accounts\"}"), 201), "$.units[1].id");
        expect(c.postJson("/api/academic/units/" + u1 + "/topics", "{\"title\":\"Journal entries\",\"estimatedMinutes\":60}"), 201);
        MvcResult t = expect(c.postJson("/api/academic/units/" + u1 + "/topics", "{\"title\":\"Ledger posting\",\"estimatedMinutes\":60}"), 201);
        MvcResult t3 = expect(c.postJson("/api/academic/units/" + u2 + "/topics", "{\"title\":\"Trial balance\",\"estimatedMinutes\":60}"), 201);
        String journal = read(t, "$.units[0].topics[0].id");
        String ledger = read(t, "$.units[0].topics[1].id");
        String trial = read(t3, "$.units[1].topics[0].id");
        expect(c.postJson("/api/academic/topics/" + ledger + "/prerequisites", "{\"prerequisiteId\":\"" + journal + "\"}"), 200);
        expect(c.postJson("/api/academic/topics/" + trial + "/prerequisites", "{\"prerequisiteId\":\"" + ledger + "\"}"), 200);
        String exam = read(expect(c.postJson("/api/academic/exams", examJson(subject, TODAY.plusDays(15), u1, u2)), 201), "$.id");
        return new Setup(s, subject, exam, u1, u2);
    }

    static String examJson(String subject, LocalDate date, String... units) {
        return """
                {"name":"Internal 1","examKind":"INTERNAL","subjectId":"%s","examDate":"%s","durationMinutes":60,"unitIds":[%s]}"""
                .formatted(subject, date, String.join(",", java.util.Arrays.stream(units).map(u -> "\"" + u + "\"").toList()));
    }

    static List<Map<String, Object>> items(MvcResult plan) throws Exception {
        return JsonPath.read(body(plan), "$.days[*].items[*]");
    }

    @Test
    void generateShowsDaysReasonsNotesAndReadinessSeparately() throws Exception {
        Setup x = setup();
        ApiClient c = x.student().client();
        // Before a plan exists, the dashboard suggests making one (exam in 15 days → "Should do").
        List<String> should = JsonPath.read(body(expect(c.get("/api/dashboard"), 200)), "$.lanes.SHOULD[*].ref");
        assertThat(should).contains("examplan:" + x.examId());
        assertThat(JsonPath.<List<String>>read(body(expect(c.get("/api/dashboard"), 200)), "$.lanes.SHOULD[*].title"))
                .contains("Make a study plan for Internal 1");
        MvcResult plan = expect(c.postJson("/api/academic/exams/" + x.examId() + "/plan", "{}"), 200);
        assertThat(body(expect(c.get("/api/dashboard"), 200))).doesNotContain("examplan:");
        assertThat(read(plan, "$.mode")).isEqualTo("EXAM_PREPARATION");
        assertThat(read(plan, "$.daysLeft")).isEqualTo("15");
        assertThat(read(plan, "$.summary.notes")).contains("Assumed equal weighting");
        List<Map<String, Object>> items = items(plan);
        assertThat(items).isNotEmpty().allMatch(i -> i.get("reason") != null);
        List<String> titles = items.stream().map(i -> (String) i.get("title")).toList();
        assertThat(titles.indexOf("Journal entries — learn")).isLessThan(titles.indexOf("Ledger posting — learn"));
        assertThat(titles.indexOf("Ledger posting — learn")).isLessThan(titles.indexOf("Trial balance — learn"));
        assertThat(titles).anyMatch(t -> t.startsWith("Revise Unit")).contains("Mock exam in the exam pattern");

        MvcResult readiness = expect(c.get("/api/academic/exams/" + x.examId() + "/readiness"), 200);
        assertThat(read(readiness, "$.readinessPercent")).isEqualTo("0");
        assertThat(read(readiness, "$.masteryPercent")).isEqualTo("0");
        assertThat(read(readiness, "$.note")).isEqualTo("This is a guide based on your practice, not a prediction of your marks.");
        assertThat(read(readiness, "$.topics.length()")).isEqualTo("3");
    }

    @Test
    void replansNeverChangeFinishedSessionsAndRecordReasons() throws Exception {
        Setup x = setup();
        ApiClient c = x.student().client();
        MvcResult plan = expect(c.postJson("/api/academic/exams/" + x.examId() + "/plan", "{}"), 200);
        Map<String, Object> first = items(plan).get(0);
        String firstId = (String) first.get("id");
        int minutes = (Integer) first.get("minutes");

        // Took much longer than planned → TOOK_LONGER replan with an explanation
        MvcResult done = expect(c.patchJson("/api/roadmaps/items/" + firstId,
                "{\"status\":\"DONE\",\"actualMinutes\":" + (minutes * 2) + "}"), 200);
        assertThat(read(done, "$.item.status")).isEqualTo("DONE");
        assertThat(read(done, "$.change.trigger")).isEqualTo("TOOK_LONGER");
        assertThat(read(done, "$.change.summary")).contains("took longer than planned");

        // Exam moves earlier → EXAM_DATE_CHANGED (applied, or offered for acceptance when it moves many sessions)
        MvcResult exam = expect(c.get("/api/academic/exams/" + x.examId()), 200);
        expect(c.putJson("/api/academic/exams/" + x.examId(), examJson(x.subjectId(), TODAY.plusDays(9), x.unit1(), x.unit2()),
                Integer.parseInt(read(exam, "$.version"))), 200);
        MvcResult changes = expect(c.get("/api/academic/exams/" + x.examId() + "/plan/changes"), 200);
        assertThat(read(changes, "$[0].trigger")).isEqualTo("EXAM_DATE_CHANGED");
        assertThat(read(changes, "$[0].summary")).startsWith("The exam date changed to");
        if ("true".equals(read(changes, "$[0].requiresAcceptance"))) {
            expect(c.postJson("/api/academic/exams/" + x.examId() + "/plan/changes/" + read(changes, "$[0].id") + "/accept", ""), 200);
            expect(c.postJson("/api/academic/exams/" + x.examId() + "/plan/changes/" + read(changes, "$[0].id") + "/accept", ""), 409);
        }
        MvcResult after = expect(c.get("/api/academic/exams/" + x.examId() + "/plan"), 200);
        assertThat(items(after)).filteredOn(i -> !"DONE".equals(i.get("status")))
                .allMatch(i -> LocalDate.parse((String) i.get("date")).isBefore(TODAY.plusDays(9)));
        Map<String, Object> stillDone = items(after).stream().filter(i -> firstId.equals(i.get("id"))).findFirst().orElseThrow();
        assertThat(stillDone).containsEntry("status", "DONE").containsEntry("date", first.get("date"));

        // Switching mode regenerates; finished work stays in the history
        MvcResult sprint = expect(c.postJson("/api/academic/exams/" + x.examId() + "/plan", "{\"mode\":\"EXAM_SPRINT\"}"), 200);
        assertThat(read(sprint, "$.mode")).isEqualTo("EXAM_SPRINT");
        assertThat(read(sprint, "$.doneSessions")).isEqualTo("1");
        assertThat(Integer.parseInt(read(sprint, "$.planVersion"))).isGreaterThan(1);
        assertThat(items(sprint)).anyMatch(i -> firstId.equals(i.get("id")) && "DONE".equals(i.get("status")));
    }

    @Test
    void missedSessionsAreMarkedAndReplannedOncePerDay() throws Exception {
        Setup x = setup();
        ApiClient c = x.student().client();
        MvcResult plan = expect(c.postJson("/api/academic/exams/" + x.examId() + "/plan", "{}"), 200);
        String id = (String) items(plan).get(0).get("id");
        jdbc.update("UPDATE roadmap_items SET scheduled_date = ? WHERE id = ?::uuid", java.sql.Date.valueOf(TODAY.minusDays(2)), id);

        assertThat(sweeper.sweep()).isGreaterThanOrEqualTo(1);
        MvcResult after = expect(c.get("/api/academic/exams/" + x.examId() + "/plan"), 200);
        assertThat(items(after)).filteredOn(i -> id.equals(i.get("id"))).singleElement()
                .matches(i -> "MISSED".equals(i.get("status")));
        MvcResult changes = expect(c.get("/api/academic/exams/" + x.examId() + "/plan/changes"), 200);
        assertThat(read(changes, "$[0].trigger")).isEqualTo("MISSED_SESSIONS");
        assertThat(read(changes, "$[0].summary")).startsWith("You missed 1 session (Journal entries — learn)");

        // Another missed session the same day: marked, but no second automatic replan today
        String id2 = items(after).stream().filter(i -> "PENDING".equals(i.get("status"))).map(i -> (String) i.get("id"))
                .findFirst().orElseThrow();
        jdbc.update("UPDATE roadmap_items SET scheduled_date = ? WHERE id = ?::uuid", java.sql.Date.valueOf(TODAY.minusDays(1)), id2);
        expect(c.get("/api/academic/exams/" + x.examId() + "/plan"), 200);
        assertThat(read(expect(c.get("/api/academic/exams/" + x.examId() + "/plan/changes"), 200), "$.length()")).isEqualTo("1");
    }

    @Test
    void changingStudyTimeRefitsThePlan() throws Exception {
        Setup x = setup();
        ApiClient c = x.student().client();
        expect(c.postJson("/api/academic/exams/" + x.examId() + "/plan", "{}"), 200);
        String prefs = body(expect(c.get("/api/me/preferences"), 200));
        int minutes = JsonPath.read(prefs, "$.dailyStudyMinutes");
        expect(c.putJson("/api/me/preferences", prefs.replace("\"dailyStudyMinutes\":" + minutes, "\"dailyStudyMinutes\":45")), 200);
        MvcResult changes = expect(c.get("/api/academic/exams/" + x.examId() + "/plan/changes"), 200);
        assertThat(read(changes, "$[0].trigger")).isEqualTo("AVAILABILITY_CHANGED");
    }

    @Test
    void anotherStudentCannotSeeOrChangeMyPlan() throws Exception {
        Setup x = setup();
        ApiClient c = x.student().client();
        MvcResult plan = expect(c.postJson("/api/academic/exams/" + x.examId() + "/plan", "{}"), 200);
        String item = (String) items(plan).get(0).get("id");

        ApiClient other = studentWithProfile(mvc, true).client();
        expect(other.get("/api/academic/exams/" + x.examId() + "/plan"), 404);
        expect(other.postJson("/api/academic/exams/" + x.examId() + "/plan", "{}"), 404);
        expect(other.postJson("/api/academic/exams/" + x.examId() + "/plan/replan", ""), 404);
        expect(other.get("/api/academic/exams/" + x.examId() + "/plan/changes"), 404);
        expect(other.get("/api/academic/exams/" + x.examId() + "/readiness"), 404);
        expect(other.patchJson("/api/roadmaps/items/" + item, "{\"status\":\"DONE\"}"), 404);
        assertThat(read(expect(c.get("/api/academic/exams/" + x.examId() + "/plan"), 200), "$.doneSessions")).isEqualTo("0");
    }

    @Test
    void examTodayOrPastCannotBePlanned() throws Exception {
        Setup x = setup();
        ApiClient c = x.student().client();
        MvcResult exam = expect(c.get("/api/academic/exams/" + x.examId()), 200);
        expect(c.putJson("/api/academic/exams/" + x.examId(), examJson(x.subjectId(), TODAY, x.unit1()),
                Integer.parseInt(read(exam, "$.version"))), 200);
        assertThat(read(expect(c.postJson("/api/academic/exams/" + x.examId() + "/plan", "{}"), 409), "$.code"))
                .isEqualTo("EXAM_NOT_UPCOMING");
    }
}
