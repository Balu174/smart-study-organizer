package com.smartstudy.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.smartstudy.support.ApiClient;
import com.smartstudy.support.IntegrationTestBase;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** End-to-end auth tests through MockMvc, Spring Security, JDBC and a real PostgreSQL database. */
class AuthIntegrationTest extends IntegrationTestBase {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    ApiClient client;

    @BeforeEach
    void setUp() {
        client = new ApiClient(mvc);
    }

    @Test
    void registerThenMeThenLogoutThenLoginAgain() throws Exception {
        String email = client.registerNewStudent("Asha");

        MvcResult me = client.get("/api/auth/me");
        assertThat(me.getResponse().getStatus()).isEqualTo(200);
        assertThat(me.getResponse().getContentAsString()).contains(email).doesNotContain("password");

        MvcResult logout = client.postJson("/api/auth/logout", "");
        assertThat(logout.getResponse().getStatus()).isEqualTo(204);
        assertThat(client.get("/api/auth/me").getResponse().getStatus()).isEqualTo(401);

        MvcResult login = client.login(email.toUpperCase(), ApiClient.PASSWORD, false);
        assertThat(login.getResponse().getStatus()).isEqualTo(200);
        assertThat(client.get("/api/auth/me").getResponse().getStatus()).isEqualTo(200);
    }

    @Test
    void sessionIsStoredInPostgresAndRememberMeExtendsIt() throws Exception {
        String email = client.registerNewStudent("Ravi");
        Integer defaultTtl = jdbc.queryForObject(
                "SELECT max(max_inactive_interval) FROM spring_session WHERE principal_name = ?", Integer.class, email);
        assertThat(defaultTtl).isEqualTo(8 * 3600);

        client.forgetSession();
        client.login(email, ApiClient.PASSWORD, true);
        Integer rememberTtl = jdbc.queryForObject(
                "SELECT max(max_inactive_interval) FROM spring_session WHERE principal_name = ?", Integer.class, email);
        assertThat(rememberTtl).isEqualTo(30 * 24 * 3600);
    }

    @Test
    void loginChangesTheSessionId() throws Exception {
        String email = client.registerNewStudent("Meera");
        String before = client.sessionCookie().getValue();
        client.login(email, ApiClient.PASSWORD, false);
        assertThat(client.sessionCookie().getValue()).isNotEqualTo(before);
    }

    @Test
    void duplicateEmailGivesFriendly409() throws Exception {
        String email = client.registerNewStudent("Kiran");
        mvc.perform(post("/api/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("""
                        {"email":"%s","password":"another good phrase","displayName":"K",
                         "ageConfirmed18Plus":true,"acceptPrivacyNotice":true}""".formatted(email.toUpperCase())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_TAKEN"));
    }

    @Test
    void invalidRegistrationReturnsFieldErrors() throws Exception {
        mvc.perform(post("/api/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("""
                        {"email":"not-an-email","password":"short","displayName":"",
                         "ageConfirmed18Plus":false,"acceptPrivacyNotice":false}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors.length()").value(5))
                .andExpect(jsonPath("$.errors[?(@.field == 'ageConfirmed18Plus')]").exists());
    }

    @Test
    void commonPasswordAndEmailAsPasswordAreRejected() throws Exception {
        mvc.perform(post("/api/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("""
                        {"email":"x-%s@example.com","password":"password123","displayName":"X",
                         "ageConfirmed18Plus":true,"acceptPrivacyNotice":true}""".formatted(UUID.randomUUID())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("password"));
        String email = "same-" + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
        mvc.perform(post("/api/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("""
                        {"email":"%s","password":"%s","displayName":"X",
                         "ageConfirmed18Plus":true,"acceptPrivacyNotice":true}""".formatted(email, email)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Your password must not be your email address."));
    }

    @Test
    void wrongPasswordGives401AndSixthAttemptIsRateLimited() throws Exception {
        String email = client.registerNewStudent("Sam");
        client.forgetSession();
        for (int i = 0; i < 5; i++) {
            MvcResult r = client.login(email, "wrong password here", false);
            assertThat(r.getResponse().getStatus()).isEqualTo(401);
            assertThat(r.getResponse().getContentAsString()).contains("LOGIN_FAILED");
        }
        MvcResult blocked = client.login(email, ApiClient.PASSWORD, false);
        assertThat(blocked.getResponse().getStatus()).isEqualTo(429);
        assertThat(blocked.getResponse().getContentAsString()).contains("LOGIN_RATE_LIMITED");
    }

    @Test
    void stateChangingRequestWithoutCsrfTokenIsRejected() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"a@b.com\",\"password\":\"whatever123\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("CSRF_INVALID"));
    }

    /**
     * Note: inside MockMvc, spring-security-test wraps the CSRF repository with a test version, so the header
     * name differs here. The real header name (X-XSRF-TOKEN) is checked by the Playwright e2e tests and the
     * README smoke test against the running app.
     */
    @Test
    void csrfEndpointReturnsAToken() throws Exception {
        mvc.perform(get("/api/auth/csrf"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.headerName").isNotEmpty())
                .andExpect(jsonPath("$.token").isNotEmpty());
    }

    @Test
    void registrationCreatesDefaultPreferencesAndCompanion() throws Exception {
        String email = client.registerNewStudent("Nila");
        Integer prefs = jdbc.queryForObject("""
                SELECT count(*) FROM user_preferences p JOIN users u ON u.id = p.user_id WHERE u.email = ?""",
                Integer.class, email);
        String name = jdbc.queryForObject("""
                SELECT assistant_name FROM companion_settings c JOIN users u ON u.id = c.user_id WHERE u.email = ?""",
                String.class, email);
        assertThat(prefs).isEqualTo(1);
        assertThat(name).isEqualTo("Nova");
    }
}
