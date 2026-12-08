package com.smartstudy.resource;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Ranks resources for a topic (M.17). Pure, so the rules are unit-tested. Inputs are topic relevance, level match,
 * language, teaching style, the student's own rating, other students' helpfulness ratings and gap relevance.
 * Views, popularity and the title are never used. Every recommendation carries plain-language reasons.
 */
public final class ResourceRanker {

    private ResourceRanker() {}

    public enum Relevance {
        CONCEPT(1.0), PREREQUISITE(0.5), GOAL(0.4), CONTAINER(0.3);

        final double weight;

        Relevance(double weight) {
            this.weight = weight;
        }
    }

    /**
     * @param relevanceLabel the topic's title (or the goal/subject) the resource is linked to, for the "Matches …" reason
     * @param myHelpful      the student's own rating, null if they have not rated it
     */
    public record Candidate(UUID id, String title, String level, String language, Set<String> styles, Relevance relevance,
                            String relevanceLabel, boolean ownedByMe, Boolean myHelpful, Integer myClarity, int othersHelpful,
                            int othersNotHelpful, boolean gapRelevant, boolean curated, String reviewStatus) {}

    public record Context(String studentLevel, String language, boolean prefersVisuals, String explanationStyle) {}

    public record Scored(Candidate candidate, double score, List<String> reasons) {}

    public static List<Scored> rank(List<Candidate> candidates, Context ctx) {
        List<Scored> out = new ArrayList<>();
        for (Candidate c : candidates) {
            List<String> reasons = new ArrayList<>();
            double score = c.relevance().weight;
            reasons.add(switch (c.relevance()) {
                case CONCEPT -> "Matches " + c.relevanceLabel();
                case PREREQUISITE -> "Helps with the prerequisite " + c.relevanceLabel();
                case GOAL -> "Linked to your goal " + c.relevanceLabel();
                case CONTAINER -> "Covers " + c.relevanceLabel();
            });
            int gap = levelGap(c.level(), ctx.studentLevel());
            if (gap == 0) {
                score += 0.3;
                reasons.add(label(c.level()) + " level");
            } else if (gap == 1) {
                score += 0.1;
            } else if (gap >= 2) {
                score -= 0.2;
            }
            if (c.language() != null && ctx.language() != null) {
                score += c.language().equalsIgnoreCase(ctx.language()) ? 0.2 : -0.3;
            }
            int styleHits = 0;
            if (ctx.prefersVisuals() && c.styles().contains("VISUAL")) {
                styleHits++;
                reasons.add("Visual explanations");
            }
            if ("SIMPLE".equals(ctx.explanationStyle()) && (c.styles().contains("STEP_BY_STEP") || c.styles().contains("CONCISE"))) {
                styleHits++;
                reasons.add("Step-by-step and simple");
            }
            if ("DETAILED".equals(ctx.explanationStyle()) && c.styles().contains("THEORY")) {
                styleHits++;
                reasons.add("In-depth explanations");
            }
            score += 0.15 * styleHits;
            if (c.myHelpful() != null) {
                score += c.myHelpful() ? 0.8 : -1.5;
                reasons.add(c.myHelpful() ? "You found this helpful" : "You rated this not helpful");
                if (c.myClarity() != null) {
                    score += (c.myClarity() - 3) * 0.05;
                }
            }
            int total = c.othersHelpful() + c.othersNotHelpful();
            if (total > 0) {
                score += 0.6 * (c.othersHelpful() - c.othersNotHelpful()) / (total + 3.0);
            }
            if (c.othersHelpful() > 0) {
                reasons.add("Rated helpful by " + c.othersHelpful() + (c.othersHelpful() == 1 ? " student" : " students"));
            }
            if (c.gapRelevant()) {
                score += 0.3;
                reasons.add("Matches a gap found in your check");
            }
            if (c.ownedByMe()) {
                reasons.add("Added by you");
            }
            out.add(new Scored(c, Math.round(score * 1000) / 1000.0, List.copyOf(reasons)));
        }
        out.sort(Comparator.comparingDouble(Scored::score).reversed().thenComparing(s -> s.candidate().title()));
        return out;
    }

    private static int levelGap(String resource, String student) {
        if (resource == null || student == null) {
            return -1;
        }
        return Math.abs(order(resource) - order(student));
    }

    private static int order(String level) {
        return switch (level) {
            case "BEGINNER" -> 0;
            case "INTERMEDIATE" -> 1;
            default -> 2;
        };
    }

    private static String label(String level) {
        return level.charAt(0) + level.substring(1).toLowerCase();
    }
}
