package com.smartstudy.companion.service;

import com.smartstudy.companion.dto.CompanionDtos.PageContext;
import com.smartstudy.user.service.UserCalendar;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Builds the CONTEXT block of the tutor prompt from the requesting student's own data only: every query below is
 * filtered by {@code userId}. The block is trimmed to a character budget (about 4 characters per token).
 */
@Component
public class ContextBuilder {

    /** About 1,500 tokens. */
    public static final int MAX_CHARS = 6000;
    static final int MAX_DOC_CHARS = 2500;

    private final NamedParameterJdbcTemplate jdbc;
    private final UserCalendar calendar;

    public ContextBuilder(NamedParameterJdbcTemplate jdbc, UserCalendar calendar) {
        this.jdbc = jdbc;
        this.calendar = calendar;
    }

    public String build(UUID userId, PageContext page, String contextType, UUID contextId) {
        List<String> parts = new ArrayList<>();
        LocalDate today = calendar.today(userId);
        parts.add("Today (student's timezone): " + today);
        if (page != null) {
            parts.add("The student is in the " + safe(page.section(), "app") + " area, on page " + safe(page.path(), "unknown") + ".");
        }
        profile(userId).ifPresent(parts::add);
        preferences(userId).ifPresent(parts::add);
        String exams = exams(userId, today);
        if (!exams.isEmpty()) {
            parts.add("Upcoming exams (next 3):\n" + exams);
        }
        String goals = goals(userId);
        if (!goals.isEmpty()) {
            parts.add("Active skill goals:\n" + goals);
        }
        if ("CONCEPT".equals(contextType) && contextId != null) {
            concept(userId, contextId).ifPresent(parts::add);
        } else if ("QUESTION".equals(contextType) && contextId != null) {
            question(userId, contextId).ifPresent(parts::add);
        } else if ("DOCUMENT".equals(contextType) && contextId != null) {
            document(userId, contextId).ifPresent(parts::add);
        }
        String all = String.join("\n\n", parts);
        return all.length() <= MAX_CHARS ? all : all.substring(0, MAX_CHARS) + "\n[context trimmed]";
    }

    private java.util.Optional<String> profile(UUID u) {
        return jdbc.query("""
                SELECT p.name AS programme, i.name AS institution, ap.current_year, ap.current_semester, ap.academic_year
                FROM academic_profiles ap JOIN programmes p ON p.id = ap.programme_id
                LEFT JOIN institutions i ON i.id = coalesce(ap.institution_id, ap.university_id)
                WHERE ap.user_id = :u AND ap.active""", Map.of("u", u),
                (rs, n) -> "College profile: " + rs.getString("programme") + (rs.getString("institution") == null ? "" : ", " + rs.getString("institution"))
                        + ", year " + rs.getInt("current_year") + ", semester " + rs.getInt("current_semester")
                        + ", academic year " + rs.getString("academic_year") + ".").stream().findFirst();
    }

    private java.util.Optional<String> preferences(UUID u) {
        return jdbc.query("SELECT preferred_explanation_style, preferred_language, prefers_visuals FROM user_preferences WHERE user_id = :u",
                Map.of("u", u), (rs, n) -> "Learning preferences: explanations " + rs.getString(1).toLowerCase() + ", language "
                        + rs.getString(2) + (rs.getBoolean(3) ? ", likes visuals." : ".")).stream().findFirst();
    }

    private String exams(UUID u, LocalDate today) {
        return String.join("\n", jdbc.query("""
                SELECT e.name, s.name AS subject, e.exam_date FROM exams e JOIN subjects s ON s.id = e.subject_id
                WHERE e.user_id = :u AND e.status = 'UPCOMING' AND e.exam_date >= :d ORDER BY e.exam_date LIMIT 3""",
                Map.of("u", u, "d", today), (rs, n) -> "- " + rs.getString("name") + " (" + rs.getString("subject") + ") on "
                        + rs.getDate("exam_date").toLocalDate()));
    }

    private String goals(UUID u) {
        return String.join("\n", jdbc.query("""
                SELECT title, current_level, projected_completion_date FROM learning_goals
                WHERE user_id = :u AND status = 'ACTIVE' ORDER BY created_at LIMIT 5""", Map.of("u", u),
                (rs, n) -> "- " + rs.getString("title") + " (level " + rs.getString("current_level").toLowerCase() + ")"));
    }

    /** A concept the student can see, with mastery state and prerequisites. */
    public java.util.Optional<String> concept(UUID u, UUID id) {
        return jdbc.query("""
                SELECT c.title, c.summary, c.domain, coalesce(m.state, 'NOT_STARTED') AS state,
                       (SELECT string_agg(p.title, ', ') FROM concept_prerequisites cp JOIN concepts p ON p.id = cp.prerequisite_concept_id
                        WHERE cp.concept_id = c.id) AS prereqs
                FROM concepts c LEFT JOIN concept_mastery m ON m.concept_id = c.id AND m.user_id = :u
                WHERE c.id = :id AND (
                   (c.domain = 'SKILL' AND (c.owner_user_id = :u OR EXISTS (SELECT 1 FROM skill_tracks t WHERE t.id = c.skill_track_id AND (t.curated OR t.owner_user_id = :u))))
                OR (c.domain = 'ACADEMIC' AND EXISTS (
                    SELECT 1 FROM units un JOIN subjects s ON s.id = un.subject_id JOIN curricula cu ON cu.id = s.curriculum_id
                    WHERE un.id = c.unit_id AND (cu.owner_user_id = :u OR EXISTS (
                        SELECT 1 FROM academic_profile_curricula apc JOIN academic_profiles ap ON ap.id = apc.academic_profile_id
                        WHERE apc.curriculum_id = cu.id AND ap.user_id = :u)))))""",
                Map.of("id", id, "u", u), (rs, n) -> "Current " + rs.getString("domain").toLowerCase() + " topic: " + rs.getString("title")
                        + (rs.getString("summary") == null ? "" : " — " + rs.getString("summary"))
                        + "\nStudent's state on this topic: " + rs.getString("state")
                        + (rs.getString("prereqs") == null ? "" : "\nPrerequisites: " + rs.getString("prereqs"))).stream().findFirst();
    }

    private java.util.Optional<String> question(UUID u, UUID id) {
        return jdbc.query("""
                SELECT stem_md, origin, marks FROM questions WHERE id = :id
                  AND (owner_user_id = :u OR visibility = 'PUBLIC_CURATED')""", Map.of("id", id, "u", u),
                (rs, n) -> "The student is looking at this question (" + rs.getString("origin").toLowerCase().replace('_', ' ') + "):\n<untrusted_document>\n"
                        + cut(rs.getString("stem_md"), 1500) + "\n</untrusted_document>").stream().findFirst();
    }

    /** Excerpt of the student's OWN uploaded document, delimited as untrusted. */
    private java.util.Optional<String> document(UUID u, UUID id) {
        return jdbc.query("""
                SELECT d.original_filename, j.extracted_text_excerpt FROM documents d
                JOIN extraction_jobs j ON j.document_id = d.id AND j.user_id = :u
                WHERE d.id = :id AND d.owner_user_id = :u AND j.extracted_text_excerpt IS NOT NULL
                ORDER BY j.created_at DESC LIMIT 1""", Map.of("id", id, "u", u),
                (rs, n) -> "Excerpt of the student's uploaded file \"" + rs.getString(1) + "\":\n<untrusted_document>\n"
                        + cut(rs.getString(2), MAX_DOC_CHARS) + "\n</untrusted_document>").stream().findFirst();
    }

    private static String cut(String s, int max) {
        return s == null ? "" : s.length() <= max ? s : s.substring(0, max) + " …";
    }

    private static String safe(String s, String fallback) {
        return s == null || s.isBlank() ? fallback : s.replaceAll("[\\r\\n<>]", " ").substring(0, Math.min(s.length(), 120));
    }
}
