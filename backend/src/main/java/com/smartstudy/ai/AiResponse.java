package com.smartstudy.ai;

/** A finished model answer with token counts (used for budgets and the usage log). */
public record AiResponse(String text, int inputTokens, int outputTokens, String model) {}
