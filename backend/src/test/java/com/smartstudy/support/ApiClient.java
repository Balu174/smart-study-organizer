package com.smartstudy.support;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import jakarta.servlet.http.Cookie;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/**
 * Small test helper that behaves like a browser: it keeps the SESSION cookie between requests,
 * so tests go through the real login flow and the real database-backed session.
 */
public class ApiClient {

    public static final String PASSWORD = "blue river morning";

    private final MockMvc mvc;
    private Cookie session;

    public ApiClient(MockMvc mvc) {
        this.mvc = mvc;
    }

    /** Registers a brand-new student with a unique email and keeps the session. Returns the email. */
    public String registerNewStudent(String name) throws Exception {
        String email = "student-" + UUID.randomUUID() + "@example.com";
        MvcResult r = mvc.perform(post("/api/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email":"%s","password":"%s","displayName":"%s","timezone":"Asia/Kolkata",
                         "ageConfirmed18Plus":true,"acceptPrivacyNotice":true}""".formatted(email, PASSWORD, name)))
                .andReturn();
        if (r.getResponse().getStatus() != 201) {
            throw new IllegalStateException("Registration failed: " + r.getResponse().getContentAsString());
        }
        remember(r);
        return email;
    }

    public MvcResult login(String email, String password, boolean rememberMe) throws Exception {
        MvcResult r = mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email":"%s","password":"%s","rememberMe":%s}""".formatted(email, password, rememberMe)))
                .andReturn();
        remember(r);
        return r;
    }

    public MockHttpServletRequestBuilder withSession(MockHttpServletRequestBuilder builder) {
        return session == null ? builder : builder.cookie(session);
    }

    public MvcResult get(String url) throws Exception {
        return mvc.perform(withSession(MockMvcRequestBuilders.get(url)))
                .andReturn();
    }

    public MvcResult postJson(String url, String json) throws Exception {
        MvcResult r = mvc.perform(withSession(post(url)).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(json)).andReturn();
        remember(r);
        return r;
    }

    public MvcResult putJson(String url, String json) throws Exception {
        return mvc.perform(withSession(MockMvcRequestBuilders.put(url))
                .with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json)).andReturn();
    }

    /** PUT with an {@code If-Match} version header (optimistic locking). */
    public MvcResult putJson(String url, String json, int ifMatchVersion) throws Exception {
        return mvc.perform(withSession(MockMvcRequestBuilders.put(url)).header("If-Match", ifMatchVersion)
                .with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json)).andReturn();
    }

    /** POST without a body but with an {@code If-Match} version header. */
    public MvcResult withHeaderPost(String url, int ifMatchVersion) throws Exception {
        return mvc.perform(withSession(post(url)).header("If-Match", ifMatchVersion).with(csrf())).andReturn();
    }

    public MvcResult patchJson(String url, String json) throws Exception {
        return mvc.perform(withSession(MockMvcRequestBuilders.patch(url))
                .with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json)).andReturn();
    }

    public MvcResult delete(String url) throws Exception {
        return mvc.perform(withSession(MockMvcRequestBuilders.delete(url)).with(csrf())).andReturn();
    }

    /** Multipart upload of one file plus form fields (name, value, name, value…). */
    public MvcResult upload(String url, String filename, byte[] content, String... fields) throws Exception {
        var b = MockMvcRequestBuilders.multipart(url)
                .file(new org.springframework.mock.web.MockMultipartFile("file", filename, "application/octet-stream", content));
        for (int i = 0; i + 1 < fields.length; i += 2) {
            b.param(fields[i], fields[i + 1]);
        }
        if (session != null) {
            b.cookie(session);
        }
        return mvc.perform(b.with(csrf())).andReturn();
    }

    public Cookie sessionCookie() {
        return session;
    }

    public void forgetSession() {
        session = null;
    }

    private void remember(MvcResult r) {
        Cookie c = r.getResponse().getCookie("SESSION");
        if (c != null) {
            session = c.getMaxAge() == 0 ? null : c;
        }
    }
}
