package com.smartstudy.common.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.smartstudy.common.config.AppProperties;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.cors.CorsConfiguration;

/** CORS exists only for split deployments (APP_CORS_ORIGINS); found in the Phase 7 review: If-Match must be allowed. */
class CorsConfigTest {

    static AppProperties props(String origins) {
        return new AppProperties("http://localhost:5173", origins, null, null, false, null, "./storage", 20, 30, "v1", null);
    }

    @Test
    void noOriginsMeansNoCors() {
        CorsConfiguration c = ((org.springframework.web.cors.UrlBasedCorsConfigurationSource) new SecurityConfig().corsConfigurationSource(props(""))).getCorsConfiguration(new MockHttpServletRequest("GET", "/api/dashboard"));
        assertThat(c).isNull();
    }

    @Test
    void splitDeploymentAllowsTheHeadersTheClientSends() {
        MockHttpServletRequest req = new MockHttpServletRequest("PUT", "/api/academic/exams/1");
        req.setRequestURI("/api/academic/exams/1");
        CorsConfiguration c = ((org.springframework.web.cors.UrlBasedCorsConfigurationSource) new SecurityConfig().corsConfigurationSource(props("https://app.example.org, https://www.example.org"))).getCorsConfiguration(req);
        assertThat(c).isNotNull();
        assertThat(c.getAllowedOrigins()).containsExactly("https://app.example.org", "https://www.example.org");
        assertThat(c.getAllowedHeaders()).contains("Content-Type", "X-XSRF-TOKEN", "If-Match");
        assertThat(c.getAllowCredentials()).isTrue();
        assertThat(c.checkOrigin("https://evil.example.com")).isNull();
    }
}
