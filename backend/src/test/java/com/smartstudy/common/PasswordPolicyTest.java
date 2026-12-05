package com.smartstudy.common;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.smartstudy.common.exception.ValidationException;
import com.smartstudy.common.security.PasswordPolicy;
import org.junit.jupiter.api.Test;

class PasswordPolicyTest {

    private final PasswordPolicy policy = new PasswordPolicy();

    @Test
    void acceptsAReasonablePassphrase() {
        assertThatCode(() -> policy.check("blue river morning", "asha@example.com")).doesNotThrowAnyException();
    }

    @Test
    void rejectsShortPasswords() {
        assertThatThrownBy(() -> policy.check("abc123", "a@b.com")).isInstanceOf(ValidationException.class)
                .hasMessageContaining("at least 8");
    }

    @Test
    void rejectsCommonPasswordsCaseInsensitively() {
        assertThatThrownBy(() -> policy.check("PassWord123", "a@b.com")).hasMessageContaining("too common");
        assertThatThrownBy(() -> policy.check("qwerty@123", "a@b.com")).hasMessageContaining("too common");
    }

    @Test
    void rejectsEmailOrItsLocalPart() {
        assertThatThrownBy(() -> policy.check("asha.kumar@example.com", "asha.kumar@example.com"))
                .hasMessageContaining("email");
        assertThatThrownBy(() -> policy.check("asha.kumar", "asha.kumar@example.com")).hasMessageContaining("email");
    }
}
