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
        assertThat(body).contains("PostgreSQL 16").contains("companion settings").contains("poolTotal");
    }

    @Test
    void comingLaterListIsAvailableAndNonEmpty() throws Exception {
        ApiClient client = new ApiClient(mvc);
        client.registerNewStudent("S");
        String body = client.get("/api/system/coming-later").getResponse().getContentAsString();
        assertThat(body).contains("Photo answer upload").contains("Voice conversations");
    }
}
