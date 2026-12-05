package com.smartstudy.common.security;

import com.smartstudy.common.exception.ValidationException;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/**
 * Password rules: at least 8 characters, not one of the most common passwords (bundled list),
 * and not the same as the email address.
 */
@Component
public class PasswordPolicy {

    public static final int MIN_LENGTH = 8;
    public static final int MAX_LENGTH = 128;

    private final Set<String> commonPasswords;

    public PasswordPolicy() {
        ClassPathResource resource = new ClassPathResource("security/common-passwords.txt");
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(resource.getInputStream(),
                StandardCharsets.UTF_8))) {
            commonPasswords = reader.lines().map(String::trim).filter(l -> !l.isEmpty() && !l.startsWith("#"))
                    .map(l -> l.toLowerCase(Locale.ROOT)).collect(Collectors.toUnmodifiableSet());
        } catch (IOException e) {
            throw new UncheckedIOException("Could not load common password list", e);
        }
    }

    /** Throws a field-level {@link ValidationException} (field "password") if the password is not acceptable. */
    public void check(String password, String email) {
        if (password == null || password.length() < MIN_LENGTH) {
            throw ValidationException.forField("password", "Password must be at least 8 characters.");
        }
        if (password.length() > MAX_LENGTH) {
            throw ValidationException.forField("password", "Password can be at most 128 characters.");
        }
        String lower = password.toLowerCase(Locale.ROOT);
        if (commonPasswords.contains(lower)) {
            throw ValidationException.forField("password",
                    "That password is too common and easy to guess. Try a short phrase of a few words.");
        }
        if (email != null) {
            String e = email.toLowerCase(Locale.ROOT);
            String localPart = e.contains("@") ? e.substring(0, e.indexOf('@')) : e;
            if (lower.equals(e) || lower.equals(localPart)) {
                throw ValidationException.forField("password", "Your password must not be your email address.");
            }
        }
    }

    int commonPasswordCount() {
        return commonPasswords.size();
    }
}
