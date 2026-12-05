package com.smartstudy.auth.service;

import com.smartstudy.common.config.AppProperties;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.time.Duration;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.stereotype.Component;

/**
 * Starts and ends the server-side session after a successful login/registration.
 *
 * <p>On login we change the session id (protection against "session fixation": an attacker cannot
 * plant a session id before you log in and reuse it afterwards) and store the security context in
 * the session, which Spring Session saves in PostgreSQL.
 */
@Component
public class SessionLoginHelper {

    private final SecurityContextRepository contextRepository;
    private final AppProperties props;
    private final SecurityContextHolderStrategy holder = SecurityContextHolder.getContextHolderStrategy();

    public SessionLoginHelper(SecurityContextRepository contextRepository, AppProperties props) {
        this.contextRepository = contextRepository;
        this.props = props;
    }

    public void startSession(Authentication auth, boolean rememberMe, HttpServletRequest request,
                             HttpServletResponse response) {
        HttpSession existing = request.getSession(false);
        if (existing != null) {
            request.changeSessionId();
        }
        SecurityContext context = holder.createEmptyContext();
        context.setAuthentication(auth);
        holder.setContext(context);
        contextRepository.saveContext(context, request, response);
        HttpSession session = request.getSession(true);
        if (rememberMe) {
            session.setMaxInactiveInterval((int) Duration.ofDays(props.rememberMeDays()).toSeconds());
        }
    }

    public void endSession(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        holder.clearContext();
    }
}
