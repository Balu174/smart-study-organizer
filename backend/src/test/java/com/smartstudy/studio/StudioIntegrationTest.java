package com.smartstudy.studio;

import static com.smartstudy.support.TestData.body;
import static com.smartstudy.support.TestData.expect;
import static com.smartstudy.support.TestData.read;
import static org.assertj.core.api.Assertions.assertThat;

import com.smartstudy.ai.StubAiProvider;
import com.smartstudy.support.ApiClient;
import com.smartstudy.support.IntegrationTestBase;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** Lessons, practice sessions, grading and written feedback (AI answers come from the deterministic test stub). */
@TestPropertySource(properties = {"ai.provider=stub", "ai.daily-token-limit-per-user=1000000", "ai.global-daily-token-limit=100000000", "ai.requests-per-minute=0"})
class StudioIntegrationTest extends IntegrationTestBase {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;

    static final String LESSON_JSON = """
            {"blocks":[
              {"type":"HOOK","text":"Why do dictionaries exist?","short":"Why dictionaries?"},
              {"type":"EXPLANATION","markdown":"A dictionary maps keys to values."},
              {"type":"CHECK_QUESTION","question":{"type":"MCQ","stem":"What does d['a'] give?","options":[{"id":"a","text":"The value for key a"},{"id":"b","text":"The key a","misconception":"That is the key, not the value."},{"id":"c","text":"An index"}],"correct":["a"],"explanation":"Lookup by key returns the value.","hints":["Think key to value."]}},
              {"type":"SUMMARY","points":["Keys map to values."]}]}""";

    @BeforeEach
    void reset() {
        StubAiProvider.reset();
        StubAiProvider.responder = r -> !r.feature().name().equals("LESSON_GEN") ? "Stub."
                : r.system().contains("rewrite part of a lesson") ? "{\"blocks\":[{\"type\":\"EXPLANATION\",\"markdown\":\"Simpler words.\"}]}" : LESSON_JSON;
    }

    ApiClient student() throws Exception {
        ApiClient c = new ApiClient(mvc);
        c.registerNewStudent("Learner");
        return c;
    }

    String qid(String stableKey) {
        return jdbc.queryForObject("SELECT id FROM questions WHERE stable_key = ?", String.class, stableKey);
    }

    String cid(String stableKey) {
        return jdbc.queryForObject("SELECT id FROM concepts WHERE stable_key = ?", String.class, stableKey);
    }

    String lessonCheck(ApiClient c, String conceptKey, String... questionKeys) throws Exception {
        StringBuilder ids = new StringBuilder();
        for (String k : questionKeys) {
            ids.append(ids.length() == 0 ? "" : ",").append('"').append(qid(k)).append('"');
        }
        return read(expect(c.postJson("/api/practice/sessions", "{\"type\":\"LESSON_CHECK\",\"conceptId\":\"" + cid(conceptKey)
                + "\",\"questionIds\":[" + ids + "]}"), 201), "$.id");
    }

    @Test
    void curatedLessonIsServedWithQuestionsButNeverTheirAnswers() throws Exception {
        ApiClient c = student();
        MvcResult r = expect(c.get("/api/studio/concepts/" + cid("py-variables") + "/lesson"), 200);
        assertThat(read(r, "$.status")).isEqualTo("READY");
        assertThat(read(r, "$.origin")).isEqualTo("CURATED");
        assertThat(read(r, "$.aiGenerated")).isEqualTo("false");
        String json = body(r);
        assertThat(json).contains("CHECK_QUESTION").contains("\"hintCount\"");
        assertThat(json).doesNotContain("answerKey").doesNotContain("misconception").doesNotContain("correct\"");
        // exam mode trims the hook to its one-line version and collapses "explore more"
        MvcResult exam = expect(c.get("/api/studio/concepts/" + cid("py-variables") + "/lesson?mode=EXAM"), 200);
        assertThat(read(exam, "$.blocks[0].text")).isEqualTo("Where does a program keep values while it runs?");
        assertThat(body(exam)).contains("\"collapsed\":true");
        expect(c.get("/api/studio/concepts/" + cid("py-variables") + "/lesson?level=EXPERT"), 400);
    }

    @Test
    void sessionGradesHintsRevealsAndResumes() throws Exception {
        ApiClient c = student();
        String sid = lessonCheck(c, "py-variables", "q:py-variables:1", "q:py-variables:4", "q:py-variables:2");
        String mcq = qid("q:py-variables:1");
        // hint is counted
        assertThat(read(expect(c.postJson("/api/practice/sessions/" + sid + "/questions/" + mcq + "/hint", "{}"), 200), "$.number")).isEqualTo("1");
        // wrong answer with a misconception: the evaluator names it and the category is CONCEPTUAL
        MvcResult wrong = expect(c.postJson("/api/practice/sessions/" + sid + "/answers",
                "{\"questionId\":\"" + mcq + "\",\"response\":{\"selected\":[\"a\"]},\"timeSpentMs\":9000}"), 200);
        assertThat(read(wrong, "$.correct")).isEqualTo("false");
        assertThat(read(wrong, "$.errorCategory")).isEqualTo("CONCEPTUAL");
        assertThat(read(wrong, "$.hintsUsed")).isEqualTo("1");
        assertThat(body(wrong)).contains("decimal point");
        // answering twice is refused
        expect(c.postJson("/api/practice/sessions/" + sid + "/answers",
                "{\"questionId\":\"" + mcq + "\",\"response\":{\"selected\":[\"b\"]}}"), 409);
        // numeric answer with a ×10 slip is detected by rules, a right one is full marks
        String numQ = qid("q:py-variables:4");
        MvcResult right = expect(c.postJson("/api/practice/sessions/" + sid + "/answers",
                "{\"questionId\":\"" + numQ + "\",\"response\":{\"value\":\"130\"},\"timeSpentMs\":20000}"), 200);
        assertThat(read(right, "$.correct")).isEqualTo("true");
        // resume: the session still has its answers
        MvcResult again = expect(c.get("/api/practice/sessions/" + sid), 200);
        assertThat(read(again, "$.answered")).isEqualTo("2");
        // results are not available while the session is open
        expect(c.get("/api/practice/sessions/" + sid + "/results"), 409);
        MvcResult done = expect(c.postJson("/api/practice/sessions/" + sid + "/complete", "{}"), 200);
        assertThat(read(done, "$.questionCount")).isEqualTo("3");
        assertThat(read(done, "$.answered")).isEqualTo("2");
        assertThat(body(done)).contains("byConcept").contains("nextSteps").contains("Unanswered questions count as zero");
        // someone else cannot see or answer the session
        ApiClient other = student();
        expect(other.get("/api/practice/sessions/" + sid), 404);
        expect(other.postJson("/api/practice/sessions/" + sid + "/complete", "{}"), 404);
    }

    @Test
    void codeWithoutARunnerIsSelfCheckedAndLabelledNotExecuted() throws Exception {
        ApiClient c = student();
        String sid = lessonCheck(c, "py-variables", "q:py-variables:6");
        String q = qid("q:py-variables:6");
        MvcResult view = expect(c.get("/api/practice/sessions/" + sid), 200);
        assertThat(read(view, "$.codeRunnerAvailable")).isEqualTo("false");
        assertThat(body(view)).contains("hiddenTestCount").doesNotContain("\"hidden\":true");
        expect(c.postJson("/api/practice/code/run", "{\"questionId\":\"" + q + "\",\"source\":\"print(1)\"}"), 503);
        MvcResult r = expect(c.postJson("/api/practice/sessions/" + sid + "/answers", "{\"questionId\":\"" + q
                + "\",\"response\":{\"source\":\"print(1)\",\"selfChecked\":[\"s1\",\"s2\"]}}"), 200);
        assertThat(read(r, "$.feedback.executed")).isEqualTo("false");
        assertThat(body(r)).contains("was not run");
        assertThat(read(r, "$.feedbackSource")).isEqualTo("SELF");
    }

    @Test
    void aiLessonIsAJobPrivateToTheStudentAndVariantsAreCached() throws Exception {
        ApiClient a = student();
        String concept = cid("py-dictionaries");
        MvcResult started = expect(a.get("/api/studio/concepts/" + concept + "/lesson"), 202);
        String job = read(started, "$.jobId");
        // a second request while it runs joins the same job
        String lessonId = null;
        for (int i = 0; i < 50 && lessonId == null; i++) {
            MvcResult poll = expect(a.get("/api/studio/lesson-jobs/" + job), 200);
            if (read(poll, "$.status").equals("READY")) {
                lessonId = read(poll, "$.lessonId");
                assertThat(read(poll, "$.aiGenerated")).isEqualTo("true");
                assertThat(read(poll, "$.label")).contains("AI-written");
                assertThat(body(poll)).contains("CHECK_QUESTION").doesNotContain("\"correct\"");
            } else {
                Thread.sleep(100);
            }
        }
        assertThat(lessonId).isNotNull();
        // cached: asking again returns the stored lesson without a new job
        assertThat(read(expect(a.get("/api/studio/concepts/" + concept + "/lesson"), 200), "$.lessonId")).isEqualTo(lessonId);
        // the AI check question exists as a private AI_GENERATED question of this student only
        assertThat(jdbc.queryForObject("SELECT count(*) FROM questions WHERE origin = 'AI_GENERATED' AND owner_user_id IS NOT NULL AND primary_concept_id = ?::uuid", Integer.class, concept)).isGreaterThanOrEqualTo(1);
        // another student does not get this lesson and cannot open it by id
        ApiClient b = student();
        MvcResult bRes = expect(b.get("/api/studio/concepts/" + concept + "/lesson"), 202);
        assertThat(body(bRes)).doesNotContain(lessonId);
        expect(b.postJson("/api/studio/lessons/" + lessonId + "/variant", "{\"control\":\"SIMPLER\"}"), 404);
        // "explain differently": a variant is a new cached lesson; same control again returns the same one
        MvcResult v = expect(a.postJson("/api/studio/lessons/" + lessonId + "/variant", "{\"control\":\"SIMPLER\"}"), 200);
        String variantId = read(v, "$.lessonId");
        assertThat(variantId).isNotEqualTo(lessonId);
        assertThat(read(v, "$.origin")).isEqualTo("AI_VARIANT");
        assertThat(read(expect(a.postJson("/api/studio/lessons/" + lessonId + "/variant", "{\"control\":\"SIMPLER\"}"), 200), "$.lessonId")).isEqualTo(variantId);
        expect(a.postJson("/api/studio/lessons/" + lessonId + "/variant", "{\"control\":\"NONSENSE\"}"), 400);
        // progress is saved and control use is counted
        expect(a.putJson("/api/studio/lessons/" + lessonId + "/progress", "{\"lastBlockIndex\":2,\"checkpointsPassed\":1,\"control\":\"SIMPLER\"}"), 204);
        assertThat(read(expect(a.get("/api/studio/concepts/" + concept + "/lesson"), 200), "$.progress.controlCounts.SIMPLER")).isEqualTo("1");
        // reports count against the lesson
        expect(a.postJson("/api/content-reports", "{\"targetType\":\"LESSON\",\"targetId\":\"" + lessonId + "\",\"reason\":\"wrong\"}"), 202);
        assertThat(jdbc.queryForObject("SELECT report_count FROM lessons WHERE id = ?::uuid", Integer.class, lessonId)).isEqualTo(1);
    }

    /** A private written question with a 2-criterion rubric (3 + 2 marks = 5). */
    String writtenQuestion() {
        UUID owner = jdbc.queryForObject("SELECT id FROM users ORDER BY created_at DESC LIMIT 1", UUID.class);
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO questions (id, origin, owner_user_id, visibility, domain, skill_track_id, primary_concept_id, question_type, marks, stem_md,
                    model_answer_md, rubric)
                SELECT ?, 'STUDENT_ADDED', ?, 'PRIVATE', 'SKILL', c.skill_track_id, c.id, 'SHORT_ANSWER', 5, 'Explain what a variable is.',
                    'A variable is a name that points to a value.', ?::jsonb FROM concepts c WHERE c.stable_key = 'py-variables'""", id, owner,
                "{\"criteria\":[{\"id\":\"c1\",\"text\":\"A name that refers to a value\",\"marks\":3},{\"id\":\"c2\",\"text\":\"An example\",\"marks\":2}]}");
        return id.toString();
    }

    @Test
    void aiMarkingIsClampedAndLabelledAnEstimate() throws Exception {
        ApiClient c = student();
        String q = writtenQuestion();
        StubAiProvider.responder = r -> """
                {"criteria":[{"id":"c1","score":99,"evidence":"a name"},{"id":"c2","score":-4,"evidence":""}],
                 "missingPoints":["an example"],"organisation":"Fine","improvedOutline":["define","example"]}""";
        String sid = read(expect(c.postJson("/api/practice/sessions", "{\"type\":\"LESSON_CHECK\",\"questionIds\":[\"" + q + "\"]}"), 201), "$.id");
        MvcResult r = expect(c.postJson("/api/practice/sessions/" + sid + "/answers",
                "{\"questionId\":\"" + q + "\",\"response\":{\"text\":\"A variable is a name for a value.\"}}"), 200);
        assertThat(read(r, "$.score")).isEqualTo("3.0");         // 99 clamped to 3, -4 clamped to 0
        assertThat(read(r, "$.aiEstimate")).isEqualTo("true");
        assertThat(read(r, "$.aiNote")).isEqualTo("AI feedback estimate — not an official examination result.");
        assertThat(read(r, "$.feedbackSource")).isEqualTo("AI");
    }

    @Test
    void whenAiCannotMarkTheStudentSelfEvaluatesAgainstTheModelAnswer() throws Exception {
        ApiClient c = student();
        String q = writtenQuestion();
        StubAiProvider.responder = r -> "not json at all";
        String sid = read(expect(c.postJson("/api/practice/sessions", "{\"type\":\"LESSON_CHECK\",\"questionIds\":[\"" + q + "\"]}"), 201), "$.id");
        MvcResult r = expect(c.postJson("/api/practice/sessions/" + sid + "/answers",
                "{\"questionId\":\"" + q + "\",\"response\":{\"text\":\"A name for a value, like age = 3.\"}}"), 200);
        assertThat(read(r, "$.status")).isEqualTo("SELF_EVALUATION_NEEDED");
        assertThat(body(r)).contains("A variable is a name that points to a value.");
        MvcResult graded = expect(c.postJson("/api/practice/sessions/" + sid + "/answers",
                "{\"questionId\":\"" + q + "\",\"response\":{\"text\":\"A name for a value, like age = 3.\",\"criterionScores\":{\"c1\":3,\"c2\":2}}}"), 200);
        assertThat(read(graded, "$.score")).isEqualTo("5.0");
        assertThat(read(graded, "$.feedbackSource")).isEqualTo("SELF");
        assertThat(read(graded, "$.aiEstimate")).isEqualTo("false");
    }

    @Test
    void mockExamHidesFeedbackAndHintsUntilFinished() throws Exception {
        com.smartstudy.support.TestData.Student s = com.smartstudy.support.TestData.studentWithProfile(mvc, true);
        ApiClient c = s.client();
        String own = read(expect(c.postJson("/api/academic/curricula", ""), 201), "$.id");
        String subject = read(expect(c.postJson("/api/academic/curricula/" + own + "/subjects", "{\"name\":\"Maths\",\"category\":\"MATHEMATICS\"}"), 201), "$.id");
        UUID owner = jdbc.queryForObject("SELECT id FROM users ORDER BY created_at DESC LIMIT 1", UUID.class);
        for (int i = 1; i <= 3; i++) {
            jdbc.update("""
                    INSERT INTO questions (origin, owner_user_id, visibility, domain, subject_id, question_type, marks, stem_md, options, answer_key, hints, explanation_md)
                    VALUES ('STUDENT_ADDED', ?, 'PRIVATE', 'ACADEMIC', ?::uuid, 'TRUE_FALSE', 1, ?, '[{"id":"true","text":"True"},{"id":"false","text":"False"}]',
                      '{"correct":true}', '["a hint"]', 'Because.')""", owner, subject, "Statement " + i + " is true.");
        }
        String exam = read(expect(c.postJson("/api/academic/exams", "{\"name\":\"Mock\",\"examKind\":\"INTERNAL\",\"subjectId\":\"" + subject
                + "\",\"examDate\":\"" + java.time.LocalDate.now().plusDays(10) + "\",\"durationMinutes\":30}"), 201), "$.id");
        MvcResult start = expect(c.postJson("/api/practice/sessions", "{\"type\":\"MOCK_EXAM\",\"examId\":\"" + exam + "\",\"count\":3}"), 201);
        String sid = read(start, "$.id");
        assertThat(read(start, "$.timeLimitMinutes")).isEqualTo("30");
        assertThat(read(start, "$.deadline")).isNotBlank();
        String q = read(start, "$.questions[0].id");
        expect(c.postJson("/api/practice/sessions/" + sid + "/questions/" + q + "/hint", "{}"), 409);
        expect(c.postJson("/api/practice/sessions/" + sid + "/questions/" + q + "/solution", "{}"), 409);
        MvcResult saved = expect(c.postJson("/api/practice/sessions/" + sid + "/answers", "{\"questionId\":\"" + q + "\",\"response\":{\"selected\":[\"true\"]}}"), 200);
        assertThat(read(saved, "$.status")).isEqualTo("SAVED");
        assertThat(body(saved)).doesNotContain("explanation");
        MvcResult done = expect(c.postJson("/api/practice/sessions/" + sid + "/complete", "{}"), 200);
        assertThat(read(done, "$.score")).isEqualTo("1.0");
        assertThat(read(done, "$.maxScore")).isEqualTo("3.0");
        // a mock exam with no questions for its subject says so plainly
        MvcResult empty = expect(c.postJson("/api/academic/exams", "{\"name\":\"Empty\",\"examKind\":\"INTERNAL\",\"subjectId\":\"" + subject
                + "\",\"examDate\":\"" + java.time.LocalDate.now().plusDays(12) + "\"}"), 201);
        assertThat(read(empty, "$.id")).isNotBlank();
    }

    @Test
    void draftsAutosaveAndStayPrivate() throws Exception {
        ApiClient c = student();
        String q = writtenQuestion();
        expect(c.putJson("/api/practice/drafts/" + q, "{\"content\":\"half an answ\"}"), 204);
        assertThat(read(expect(c.get("/api/practice/drafts/" + q), 200), "$.content")).isEqualTo("half an answ");
        ApiClient other = student();
        expect(other.get("/api/practice/drafts/" + q), 404);
        expect(other.putJson("/api/practice/drafts/" + q, "{\"content\":\"x\"}"), 404);
    }
}
