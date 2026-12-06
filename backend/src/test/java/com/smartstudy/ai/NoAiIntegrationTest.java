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
        assertThat(read(expect(c.postJson("/api/skills/goals/" + goal + "/roadmap", "{\"mode\":\"AI\"}"), 400), "$.code")).isEqualTo("VALIDATION_FAILED");
        assertThat(read(expect(c.get("/api/system/status"), 200), "$.ai.status")).isEqualTo("NOT_CONFIGURED");
    }
}
