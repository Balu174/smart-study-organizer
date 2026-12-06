package com.smartstudy.studio;

import java.util.List;
import java.util.UUID;

/** A concept (academic topic or skill concept) the requesting student is allowed to see, with the context a lesson needs. */
public record ConceptInfo(UUID id, String domain, String title, String summary, String kind, UUID subjectId, String subjectName,
                          String subjectCategory, String unitTitle, UUID trackId, String trackTitle, String trackCategory,
                          UUID goalId, List<Prereq> prerequisites) {

    public record Prereq(UUID id, String title, String state) {}

    /** The teaching-strategy category: the subject's category, or a mapping from the skill track's category. */
    public String teachingCategory() {
        if (subjectCategory != null) {
            return subjectCategory;
        }
        String c = trackCategory == null ? "" : trackCategory;
        return switch (c) {
            case "PROGRAMMING", "TECHNOLOGY" -> "PROGRAMMING";
            case "FINANCE", "EXCEL" -> "ACCOUNTING";
            case "AI_ML", "DATA_ANALYTICS" -> "MATHEMATICS";
            case "BUSINESS", "COMMUNICATION", "ENTREPRENEURSHIP" -> "BUSINESS_THEORY";
            default -> "GENERAL";
        };
    }

    public String where() {
        return domain.equals("ACADEMIC") ? subjectName + (unitTitle == null ? "" : " › " + unitTitle) : trackTitle == null ? "My skill goal" : trackTitle;
    }
}
