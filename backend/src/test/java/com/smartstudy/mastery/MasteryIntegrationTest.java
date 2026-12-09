package com.smartstudy.mastery;

import static com.smartstudy.support.TestData.body;
import static com.smartstudy.support.TestData.expect;
import static com.smartstudy.support.TestData.read;
import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import com.smartstudy.support.ApiClient;
import com.smartstudy.support.IntegrationTestBase;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Mastery engine, knowledge maps, gap diagnosis, planner reactions and the progress page against the real database. */
class MasteryIntegrationTest extends IntegrationTestBase {

    static final String AUTO = "('MCQ','MULTI_SELECT','TRUE_FALSE','FILL_BLANK','NUMERICAL','ORDERING')";

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired JsonMapper mapper;

    ApiClient student() throws Exception {
        ApiClient c = new ApiClient(mvc);
        c.registerNewStudent("Learner");
        return c;
    }

    String cid(String key) {
        return jdbc.queryForObject("SELECT id FROM concepts WHERE stable_key = ?", String.class, key);
    }

    String userId(ApiClient c) throws Exception {
        return read(expect(c.get("/api/auth/me"), 200), "$.id");
    }

    List<String> autoQuestions(String conceptKey) {
        return jdbc.queryForList("SELECT id::text FROM questions WHERE primary_concept_id = ?::uuid AND question_type IN " + AUTO
                + " ORDER BY stable_key", String.class, cid(conceptKey));
    }

    /** A response that the server will mark correct (or wrong), built from the stored answer key. */
    String response(String questionId, boolean correct) {
        Map<String, Object> q = jdbc.queryForMap("SELECT question_type, answer_key::text AS k, options::text AS o FROM questions WHERE id = ?::uuid",
                questionId);
        JsonNode key = mapper.readTree((String) q.get("k"));
        String type = (String) q.get("question_type");
        return switch (type) {
            case "MCQ", "MULTI_SELECT" -> {
                List<String> right = new ArrayList<>();
                key.path("correct").forEach(n -> right.add(n.asString("")));
                String pick = right.getFirst();
                if (!correct) {
                    for (JsonNode o : mapper.readTree((String) q.get("o"))) {
                        if (!right.contains(o.path("id").asString(""))) {
                            pick = o.path("id").asString("");
                            break;
                        }
                    }
                    yield "{\"selected\":[\"" + pick + "\"]}";
                }
                yield "{\"selected\":" + key.path("correct") + "}";
            }
            case "TRUE_FALSE" -> "{\"selected\":" + (correct == key.path("correct").asBoolean()) + "}";
            case "NUMERICAL" -> "{\"value\":\"" + (correct ? key.path("value").asString("") : "987654") + "\"}";
            case "FILL_BLANK" -> {
                List<String> blanks = new ArrayList<>();
                key.path("accepted").forEach(a -> blanks.add("\"" + (correct ? a.get(0).asString("") : "zzz") + "\""));
                yield "{\"blanks\":" + blanks + "}";
            }
            case "ORDERING" -> {
                List<String> order = new ArrayList<>();
                key.path("order").forEach(n -> order.add("\"" + n.asString("") + "\""));
                if (!correct) {
                    java.util.Collections.reverse(order);
                }
                yield "{\"order\":" + order + "}";
            }
            default -> throw new IllegalArgumentException(type);
        };
    }

    void answer(ApiClient c, String session, String questionId, boolean correct) throws Exception {
        expect(c.postJson("/api/practice/sessions/" + session + "/answers", "{\"questionId\":\"" + questionId + "\",\"response\":"
                + response(questionId, correct) + ",\"timeSpentMs\":15000}"), 200);
    }

    String lessonCheck(ApiClient c, String conceptKey, List<String> qids) throws Exception {
        String ids = String.join(",", qids.stream().map(q -> "\"" + q + "\"").toList());
        return read(expect(c.postJson("/api/practice/sessions", "{\"type\":\"LESSON_CHECK\",\"conceptId\":\"" + cid(conceptKey)
                + "\",\"questionIds\":[" + ids + "]}"), 201), "$.id");
    }

    @Test
    void answersBuildMasteryWithExplanationsButOneSessionNeverMasters() throws Exception {
        ApiClient c = student();
        String concept = cid("py-conditionals");
        List<String> qs = autoQuestions("py-conditionals");
        assertThat(qs.size()).isGreaterThanOrEqualTo(4);
        String s = lessonCheck(c, "py-conditionals", qs);
        for (String q : qs) {
            answer(c, s, q, true);
        }
        MvcResult r = expect(c.get("/api/concepts/" + concept), 200);
        assertThat(read(r, "$.mastery.state")).isEqualTo("DEMONSTRATED_UNDERSTANDING");
        assertThat(read(r, "$.mastery.reviewIntervalDays")).isEqualTo("1");
        List<String> why = JsonPath.read(body(r), "$.evidence[*].explanation");
        assertThat(why).isNotEmpty().allSatisfy(w -> assertThat(w).isNotBlank());
        String u = userId(c);
        Integer events = jdbc.queryForObject("SELECT count(*) FROM mastery_events WHERE user_id = ?::uuid AND concept_id = ?::uuid AND attempt_id IS NOT NULL",
                Integer.class, u, concept);
        assertThat(events).isEqualTo(qs.size());
        Integer changes = jdbc.queryForObject("SELECT count(*) FROM mastery_events WHERE user_id = ?::uuid AND state_before <> state_after",
                Integer.class, u);
        assertThat(changes).isEqualTo(2);   // NOT_STARTED → LEARNING → UNDERSTOOD, each with a row
        assertThat(jdbc.queryForObject("SELECT state FROM concept_mastery WHERE user_id = ?::uuid AND concept_id = ?::uuid", String.class, u, concept))
                .isNotEqualTo("MASTERED");

        // The review comes due: the concept needs revision and the dashboard suggests a retention check.
        jdbc.update("UPDATE concept_mastery SET next_review_at = now() - interval '1 hour' WHERE user_id = ?::uuid", u);
        String dash = body(expect(c.get("/api/dashboard"), 200));
        assertThat(dash).contains("review:" + concept).contains("RETENTION_CHECK");
        assertThat(read(expect(c.get("/api/concepts/" + concept), 200), "$.mastery.state")).isEqualTo("NEEDS_REVISION");
    }

    @Test
    void wrongAnswersStepDownAndClassifyMistakes() throws Exception {
        ApiClient c = student();
        List<String> qs = autoQuestions("py-loops");
        String s = lessonCheck(c, "py-loops", qs.subList(0, 3));
        for (String q : qs.subList(0, 3)) {
            answer(c, s, q, false);
        }
        String u = userId(c);
        assertThat(jdbc.queryForList("SELECT decision FROM adaptation_decisions WHERE user_id = ?::uuid", String.class, u)).contains("STEP_DOWN");
        assertThat(jdbc.queryForObject("SELECT state FROM concept_mastery WHERE user_id = ?::uuid AND concept_id = ?::uuid", String.class, u,
                cid("py-loops"))).isEqualTo("NEEDS_PRACTICE");
        assertThat(jdbc.queryForList("SELECT DISTINCT error_category FROM attempts WHERE user_id = ?::uuid", String.class, u))
                .doesNotContain("NONE");

        // The student's own choice wins and is recorded as an override.
        MvcResult p = expect(c.postJson("/api/concepts/" + cid("py-loops") + "/pace", "{\"pace\":\"SLOWER\",\"difficultyPreference\":\"EASIER\"}"), 200);
        assertThat(read(p, "$.mastery.paceChoice")).isEqualTo("SLOWER");
        assertThat(read(p, "$.adaptations[0].decision")).isEqualTo("PACE_SLOWER");
        assertThat(read(p, "$.adaptations[0].studentOverridden")).isEqualTo("true");
        expect(c.postJson("/api/concepts/" + cid("py-loops") + "/pace", "{\"pace\":\"WARP\"}"), 400);
    }

    @Test
    void stillNeedingPracticeAfterThePlannedSlotReplansWithTookLonger() throws Exception {
        ApiClient c = student();
        String track = JsonPath.<List<String>>read(body(expect(c.get("/api/skills/tracks?q=Python"), 200)),
                "$[?(@.key=='python-fundamentals')].id").getFirst();
        String goal = read(expect(c.postJson("/api/skills/goals", """
                {"title":"Learn Python","desiredOutcome":"Automate tasks","currentLevel":"NONE","weeklyMinutes":180,"skillTrackId":"%s"}"""
                .formatted(track)), 201), "$.id");
        expect(c.postJson("/api/skills/goals/" + goal + "/roadmap", "{\"mode\":\"TRACK\"}"), 200);
        String u = userId(c);
        // The Loops sessions were planned for three days ago (the slot has passed).
        int moved = jdbc.update("""
                UPDATE roadmap_items SET scheduled_date = current_date - 3
                WHERE concept_id = ?::uuid AND roadmap_id IN (SELECT id FROM roadmaps WHERE user_id = ?::uuid)""", cid("py-loops"), u);
        assertThat(moved).isPositive();

        List<String> qs = autoQuestions("py-loops").subList(0, 3);
        String s = lessonCheck(c, "py-loops", qs);
        for (String q : qs) {
            answer(c, s, q, false);
        }
        assertThat(jdbc.queryForObject("SELECT state FROM concept_mastery WHERE user_id = ?::uuid AND concept_id = ?::uuid", String.class, u,
                cid("py-loops"))).isEqualTo("NEEDS_PRACTICE");
        List<Map<String, Object>> changes = jdbc.queryForList("""
                SELECT pc.trigger, pc.summary FROM plan_changes pc JOIN roadmaps r ON r.id = pc.roadmap_id
                WHERE r.user_id = ?::uuid AND pc.trigger = 'TOOK_LONGER'""", u);
        assertThat(changes).hasSize(1);
        assertThat((String) changes.getFirst().get("summary")).contains("still needs practice after its planned sessions");
        assertThat(jdbc.queryForList("""
                SELECT pc.trigger FROM plan_changes pc JOIN roadmaps r ON r.id = pc.roadmap_id WHERE r.user_id = ?::uuid""", String.class, u))
                .doesNotContain("LEARNED_FASTER");

        // A second student's mastery change never replans the first student's roadmap.
        ApiClient other = student();
        String s2 = lessonCheck(other, "py-loops", qs);
        for (String q : qs) {
            answer(other, s2, q, false);
        }
        assertThat(jdbc.queryForObject("""
                SELECT count(*) FROM plan_changes pc JOIN roadmaps r ON r.id = pc.roadmap_id
                WHERE r.user_id = ?::uuid AND pc.trigger = 'TOOK_LONGER'""", Integer.class, u)).isEqualTo(1);
    }

    @Test
    void gapDiagnosisFindsTheWeakestPrerequisiteAndReturnsToTheTopic() throws Exception {
        ApiClient c = student();
        MvcResult g = expect(c.postJson("/api/gaps/diagnose", "{\"conceptId\":\"" + cid("py-nested-loops") + "\"}"), 201);
        String gap = read(g, "$.id");
        assertThat(read(g, "$.step")).isEqualTo("2");
        List<String> suspected = JsonPath.read(body(g), "$.suspected[*].id");
        assertThat(suspected).contains(cid("py-loops"), cid("py-conditionals"));
        // Starting again resumes the same check.
        assertThat(read(expect(c.postJson("/api/gaps/diagnose", "{\"conceptId\":\"" + cid("py-nested-loops") + "\"}"), 201), "$.id")).isEqualTo(gap);
        String session = read(g, "$.diagnosticSessionId");
        expect(c.postJson("/api/gaps/" + gap + "/answer", "{}"), 400);   // not answered yet

        List<String> loops = autoQuestions("py-loops");
        List<String> qids = JsonPath.read(body(expect(c.get("/api/practice/sessions/" + session), 200)), "$.questions[*].id");
        assertThat(qids.size()).isBetween(4, 8);
        for (String q : qids) {
            answer(c, session, q, !loops.contains(q));   // loops wrong, conditionals right
        }
        MvcResult found = expect(c.postJson("/api/gaps/" + gap + "/answer", "{}"), 200);
        assertThat(read(found, "$.status")).isEqualTo("GAP_FOUND");
        assertThat(read(found, "$.step")).isEqualTo("4");
        assertThat(read(found, "$.gap.id")).isEqualTo(cid("py-loops"));
        assertThat(read(found, "$.findings.why")).contains("Nested loops").contains("Loops");
        assertThat(read(expect(c.postJson("/api/gaps/" + gap + "/answer", "{}"), 200), "$.step")).isEqualTo("5");
        MvcResult check = expect(c.postJson("/api/gaps/" + gap + "/answer", "{}"), 200);
        assertThat(read(check, "$.step")).isEqualTo("6");
        String re = read(check, "$.reassessmentSessionId");
        List<String> reQs = JsonPath.read(body(expect(c.get("/api/practice/sessions/" + re), 200)), "$.questions[*].id");
        assertThat(reQs).isNotEmpty().allSatisfy(q -> assertThat(qids).doesNotContain(q));   // new questions
        for (String q : reQs) {
            answer(c, re, q, true);
        }
        MvcResult done = expect(c.postJson("/api/gaps/" + gap + "/answer", "{}"), 200);
        assertThat(read(done, "$.status")).isEqualTo("RESOLVED");
        assertThat(read(done, "$.step")).isEqualTo("7");
        assertThat(read(done, "$.target.title")).isEqualTo("Nested loops");
        expect(c.postJson("/api/gaps/" + gap + "/answer", "{}"), 400);

        // Another student cannot see it.
        expect(student().get("/api/gaps/" + gap), 404);
    }

    @Test
    void noPrerequisiteGapWhenTheDiagnosticIsPassed() throws Exception {
        ApiClient c = student();
        MvcResult g = expect(c.postJson("/api/gaps/diagnose", "{\"conceptId\":\"" + cid("py-loops") + "\"}"), 201);
        String session = read(g, "$.diagnosticSessionId");
        List<String> qids = JsonPath.read(body(expect(c.get("/api/practice/sessions/" + session), 200)), "$.questions[*].id");
        for (String q : qids) {
            answer(c, session, q, true);
        }
        MvcResult r = expect(c.postJson("/api/gaps/" + read(g, "$.id") + "/answer", "{}"), 200);
        assertThat(read(r, "$.status")).isEqualTo("NO_GAP");
        assertThat(read(r, "$.findings.conclusion")).contains("needs more practice");
    }

    @Test
    void prerequisiteEditsRejectCyclesAndCuratedLinksStay() throws Exception {
        ApiClient c = student();
        MvcResult cycle = expect(c.postJson("/api/concepts/" + cid("py-variables") + "/prerequisites",
                "{\"prerequisiteId\":\"" + cid("py-nested-loops") + "\"}"), 409);
        assertThat(read(cycle, "$.code")).isEqualTo("PREREQUISITE_CYCLE");
        expect(c.postJson("/api/concepts/" + cid("py-strings") + "/prerequisites",
                "{\"prerequisiteId\":\"" + cid("py-lists") + "\",\"strength\":\"HELPFUL\"}"), 201);
        expect(c.postJson("/api/concepts/" + cid("py-strings") + "/prerequisites",
                "{\"prerequisiteId\":\"" + cid("py-lists") + "\"}"), 409);
        expect(c.delete("/api/concepts/" + cid("py-strings") + "/prerequisites/" + cid("py-loops")), 403);
        // The student's own edge is invisible to others, then removed.
        String other = body(expect(student().get("/api/concepts/" + cid("py-strings")), 200));
        assertThat(other).doesNotContain(cid("py-lists"));
        expect(c.delete("/api/concepts/" + cid("py-strings") + "/prerequisites/" + cid("py-lists")), 204);
    }

    @Test
    void mapsAreSeparateAndProgressNumbersMatchTheRecords() throws Exception {
        ApiClient c = student();
        String track = JsonPath.<List<String>>read(body(expect(c.get("/api/skills/tracks?q=Python"), 200)),
                "$[?(@.key=='python-fundamentals')].id").getFirst();
        MvcResult g = expect(c.postJson("/api/skills/goals", """
                {"title":"Learn Python","desiredOutcome":"Automate tasks","currentLevel":"NONE","weeklyMinutes":180,"skillTrackId":"%s"}"""
                .formatted(track)), 201);
        String goal = read(g, "$.id");
        expect(c.postJson("/api/skills/goals/" + goal + "/roadmap", "{\"mode\":\"TRACK\"}"), 200);
        String u = userId(c);
        // Topics in the plan become UPCOMING.
        assertThat(jdbc.queryForObject("SELECT state FROM concept_mastery WHERE user_id = ?::uuid AND concept_id = ?::uuid", String.class, u,
                cid("py-conditionals"))).isEqualTo("UPCOMING");

        List<String> qs = autoQuestions("py-conditionals");
        String s = lessonCheck(c, "py-conditionals", qs);
        for (String q : qs) {
            answer(c, s, q, true);
        }
        // Understood earlier than planned → the roadmap was rescheduled with a recorded reason.
        assertThat(jdbc.queryForList("""
                SELECT pc.trigger FROM plan_changes pc JOIN roadmaps r ON r.id = pc.roadmap_id WHERE r.user_id = ?::uuid""", String.class, u))
                .contains("LEARNED_FASTER");

        MvcResult map = expect(c.get("/api/knowledge-map?domain=SKILL&goalId=" + goal), 200);
        assertThat(read(map, "$.title")).isEqualTo("Skill Development Knowledge Map");
        List<String> states = JsonPath.read(body(map), "$.nodes[?(@.id=='" + cid("py-conditionals") + "')].state");
        assertThat(states).containsExactly("DEMONSTRATED_UNDERSTANDING");
        List<Boolean> frontier = JsonPath.read(body(map), "$.nodes[?(@.id=='" + cid("py-loops") + "')].frontier");
        assertThat(frontier).containsExactly(true);    // its only prerequisite is now understood
        List<Boolean> notYet = JsonPath.read(body(map), "$.nodes[?(@.id=='" + cid("py-nested-loops") + "')].frontier");
        assertThat(notYet).containsExactly(false);
        List<?> edges = JsonPath.read(body(map), "$.edges");
        assertThat(edges).isNotEmpty();
        expect(c.get("/api/knowledge-map?domain=ACADEMIC"), 400);
        expect(c.get("/api/knowledge-map?domain=ACADEMIC&subjectId=" + track), 404);

        MvcResult p = expect(c.get("/api/progress?domain=SKILL"), 200);
        Integer answered = jdbc.queryForObject("SELECT count(*) FROM attempts WHERE user_id = ?::uuid AND submitted", Integer.class, u);
        List<Integer> perType = JsonPath.read(body(p), "$.accuracyByType[*].answered");
        assertThat(perType.stream().mapToInt(Integer::intValue).sum()).isEqualTo(answered);
        Integer upcoming = jdbc.queryForObject("SELECT count(*) FROM concept_mastery WHERE user_id = ?::uuid AND domain = 'SKILL' AND state = 'UPCOMING'",
                Integer.class, u);
        assertThat(read(p, "$.states.UPCOMING")).isEqualTo(String.valueOf(upcoming));
        assertThat(read(p, "$.states.DEMONSTRATED_UNDERSTANDING")).isEqualTo("1");
        List<String> insights = JsonPath.read(body(p), "$.insights");
        assertThat(insights).isNotEmpty();
        // Academic progress is separate: nothing from the skill journey shows up.
        MvcResult a = expect(c.get("/api/progress?domain=ACADEMIC"), 200);
        assertThat(read(a, "$.states.DEMONSTRATED_UNDERSTANDING")).isEqualTo("0");
        List<?> academicTypes = JsonPath.read(body(a), "$.accuracyByType");
        assertThat(academicTypes).isEmpty();
        expect(c.get("/api/progress?domain=BOTH"), 400);
    }
}
