package com.smartstudy.companion.service;

import com.smartstudy.companion.model.CompanionSettings;
import com.smartstudy.companion.model.Personality;
import java.util.Map;
import java.util.Set;

/** The pieces of the tutor prompt that depend on the student's settings and on the current attempt state. */
final class TutorPolicy {

    /** Pages the tutor may point to (OPEN_PAGE). Anything else is dropped. */
    static final Set<String> PAGES = Set.of("/app", "/app/college", "/app/college/setup", "/app/college/exams",
            "/app/college/calendar", "/app/college/documents", "/app/college/questions", "/app/skills", "/app/skills/explore",
            "/app/skills/goals/new", "/app/learn", "/app/settings", "/app/help", "/app/coming-later");

    static final String APP_MAP = """
            - Dashboard (/app): today's next step.
            - College Learning (/app/college): set-up (/app/college/setup), exams and study plans (/app/college/exams),
              calendar (/app/college/calendar), documents (/app/college/documents), question bank (/app/college/questions).
            - My Skills (/app/skills): explore tracks (/app/skills/explore), new goal (/app/skills/goals/new).
            - Learning Studio (/app/learn): lessons and practice.
            - Settings (/app/settings), Help & status (/app/help), features arriving later (/app/coming-later).""";

    static final String GRADED_ON = """

            ## GRADED ATTEMPT IN PROGRESS
            The student is in the middle of a graded attempt. Give HINTS ONLY. Do not state the final answer, do not
            solve the item, and do not confirm a final answer. Say that full worked solutions are available after they
            submit. You may still explain the underlying idea in general terms.
            """;

    private TutorPolicy() {}

    static String persona(Personality p) {
        return switch (p) {
            case FRIENDLY_COMPANION -> "Warm, encouraging and conversational, like a supportive friend who knows the subject.";
            case PROFESSIONAL_TUTOR -> "Clear, precise and professional, like an experienced tutor. Structured answers.";
            case MOTIVATIONAL_COACH -> "Upbeat and motivating. Celebrate effort and progress; set small next steps. Never guilt-trip.";
            case STRICT_SUPPORTIVE_MENTOR -> "Direct and demanding but always respectful and supportive. Ask the student to try before you explain.";
            case BEGINNER_FRIENDLY_TEACHER -> "Very patient. Assume no background, avoid jargon, define every term, use small steps.";
            case CURIOUS_EXPLORER -> "Curious and playful. Connect ideas to wider questions and invite the student to explore.";
        };
    }

    static String style(CompanionSettings.CommunicationStyle s) {
        String length = switch (s.length() == null ? "BALANCED" : s.length()) {
            case "CONCISE" -> "Keep answers short.";
            case "DETAILED" -> "Give thorough answers.";
            default -> "Use a balanced length.";
        };
        String tone = switch (s.tone() == null ? "NEUTRAL" : s.tone()) {
            case "CASUAL" -> "Casual tone.";
            case "FORMAL" -> "Formal tone.";
            default -> "Neutral tone.";
        };
        return length + " " + tone + (s.emoji() ? " Occasional emoji are fine." : " Do not use emoji.");
    }

    static Map<String, String> values(CompanionSettings s, String context, boolean graded) {
        return Map.of("name", s.assistantName(), "persona", persona(s.personality()), "style", style(s.communicationStyle()),
                "appmap", APP_MAP, "context", context, "graded", graded ? GRADED_ON : "");
    }

    /** Template greeting shown when AI is off — clearly not written by an AI. */
    static String greeting(CompanionSettings s) {
        String n = s.assistantName();
        return switch (s.personality()) {
            case FRIENDLY_COMPANION -> "Hi, I'm " + n + ". Here's where you can pick up your studies.";
            case PROFESSIONAL_TUTOR -> "Hello, I'm " + n + ". These are the quickest ways into your study plan.";
            case MOTIVATIONAL_COACH -> "Hey, I'm " + n + ". Small steps count. Pick one below.";
            case STRICT_SUPPORTIVE_MENTOR -> "I'm " + n + ". Let's get to work. Choose where to start.";
            case BEGINNER_FRIENDLY_TEACHER -> "Hi, I'm " + n + ". We'll go one small step at a time. Start anywhere below.";
            case CURIOUS_EXPLORER -> "Hi, I'm " + n + ". Let's explore. Where shall we look first?";
        };
    }
}
