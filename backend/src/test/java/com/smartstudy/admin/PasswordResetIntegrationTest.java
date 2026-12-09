package com.smartstudy.admin;

import static com.smartstudy.support.TestData.expect;
import static com.smartstudy.support.TestData.read;
import static org.assertj.core.api.Assertions.assertThat;

import com.smartstudy.support.ApiClient;
import com.smartstudy.support.IntegrationTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** R-05: admin-assisted password reset (there is no e-mail sending). Added in Phase 7 after the dead-path review. */
class PasswordResetIntegrationTest extends IntegrationTestBase {

    static final String TEMP = "orange kite sunday";
    static final String MINE = "quiet harbour lamp";

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;

    ApiClient admin() throws Exception {
        ApiClient a = new ApiClient(mvc);
        String email = a.registerNewStudent("Admin");
        jdbc.update("UPDATE users SET role = 'ADMIN' WHERE email = ?", email);
        a.login(email, ApiClient.PASSWORD, false);
        return a;
    }

    String resetJson(String email, String temp) {
        return "{\"email\":\"" + email + "\",\"temporaryPassword\":\"" + temp + "\"}";
    }

    @Test
    void adminSetsATemporaryPasswordAndTheStudentMustReplaceIt() throws Exception {
        ApiClient admin = admin();
        ApiClient student = new ApiClient(mvc);
        String email = student.registerNewStudent("Forgetful");
        expect(student.get("/api/auth/me"), 200);

        // Students cannot use it.
        expect(student.postJson("/api/admin/users/password-reset", resetJson(email, TEMP)), 403);
        // Validation: weak password, unknown account, own account.
        MvcResult weak = expect(admin.postJson("/api/admin/users/password-reset", resetJson(email, "password")), 400);
        assertThat(read(weak, "$.errors[0].field")).isEqualTo("temporaryPassword");
        expect(admin.postJson("/api/admin/users/password-reset", resetJson("nobody-" + System.nanoTime() + "@example.com", TEMP)), 404);
        String adminEmail = read(expect(admin.get("/api/auth/me"), 200), "$.email");
        MvcResult own = expect(admin.postJson("/api/admin/users/password-reset", resetJson(adminEmail, TEMP)), 400);
        assertThat(read(own, "$.errors[0].field")).isEqualTo("email");

        expect(admin.postJson("/api/admin/users/password-reset", resetJson(email.toUpperCase(), TEMP)), 204);
        // The student's open session was ended; the old password no longer works.
        expect(student.get("/api/auth/me"), 401);
        expect(student.login(email, ApiClient.PASSWORD, false), 401);

        expect(student.login(email, TEMP, false), 200);
        assertThat(read(expect(student.get("/api/auth/me"), 200), "$.mustChangePassword")).isEqualTo("true");
        expect(student.postJson("/api/me/password", "{\"currentPassword\":\"" + TEMP + "\",\"newPassword\":\"" + MINE + "\"}"), 204);
        assertThat(read(expect(student.get("/api/auth/me"), 200), "$.mustChangePassword")).isEqualTo("false");

        // The audit row names the account but never the password.
        String details = jdbc.queryForObject("""
                SELECT details::text FROM audit_log WHERE action = 'PASSWORD_RESET'
                AND target_id = (SELECT id FROM users WHERE email = ?)""", String.class, email);
        assertThat(details).doesNotContain(TEMP);
    }
}
