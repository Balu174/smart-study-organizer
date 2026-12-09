package com.smartstudy.common;

import static com.smartstudy.support.TestData.body;
import static com.smartstudy.support.TestData.expect;
import static com.smartstudy.support.TestData.read;
import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import com.smartstudy.support.ApiClient;
import com.smartstudy.support.IntegrationTestBase;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/**
 * D.8 in one place: student B can never read or change student A's documents, goals, roadmaps, attempts (practice
 * sessions), conversations, resources, gap checks or mastery. Every direct access answers 404 (never 403, so B cannot even
 * learn that the id exists), and no list B can call contains A's records. Per-feature tests cover more endpoints; this test
 * walks the whole list from the specification with one pair of students.
 */
class CrossUserIsolationIntegrationTest extends IntegrationTestBase {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;

    String cid(String key) {
        return jdbc.queryForObject("SELECT id FROM concepts WHERE stable_key = ?", String.class, key);
    }

    @Test
    void studentBCanNeverSeeOrChangeStudentAsData() throws Exception {
        ApiClient a = new ApiClient(mvc);
        a.registerNewStudent("Student A");
        ApiClient b = new ApiClient(mvc);
        b.registerNewStudent("Student B");
        String loops = cid("py-loops");

        // ---- Student A creates one of everything.
        String doc = read(expect(a.upload("/api/academic/documents", "private-notes.txt", "A's private notes".getBytes(), "docType", "NOTES"), 201), "$.id");
        String track = JsonPath.<List<String>>read(body(expect(a.get("/api/skills/tracks?q=Python"), 200)),
                "$[?(@.key=='python-fundamentals')].id").getFirst();
        String goal = read(expect(a.postJson("/api/skills/goals", """
                {"title":"A's secret goal","weeklyMinutes":180,"skillTrackId":"%s"}""".formatted(track)), 201), "$.id");
        expect(a.postJson("/api/skills/goals/" + goal + "/roadmap", "{\"mode\":\"TRACK\"}"), 200);
        String item = read(expect(a.get("/api/skills/goals/" + goal + "/roadmap"), 200), "$.weeks[0].items[0].id");
        String conv = read(expect(a.postJson("/api/companion/conversations", "{}"), 201), "$.id");
        String resource = read(expect(a.postJson("/api/resources",
                "{\"resourceType\":\"WEBSITE\",\"title\":\"A's private link\",\"url\":\"https://example.org/a\"}"), 201), "$.id");
        String session = read(expect(a.postJson("/api/practice/sessions",
                "{\"type\":\"PRACTICE\",\"conceptId\":\"" + loops + "\",\"count\":3}"), 201), "$.id");
        String question = JsonPath.<List<String>>read(body(expect(a.get("/api/practice/sessions/" + session), 200)), "$.questions[*].id").getFirst();
        expect(a.postJson("/api/practice/sessions/" + session + "/answers",
                "{\"questionId\":\"" + question + "\",\"response\":{\"value\":\"1\"},\"timeSpentMs\":9000}"), 200);
        String gap = read(expect(a.postJson("/api/gaps/diagnose", "{\"conceptId\":\"" + cid("py-nested-loops") + "\"}"), 201), "$.id");
        String aState = read(expect(a.get("/api/concepts/" + loops), 200), "$.mastery.state");
        assertThat(aState).isNotEqualTo("NOT_STARTED");   // A has evidence on Loops now

        // ---- Documents
        expect(b.get("/api/academic/documents/" + doc), 404);
        expect(b.get("/api/academic/documents/" + doc + "/download"), 404);
        expect(b.get("/api/academic/documents/" + doc + "/extraction"), 404);
        expect(b.postJson("/api/academic/documents/" + doc + "/extract", "{}"), 404);
        expect(b.delete("/api/academic/documents/" + doc), 404);
        assertThat(body(expect(b.get("/api/academic/documents"), 200))).doesNotContain(doc).doesNotContain("private-notes");

        // ---- Goals and roadmaps
        expect(b.get("/api/skills/goals/" + goal), 404);
        expect(b.putJson("/api/skills/goals/" + goal, "{\"title\":\"Hacked\",\"weeklyMinutes\":60}"), 404);
        expect(b.delete("/api/skills/goals/" + goal), 404);
        expect(b.get("/api/skills/goals/" + goal + "/roadmap"), 404);
        expect(b.postJson("/api/skills/goals/" + goal + "/roadmap/reschedule", "{}"), 404);
        expect(b.patchJson("/api/roadmaps/items/" + item, "{\"status\":\"DONE\"}"), 404);
        assertThat(body(expect(b.get("/api/skills/goals"), 200))).doesNotContain(goal);

        // ---- Attempts (practice sessions, answers, hints, solutions, results)
        expect(b.get("/api/practice/sessions/" + session), 404);
        expect(b.get("/api/practice/sessions/" + session + "/results"), 404);
        expect(b.postJson("/api/practice/sessions/" + session + "/answers",
                "{\"questionId\":\"" + question + "\",\"response\":{\"value\":\"1\"},\"timeSpentMs\":1000}"), 404);
        expect(b.postJson("/api/practice/sessions/" + session + "/questions/" + question + "/hint", "{}"), 404);
        expect(b.postJson("/api/practice/sessions/" + session + "/questions/" + question + "/solution", "{}"), 404);
        expect(b.postJson("/api/practice/sessions/" + session + "/complete", "{}"), 404);
        assertThat(body(expect(b.get("/api/practice/sessions"), 200))).doesNotContain(session);

        // ---- Conversations
        expect(b.get("/api/companion/conversations/" + conv + "/messages"), 404);
        expect(b.postJson("/api/companion/conversations/" + conv + "/messages?stream=false", "{\"content\":\"hello\"}"), 404);
        expect(b.delete("/api/companion/conversations/" + conv), 404);
        assertThat(body(expect(b.get("/api/companion/conversations"), 200))).doesNotContain(conv);

        // ---- Resources
        expect(b.get("/api/resources/" + resource), 404);
        expect(b.putJson("/api/resources/" + resource, "{\"resourceType\":\"WEBSITE\",\"title\":\"x\",\"url\":\"https://example.org\"}"), 404);
        expect(b.delete("/api/resources/" + resource), 404);
        expect(b.postJson("/api/resources/" + resource + "/feedback", "{\"helpful\":true}"), 404);
        assertThat(body(expect(b.get("/api/resources"), 200))).doesNotContain(resource);
        assertThat(body(expect(b.get("/api/resources/recommendations?conceptId=" + loops), 200))).doesNotContain("A's private link");

        // ---- Gap checks
        expect(b.get("/api/gaps/" + gap), 404);
        expect(b.postJson("/api/gaps/" + gap + "/answer", "{}"), 404);

        // ---- Mastery: B sees only B's own state for the same shared concept, and cannot open A's goal map.
        assertThat(read(expect(b.get("/api/concepts/" + loops), 200), "$.mastery.state")).isEqualTo("NOT_STARTED");
        expect(b.get("/api/knowledge-map?domain=SKILL&goalId=" + goal), 404);
        assertThat(read(expect(b.get("/api/progress?domain=SKILL"), 200), "$.accuracyByType.length()")).isEqualTo("0");
        assertThat(body(expect(b.get("/api/dashboard"), 200))).doesNotContain("A's secret goal");

        // ---- Export: B's zip holds nothing of A's.
        String export = new String(expect(b.get("/api/me/export"), 200).getResponse().getContentAsByteArray(), java.nio.charset.StandardCharsets.ISO_8859_1);
        assertThat(export).doesNotContain(goal).doesNotContain(resource).doesNotContain(doc);

        // ---- Nothing of A's was changed by B's attempts.
        assertThat(read(expect(a.get("/api/skills/goals/" + goal), 200), "$.title")).isEqualTo("A's secret goal");
        assertThat(read(expect(a.get("/api/resources/" + resource), 200), "$.title")).isEqualTo("A's private link");
        expect(a.get("/api/academic/documents/" + doc), 200);
        expect(a.get("/api/companion/conversations/" + conv + "/messages"), 200);
        assertThat(read(expect(a.get("/api/concepts/" + loops), 200), "$.mastery.state")).isEqualTo(aState);
    }
}
