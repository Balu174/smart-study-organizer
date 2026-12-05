package com.smartstudy.system;

import static org.assertj.core.api.Assertions.assertThat;

import com.smartstudy.support.ApiClient;
import com.smartstudy.support.IntegrationTestBase;
import com.smartstudy.user.model.Role;
import com.smartstudy.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

class SystemStatusIntegrationTest extends IntegrationTestBase {

    @Autowired
    MockMvc mvc;

    @Autowired
    UserRepository users;

    @Test
    void studentSeesHonestSummaryWithoutTechnicalDetails() throws Exception {
        ApiClient client = new ApiClient(mvc);
        client.registerNewStudent("S");
        String body = client.get("/api/system/status").getResponse().getContentAsString();
        assertThat(body).contains("\"database\":{\"status\":\"UP\"}")
                .contains("\"ai\":{\"status\":\"NOT_CONFIGURED\"}")
                .contains("\"storage\":{\"status\":\"WRITABLE\"}")
                .doesNotContain("PostgreSQL").doesNotContain("details");
    }

    @Test
    void adminSeesVersionMigrationAndPool() throws Exception {
        ApiClient client = new ApiClient(mvc);
        String email = client.registerNewStudent("Admin");
        users.updateRole(users.findByEmail(email).orElseThrow().id(), Role.ADMIN);
        client.forgetSession();
        client.login(email, ApiClient.PASSWORD, false);
        String body = client.get("/api/system/status").getResponse().getContentAsString();
        assertThat(body).contains("PostgreSQL 16").contains("poolTotal").contains(latestMigrationDescription());
    }

    /** The newest migration file, e.g. "V5__questions_roadmaps_projects.sql" -> "5 - questions roadmaps projects". */
    private static String latestMigrationDescription() throws java.io.IOException {
        try (var files = java.nio.file.Files.list(java.nio.file.Path.of("src/main/resources/db/migration"))) {
            String name = files.map(f -> f.getFileName().toString())
                    .filter(n -> n.matches("V\\d+__.*\\.sql"))
                    .max(java.util.Comparator.comparingInt(n -> Integer.parseInt(n.substring(1, n.indexOf("__")))))
                    .orElseThrow();
            return name.substring(1, name.indexOf("__")) + " - "
                    + name.substring(name.indexOf("__") + 2, name.length() - 4).replace('_', ' ');
        }
    }

    @Test
    void comingLaterListIsAvailableAndNonEmpty() throws Exception {
        ApiClient client = new ApiClient(mvc);
        client.registerNewStudent("S");
        String body = client.get("/api/system/coming-later").getResponse().getContentAsString();
        assertThat(body).contains("Photo answer upload").contains("Voice conversations");
    }
}
