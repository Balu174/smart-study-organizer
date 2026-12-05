package com.smartstudy.common.exception;

import org.springframework.http.HttpStatus;

/** The daily AI token budget (per user or global) is used up. */
public class AiBudgetExceededException extends AppException {
    public AiBudgetExceededException() {
        super(HttpStatus.TOO_MANY_REQUESTS, "AI_BUDGET_EXCEEDED",
                "You've used today's AI allowance. It resets tomorrow; lessons, practice and plans still work.");
    }
}
