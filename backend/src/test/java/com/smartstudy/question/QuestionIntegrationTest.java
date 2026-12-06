package com.smartstudy.question;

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
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** Question bank through the real API: manual entry, filters, origin labels, patterns, own-only edits, isolation. */
class QuestionIntegrationTest extends IntegrationTestBase {

    @Autowired
    MockMvc mvc;

    record Setup(Student student, String subject, String unit1, String unit2, String topic1, String topic2) {}

    Setup setup() throws Exception {
        Student s = studentWithProfile(mvc, true);
        ApiClient c = s.client();
        String cur = read(expect(c.postJson("/api/academic/curricula", ""), 201), "$.id");
        String subject = read(expect(c.postJson("/api/academic/curricula/" + cur + "/subjects",
                "{\"name\":\"Financial Accounting\",\"category\":\"ACCOUNTING\"}"), 201), "$.id");
        String u1 = read(expect(c.postJson("/api/academic/subjects/" + subject + "/units", "{\"title\":\"Basics\"}"), 201), "$.units[0].id");
        String u2 = read(expect(c.postJson("/api/academic/subjects/" + subject + "/units", "{\"title\":\"Final accounts\"}"), 201), "$.units[1].id");
        String t1 = read(expect(c.postJson("/api/academic/units/" + u1 + "/topics", "{\"title\":\"Journal entries\"}"), 201), "$.units[0].topics[0].id");
        String t2 = read(expect(c.postJson("/api/academic/units/" + u2 + "/topics", "{\"title\":\"Trial balance\"}"), 201), "$.units[1].topics[0].id");
        return new Setup(s, subject, u1, u2, t1, t2);
    }

    static String pyq(String subject, String unit, String topic, int year, String session, int marks, String type) {
        return """
                {"origin":"PREVIOUS_YEAR","subjectId":"%s","unitId":%s,"conceptIds":[%s],"questionType":"%s","marks":%d,
                 "examYear":%d,"examSession":"%s","stem":"Question from %d %s"}"""
                .formatted(subject, unit == null ? "null" : "\"" + unit + "\"", topic == null ? "" : "\"" + topic + "\"", type, marks,
                        year, session, year, session);
    }

    @Test
    void manualEntryLabelsFiltersAndCountsPatterns() throws Exception {
        Setup x = setup();
        ApiClient c = x.student().client();
        MvcResult q = expect(c.postJson("/api/questions", pyq(x.subject(), x.unit1(), x.topic1(), 2023, "Nov", 5, "SHORT_ANSWER")), 201);
        assertThat(read(q, "$.originLabel")).isEqualTo("Previous-year question (2023)");
        assertThat(read(q, "$.concepts[0].title")).isEqualTo("Journal entries");
        assertThat(read(q, "$.editable")).isEqualTo("true");
        expect(c.postJson("/api/questions", pyq(x.subject(), x.unit1(), x.topic1(), 2024, "Nov", 10, "LONG_ANSWER")), 201);
        expect(c.postJson("/api/questions", pyq(x.subject(), x.unit2(), x.topic2(), 2024, "Nov", 5, "SHORT_ANSWER")), 201);
        expect(c.postJson("/api/questions", pyq(x.subject(), x.unit1(), null, 2022, "Apr", 2, "JOURNAL_ENTRY")), 201);
        MvcResult own = expect(c.postJson("/api/questions", """
                {"origin":"STUDENT_ADDED","subjectId":"%s","questionType":"SHORT_ANSWER","stem":"My own practice question"}"""
                .formatted(x.subject())), 201);
        assertThat(read(own, "$.originLabel")).isEqualTo("Added by you");
        assertThat(body(own)).doesNotContain("\"examYear\"");

        // a previous-year question needs its year, and not a future one
        expect(c.postJson("/api/questions", """
                {"origin":"PREVIOUS_YEAR","subjectId":"%s","questionType":"MCQ","stem":"No year"}""".formatted(x.subject())), 400);
        expect(c.postJson("/api/questions", pyq(x.subject(), null, null, LocalDate.now().getYear() + 1, "Nov", 2, "MCQ")), 400);
        // unit and topic must belong to the subject
        Setup other = setup();
        expect(c.postJson("/api/questions", pyq(x.subject(), other.unit1(), null, 2023, "Nov", 2, "MCQ")), 400);

        // filters and paging
        MvcResult all = expect(c.get("/api/questions?subjectId=" + x.subject()), 200);
        assertThat(read(all, "$.totalItems")).isEqualTo("5");
        assertThat(read(expect(c.get("/api/questions?subjectId=" + x.subject() + "&year=2024"), 200), "$.totalItems")).isEqualTo("2");
        assertThat(read(expect(c.get("/api/questions?unitId=" + x.unit1()), 200), "$.totalItems")).isEqualTo("3");
        assertThat(read(expect(c.get("/api/questions?conceptId=" + x.topic1()), 200), "$.totalItems")).isEqualTo("2");
        assertThat(read(expect(c.get("/api/questions?type=LONG_ANSWER"), 200), "$.totalItems")).isEqualTo("1");
        assertThat(read(expect(c.get("/api/questions?marks=5&subjectId=" + x.subject()), 200), "$.totalItems")).isEqualTo("2");
        assertThat(read(expect(c.get("/api/questions?origin=STUDENT_ADDED"), 200), "$.totalItems")).isEqualTo("1");
        assertThat(read(expect(c.get("/api/questions?q=practice"), 200), "$.totalItems")).isEqualTo("1");
        MvcResult paged = expect(c.get("/api/questions?subjectId=" + x.subject() + "&size=2&page=1&sort=examYear,desc"), 200);
        assertThat(read(paged, "$.totalPages")).isEqualTo("3");
        assertThat((List<?>) JsonPath.read(body(paged), "$.items")).hasSize(2);
        expect(c.get("/api/questions?sort=stem_md;DROP TABLE questions"), 200);   // unknown sort column is ignored

        // patterns: 3 papers (2022 Apr, 2023 Nov, 2024 Nov); unit 1 appears in all 3
        MvcResult p = expect(c.get("/api/questions/patterns?subjectId=" + x.subject()), 200);
        assertThat(read(p, "$.totalPapers")).isEqualTo("3");
        assertThat(read(p, "$.units[0].label")).isEqualTo("Unit 1 — Basics");
        assertThat(read(p, "$.units[0].papers")).isEqualTo("3");
        assertThat(read(p, "$.units[0].text")).isEqualTo("Appeared in 3 of the 3 papers you've added");
        assertThat(read(p, "$.units[1].papers")).isEqualTo("1");
        assertThat(read(p, "$.note")).isEqualTo("Based on past papers only. Future questions cannot be guaranteed.");
    }

    @Test
    void editingIsOwnOnlyAndVersioned() throws Exception {
        Setup x = setup();
        ApiClient c = x.student().client();
        MvcResult q = expect(c.postJson("/api/questions", pyq(x.subject(), x.unit1(), null, 2023, "Nov", 5, "SHORT_ANSWER")), 201);
        String id = read(q, "$.id");
        String edit = pyq(x.subject(), x.unit2(), x.topic2(), 2021, "Apr", 6, "SHORT_ANSWER");
        MvcResult edited = expect(c.putJson("/api/questions/" + id, edit, 0), 200);
        assertThat(read(edited, "$.unitTitle")).isEqualTo("Final accounts");
        assertThat(read(edited, "$.version")).isEqualTo("1");
        assertThat(read(expect(c.putJson("/api/questions/" + id, edit, 0), 409), "$.code")).isEqualTo("CONFLICT_VERSION");

        assertThat(read(expect(c.postJson("/api/questions/" + id + "/concept-suggestions", "{}"), 503), "$.code"))
                .isEqualTo("AI_NOT_CONFIGURED");
        assertThat(read(expect(c.postJson("/api/questions/generate-similar", "{}"), 503), "$.code")).isEqualTo("AI_NOT_CONFIGURED");

        ApiClient other = new ApiClient(mvc);
        other.registerNewStudent("Other");
        expect(other.get("/api/questions/" + id), 404);
        expect(other.putJson("/api/questions/" + id, edit, 1), 404);
        expect(other.delete("/api/questions/" + id), 404);
        expect(other.get("/api/questions/patterns?subjectId=" + x.subject()), 404);
        expect(other.postJson("/api/questions", pyq(x.subject(), null, null, 2023, "Nov", 2, "MCQ")), 404);
        assertThat(read(expect(other.get("/api/questions?subjectId=" + x.subject()), 200), "$.totalItems")).isEqualTo("0");

        expect(c.delete("/api/questions/" + id), 204);
        expect(c.get("/api/questions/" + id), 404);
    }
}
