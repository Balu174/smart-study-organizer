package com.smartstudy.studio;

import java.util.List;
import java.util.Map;

/**
 * Strategy per subject category: what a good lesson looks like, which visuals and question types fit.
 * The text is given to the AI as the lesson template; the lists decide which block kinds are preferred.
 */
public record TeachingStrategy(String category, String guidance, List<String> visuals, List<String> questionTypes) {

    private static final Map<String, TeachingStrategy> ALL = Map.of(
            "PROGRAMMING", new TeachingStrategy("PROGRAMMING",
                    "Use short, correct code examples (put code in fenced blocks inside markdown). Include a trace table or step-by-step trace of what the computer does, a common bug to debug, and a small TRY_IT exercise.",
                    List.of("MERMAID", "TABLE"), List.of("MCQ", "FILL_BLANK", "TRUE_FALSE")),
            "MATHEMATICS", new TeachingStrategy("MATHEMATICS",
                    "Teach through step-by-step derivations and worked solutions. Write formulas with KaTeX ($...$ inline, $$...$$ display). Prefer numerical questions with a tolerance.",
                    List.of("TABLE", "MERMAID"), List.of("NUMERICAL", "MCQ", "FILL_BLANK")),
            "PHYSICS", new TeachingStrategy("PHYSICS",
                    "Build intuition for the formula first, then use it. Always state units. Use a diagram (Mermaid or a described figure) and numerical questions with units.",
                    List.of("MERMAID", "TABLE"), List.of("NUMERICAL", "MCQ", "TRUE_FALSE")),
            "ACCOUNTING", new TeachingStrategy("ACCOUNTING",
                    "Teach by transaction analysis: which accounts change, which side (debit or credit) and why. Use a LEDGER or TABLE visual (T-account style) and a worked journal-entry or calculation example. Use exact figures.",
                    List.of("LEDGER", "TABLE"), List.of("NUMERICAL", "MCQ", "TRUE_FALSE")),
            "BUSINESS_THEORY", new TeachingStrategy("BUSINESS_THEORY",
                    "Use a short real-world scenario or case, a concept-comparison table, and a note on how to structure a written answer (introduction, points, example, conclusion).",
                    List.of("TABLE", "MERMAID"), List.of("MCQ", "TRUE_FALSE", "FILL_BLANK")),
            "BIOLOGY", new TeachingStrategy("BIOLOGY",
                    "Describe labelled structures in words and show processes as a Mermaid flowchart. Use sequences of steps.",
                    List.of("MERMAID", "TABLE"), List.of("MCQ", "TRUE_FALSE", "FILL_BLANK")),
            "GENERAL", new TeachingStrategy("GENERAL",
                    "Use a balanced mix: a clear explanation, one worked example, one visual if it helps, and a check question.",
                    List.of("MERMAID", "TABLE"), List.of("MCQ", "TRUE_FALSE", "FILL_BLANK")));

    /** Economics, language and any unknown category use the balanced default. */
    public static TeachingStrategy forCategory(String category) {
        return ALL.getOrDefault(category == null ? "GENERAL" : category, ALL.get("GENERAL"));
    }
}
