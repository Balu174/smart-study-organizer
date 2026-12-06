package com.smartstudy.ai;

import static com.smartstudy.support.TestData.body;
import static com.smartstudy.support.TestData.expect;
import static com.smartstudy.support.TestData.read;
import static org.assertj.core.api.Assertions.assertThat;

import com.smartstudy.support.ApiClient;
import com.smartstudy.support.IntegrationTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

/** With AI_PROVIDER=none the app still works and says so honestly — nothing is faked. */
class NoAiIntegrationTest extends IntegrationTestBase {

    @Autowired MockMvc mvc;
    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;

    @Test
    void companionPanelHasATemplateGreetingLinksAndAnHonestNotice() throws Exception {
        ApiClient c = new ApiClient(mvc);
        c.registerNewStudent("Learner");
        var overview = expect(c.get("/api/companion/overview"), 200);
        assertThat(read(overview, "$.aiAvailable")).isEqualTo("false");
        assertThat(read(overview, "$.notice")).contains("AI tutor isn't set up yet");
        assertThat(read(overview, "$.greeting")).contains("Nova");
        assertThat(body(overview)).contains("/app/college/exams");
        String conv = read(expect(c.postJson("/api/companion/conversations", "{}"), 201), "$.id");
        assertThat(read(expect(c.postJson("/api/companion/conversations/" + conv + "/messages?stream=false", "{\"content\":\"hi\"}"), 503), "$.code"))
                .isEqualTo("AI_NOT_CONFIGURED");
        assertThat(read(expect(c.postJson("/api/companion/conversations/" + conv + "/messages", "{\"content\":\"hi\"}"), 503), "$.code"))
                .isEqualTo("AI_NOT_CONFIGURED");
        assertThat(body(expect(c.get("/api/companion/conversations/" + conv + "/messages"), 200))).isEqualTo("[]");
    }

    @Test
    void everyAiEntryPointAnswersNotConfiguredWithoutInventingAnything() throws Exception {
        ApiClient c = new ApiClient(mvc);
        c.registerNewStudent("Learner");
        String goal = read(expect(c.postJson("/api/skills/goals", "{\"title\":\"Excel\",\"currentLevel\":\"NONE\",\"weeklyMinutes\":120}"), 201), "$.id");
        assertThat(read(expect(c.postJson("/api/skills/goals/" + goal + "/roadmap/ai-proposal", ""), 503), "$.code")).isEqualTo("AI_NOT_CONFIGURED");
        assertThat(read(expect(c.postJson("/api/skills/goals/" + goal + "/roadmap", "{\"mode\":\"AI\"}"), 503), "$.code")).isEqualTo("AI_NOT_CONFIGURED");
        assertThat(read(expect(c.get("/api/system/status"), 200), "$.ai.status")).isEqualTo("NOT_CONFIGURED");
    }

    @Test
    void withoutAiThereIsNoPretendLessonButCuratedLessonsAndPracticeStillWork() throws Exception {
        ApiClient c = new ApiClient(mvc);
        c.registerNewStudent("Learner");
        String noLessonConcept = jdbc.queryForObject("SELECT id FROM concepts WHERE stable_key = 'py-dictionaries'", String.class);
        var r = expect(c.get("/api/studio/concepts/" + noLessonConcept + "/lesson"), 200);
        assertThat(read(r, "$.status")).isEqualTo("AI_SETUP_NEEDED");
        assertThat(read(r, "$.message")).contains("AI lessons need setup");
        assertThat(body(r)).doesNotContain("\"blocks\"");
        assertThat(read(r, "$.hasPractice")).isIn("true", null);
        // the curated lesson and practice for a concept work with no AI at all
        String py = jdbc.queryForObject("SELECT id FROM concepts WHERE stable_key = 'py-loops'", String.class);
        assertThat(read(expect(c.get("/api/studio/concepts/" + py + "/lesson"), 200), "$.status")).isEqualTo("READY");
        var s = expect(c.postJson("/api/practice/sessions", "{\"type\":\"PRACTICE\",\"conceptId\":\"" + noLessonConcept + "\",\"count\":3}"), 201);
        assertThat(read(s, "$.aiFeedbackAvailable")).isEqualTo("false");
        String sid = read(s, "$.id");
        String q = read(s, "$.questions[0].id");
        assertThat(read(expect(c.postJson("/api/practice/sessions/" + sid + "/questions/" + q + "/explain-mistake", "{}"), 409), "$.code")).isEqualTo("NOT_ANSWERED");
        // variants need AI
        String lesson = jdbc.queryForObject("SELECT id FROM lessons WHERE concept_id = ?::uuid LIMIT 1", String.class, py);
        assertThat(read(expect(c.postJson("/api/studio/lessons/" + lesson + "/variant", "{\"control\":\"SIMPLER\"}"), 503), "$.code")).isEqualTo("AI_NOT_CONFIGURED");
    }
}
