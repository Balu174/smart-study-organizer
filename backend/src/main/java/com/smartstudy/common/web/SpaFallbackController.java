package com.smartstudy.common.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * In the single-jar production build the React app is served from {@code static/}. When the browser
 * asks for a client-side route such as {@code /app/college}, there is no file with that name, so we
 * forward to {@code index.html} and let React Router show the right page. API paths are never matched.
 */
@Controller
public class SpaFallbackController {

    @GetMapping({"/app", "/app/{*path}", "/admin", "/admin/{*path}", "/login", "/register", "/privacy"})
    public String forwardToIndex() {
        return "forward:/index.html";
    }
}
