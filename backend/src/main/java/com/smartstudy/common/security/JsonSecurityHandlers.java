package com.smartstudy.common.security;

import com.smartstudy.common.exception.ProblemFactory;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * Makes Spring Security answer API calls with JSON ProblemDetails (401 / 403) instead of redirecting
 * to an HTML login page. A single-page app needs data, not redirects.
 */
@Component
public class JsonSecurityHandlers {

    private final JsonMapper mapper;

    public JsonSecurityHandlers(JsonMapper mapper) {
        this.mapper = mapper;
    }

    public AuthenticationEntryPoint authenticationEntryPoint() {
        return (request, response, ex) -> write(response, ProblemFactory.create(HttpStatus.UNAUTHORIZED,
                "UNAUTHENTICATED", "Please sign in", "Please sign in to continue."));
    }

    public AccessDeniedHandler accessDeniedHandler() {
        return (request, response, ex) -> {
            ProblemDetail problem = ex instanceof CsrfException
                    ? ProblemFactory.create(HttpStatus.FORBIDDEN, "CSRF_INVALID", "Please refresh",
                            "Your security token expired. Refresh the page and try again.")
                    : ProblemFactory.create(HttpStatus.FORBIDDEN, "FORBIDDEN", "Not allowed",
                            "You don't have permission to do this.");
            write(response, problem);
        };
    }

    private void write(HttpServletResponse response, ProblemDetail problem) throws IOException {
        response.setStatus(problem.getStatus());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        mapper.writeValue(response.getOutputStream(), problem);
    }
}
