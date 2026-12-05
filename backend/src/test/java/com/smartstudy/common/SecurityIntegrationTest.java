package com.smartstudy.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.smartstudy.support.ApiClient;
import com.smartstudy.support.IntegrationTestBase;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

/** Access rules and security headers. */
class SecurityIntegrationTest extends IntegrationTestBase {

    @Autowired
    MockMvc mvc;

    @ParameterizedTest
    @ValueSource(strings = {"/api/auth/me", "/api/me/profile", "/api/me/preferences", "/api/dashboard",
            "/api/system/status", "/api/companion/settings", "/api/system/coming-later"})
    void protectedApisReturn401JsonWhenSignedOut(String url) throws Exception {
        mvc.perform(get(url))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    void adminApisReturn403ForStudents() throws Exception {
        ApiClient student = new ApiClient(mvc);
        student.registerNewStudent("Student");
        assertThat(student.get("/api/admin/stats").getResponse().getStatus()).isEqualTo(403);
    }

    @Test
    void healthIsPublicButHidesDetailsFromAnonymousVisitors() throws Exception {
        // Overall status only: disk paths and database details are for admins (see /api/system/status).
        mvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components").doesNotExist());
    }

    @Test
    void securityHeadersArePresent() throws Exception {
        mvc.perform(get("/api/auth/csrf"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("Referrer-Policy", "strict-origin-when-cross-origin"))
                .andExpect(header().string("Content-Security-Policy",
                        org.hamcrest.Matchers.containsString("frame-ancestors 'none'")))
                .andExpect(header().exists("X-Request-Id"));
    }
}
