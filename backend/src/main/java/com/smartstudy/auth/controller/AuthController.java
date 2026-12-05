package com.smartstudy.auth.controller;

import com.smartstudy.auth.dto.CsrfResponse;
import com.smartstudy.auth.dto.LoginRequest;
import com.smartstudy.auth.dto.RegisterRequest;
import com.smartstudy.auth.dto.UserResponse;
import com.smartstudy.auth.service.AuthService;
import com.smartstudy.auth.service.SessionLoginHelper;
import com.smartstudy.common.security.AppUserPrincipal;
import com.smartstudy.common.security.CurrentUser;
import com.smartstudy.user.model.User;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** JSON endpoints for signing up, signing in and out. */
@RestController
@RequestMapping("/api/auth")
@Tag(name = "Auth", description = "Registration, login, logout, current user, CSRF token")
public class AuthController {

    private final AuthService authService;
    private final SessionLoginHelper sessions;
    private final CurrentUser currentUser;

    public AuthController(AuthService authService, SessionLoginHelper sessions, CurrentUser currentUser) {
        this.authService = authService;
        this.sessions = sessions;
        this.currentUser = currentUser;
    }

    @GetMapping("/csrf")
    @Operation(summary = "Get a CSRF token (also sets the XSRF-TOKEN cookie). Call once before the first POST.")
    public CsrfResponse csrf(CsrfToken token) {
        return new CsrfResponse(token.getHeaderName(), token.getToken());
    }

    @PostMapping("/register")
    @Operation(summary = "Create a student account and sign in")
    public ResponseEntity<UserResponse> register(@Valid @RequestBody RegisterRequest body,
                                                 HttpServletRequest request, HttpServletResponse response) {
        User user = authService.register(body);
        AppUserPrincipal principal = AppUserPrincipal.from(user);
        principal.eraseCredentials();
        Authentication auth = UsernamePasswordAuthenticationToken.authenticated(principal, null,
                principal.getAuthorities());
        sessions.startSession(auth, false, request, response);
        authService.recordLogin(user.id());
        return ResponseEntity.status(HttpStatus.CREATED).body(UserResponse.from(user));
    }

    @PostMapping("/login")
    @Operation(summary = "Sign in with email and password")
    public UserResponse login(@Valid @RequestBody LoginRequest body, HttpServletRequest request,
                              HttpServletResponse response) {
        Authentication auth = authService.authenticate(body, clientIp(request));
        sessions.startSession(auth, body.rememberMe(), request, response);
        AppUserPrincipal principal = (AppUserPrincipal) auth.getPrincipal();
        authService.recordLogin(principal.getId());
        return authService.me(principal.getId());
    }

    @PostMapping("/logout")
    @Operation(summary = "Sign out (ends the session)")
    public ResponseEntity<Void> logout(HttpServletRequest request) {
        sessions.endSession(request);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    @Operation(summary = "The signed-in user")
    public UserResponse me() {
        return authService.me(currentUser.id());
    }

    /**
     * The client address used for rate limiting. Behind a reverse proxy, configure
     * {@code server.forward-headers-strategy=native} so this is the real client IP.
     */
    private static String clientIp(HttpServletRequest request) {
        return request.getRemoteAddr();
    }
}
