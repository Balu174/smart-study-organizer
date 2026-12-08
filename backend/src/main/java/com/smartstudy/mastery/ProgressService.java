package com.smartstudy.mastery;

import com.smartstudy.common.exception.ValidationException;
import com.smartstudy.user.service.UserCalendar;
import java.sql.Date;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Learning progress intelligence (M.20). Every number is read straight from the records, one journey at a time:
 * academic and skill mastery are never combined.
 */
@Service
public class ProgressService {

    private final NamedParameterJdbcTemplate jdbc;
    private final MasteryService mastery;
    private final UserCalendar calendar;
    private final JsonMapper mapper;

    public ProgressService(NamedParameterJdbcTemplate jdbc, MasteryService mastery, UserCalendar calendar, JsonMapper mapper) {
        this.jdbc = jdbc;
        this.mastery = mastery;
        this.calendar = calendar;
        this.mapper = mapper;
    }

    public Map<String, Object> progress(UUID userId, String domainParam) {
        String domain = domainParam == null ? "" : domainParam.toUpperCase();
        if (!domain.equals("ACADEMIC") && !domain.equals("SKILL")) {
            throw new ValidationException("Domain must be ACADEMIC or SKILL.");
        }
        mastery.refreshDueReviews(userId);
        LocalDate today = calendar.today(userId);
        String tz = calendar.timezone(userId);
        var p = new MapSqlParameterSource("u", userId).addValue("d", domain).addValue("tz", tz)
                .addValue("from", Date.valueOf(today.minusDays(13))).addValue("today", Date.valueOf(today));

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("domain", domain);

        Map<String, Integer> states = new LinkedHashMap<>();
        for (MasteryState s : MasteryState.values()) {
            states.put(s.name(), 0);
        }
        jdbc.query("SELECT state, count(*) FROM concept_mastery WHERE user_id = :u AND domain = :d GROUP BY state", p,
                rs -> {
                    states.put(rs.getString(1), rs.getInt(2));
                });
        out.put("states", states);
        out.put("stateLabels", KnowledgeService.stateLegend());

        // Weekly average score after each answer (last 8 weeks).
        out.put("masteryTrend", jdbc.queryForList("""
                SELECT to_char(date_trunc('week', e.created_at AT TIME ZONE :tz), 'YYYY-MM-DD') AS week,
                       round(avg(e.score_after) * 100)::int AS "averageScore", count(*)::int AS answers
                FROM mastery_events e JOIN concepts c ON c.id = e.concept_id
                WHERE e.user_id = :u AND c.domain = :d AND e.attempt_id IS NOT NULL AND e.created_at >= now() - interval '56 days'
                GROUP BY 1 ORDER BY 1""", p));

        Map<String, Object> retention = jdbc.queryForMap("""
                SELECT count(*)::int AS checks, count(*) FILTER (WHERE a.is_correct)::int AS passed
                FROM attempts a JOIN practice_sessions s ON s.id = a.session_id
                WHERE a.user_id = :u AND s.domain = :d AND s.session_type = 'RETENTION_CHECK' AND a.submitted""", p);
        int checks = ((Number) retention.get("checks")).intValue();
        retention.put("passRate", checks == 0 ? null : Math.round(100.0 * ((Number) retention.get("passed")).intValue() / checks));
        out.put("retention", retention);

        out.put("gaps", jdbc.queryForMap("""
                SELECT count(*) FILTER (WHERE g.status IN ('GAP_FOUND', 'RESOLVED'))::int AS found,
                       count(*) FILTER (WHERE g.status = 'RESOLVED')::int AS resolved,
                       count(*) FILTER (WHERE g.status = 'NO_GAP')::int AS "noGap",
                       count(*) FILTER (WHERE g.status IN ('IN_PROGRESS', 'GAP_FOUND'))::int AS open
                FROM gap_diagnoses g JOIN concepts c ON c.id = g.target_concept_id WHERE g.user_id = :u AND c.domain = :d""", p));

        if (domain.equals("ACADEMIC")) {
            List<Map<String, Object>> rows = jdbc.queryForList("""
                    SELECT h.exam_id AS "examId", e.name AS title, to_char(h.day, 'YYYY-MM-DD') AS day, h.readiness, h.mastery
                    FROM exam_readiness_history h JOIN exams e ON e.id = h.exam_id
                    WHERE h.user_id = :u ORDER BY e.exam_date, e.name, h.day""", p);
            Map<Object, Map<String, Object>> byExam = new LinkedHashMap<>();
            for (var r : rows) {
                var ex = byExam.computeIfAbsent(r.get("examId"), k -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("examId", r.get("examId"));
                    m.put("title", r.get("title"));
                    m.put("points", new ArrayList<Map<String, Object>>());
                    return m;
                });
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> pts = (List<Map<String, Object>>) ex.get("points");
                pts.add(Map.of("day", r.get("day"), "readiness", r.get("readiness"), "mastery", r.get("mastery")));
            }
            out.put("readinessHistory", new ArrayList<>(byExam.values()));
        }

        out.put("accuracyByType", jdbc.queryForList("""
                SELECT q.question_type AS type, count(*)::int AS answered, count(*) FILTER (WHERE a.is_correct)::int AS correct,
                       round(100 * avg(CASE WHEN a.max_score > 0 THEN a.score / a.max_score ELSE 0 END))::int AS "averageScore"
                FROM attempts a JOIN practice_sessions s ON s.id = a.session_id JOIN questions q ON q.id = a.question_id
                WHERE a.user_id = :u AND s.domain = :d AND a.submitted GROUP BY q.question_type ORDER BY answered DESC, type""", p));

        out.put("writtenCriteria", writtenCriteria(p));

        Map<String, Object> plan = jdbc.queryForMap("""
                SELECT coalesce(sum(i.estimated_minutes), 0)::int AS "plannedMinutes",
                       coalesce(sum(CASE WHEN i.status = 'DONE' THEN coalesce(i.actual_minutes, i.estimated_minutes) ELSE 0 END), 0)::int AS "doneMinutes",
                       count(*)::int AS "plannedSessions", count(*) FILTER (WHERE i.status = 'DONE')::int AS "doneSessions",
                       count(*) FILTER (WHERE i.status IN ('MISSED', 'SKIPPED'))::int AS "missedSessions"
                FROM roadmap_items i JOIN roadmaps r ON r.id = i.roadmap_id
                WHERE r.user_id = :u AND r.domain = :d AND r.status = 'ACTIVE' AND i.scheduled_date BETWEEN :from AND :today
                  AND i.status <> 'DEPRIORITISED'""", p);
        out.put("planAdherence", plan);
        out.put("insights", insights(p, states, retention, plan));
        return out;
    }

    private List<Map<String, Object>> writtenCriteria(MapSqlParameterSource p) {
        Map<String, double[]> agg = new LinkedHashMap<>();
        jdbc.query("""
                SELECT q.rubric::text AS rubric, a.feedback::text AS feedback FROM attempts a JOIN practice_sessions s ON s.id = a.session_id
                JOIN questions q ON q.id = a.question_id
                WHERE a.user_id = :u AND s.domain = :d AND a.submitted AND q.question_type IN ('SHORT_ANSWER', 'LONG_ANSWER')
                  AND q.rubric IS NOT NULL AND a.feedback IS NOT NULL""", p, rs -> {
            JsonNode rubric = mapper.readTree(rs.getString("rubric"));
            JsonNode fb = mapper.readTree(rs.getString("feedback"));
            for (JsonNode c : rubric.path("criteria")) {
                String id = c.path("id").asString("");
                double marks = c.path("marks").asDouble(0);
                Double score = null;
                for (JsonNode given : fb.path("criteria")) {
                    if (given.path("id").asString("").equals(id)) {
                        score = given.path("score").asDouble(0);
                    }
                }
                if (score == null && fb.path("criterionScores").has(id)) {
                    score = fb.path("criterionScores").path(id).asDouble(0);
                }
                if (score == null || marks <= 0) {
                    continue;
                }
                double[] v = agg.computeIfAbsent(c.path("text").asString(id), k -> new double[3]);
                v[0] += Math.min(score, marks);
                v[1] += marks;
                v[2]++;
            }
        });
        List<Map<String, Object>> out = new ArrayList<>();
        agg.forEach((text, v) -> out.add(Map.of("criterion", text, "averageScore", (int) Math.round(100 * v[0] / v[1]), "answers", (int) v[2])));
        out.sort((a, b) -> Integer.compare((int) b.get("averageScore"), (int) a.get("averageScore")));
        return out;
    }

    private List<String> insights(MapSqlParameterSource p, Map<String, Integer> states, Map<String, Object> retention, Map<String, Object> plan) {
        List<String> out = new ArrayList<>();
        for (String t : jdbc.queryForList("""
                SELECT c.title FROM concept_mastery m JOIN concepts c ON c.id = m.concept_id
                WHERE m.user_id = :u AND m.domain = :d AND m.last_error_category = 'APPLICATION' AND m.state IN ('NEEDS_PRACTICE', 'CURRENTLY_LEARNING')
                ORDER BY m.updated_at DESC LIMIT 2""", p, String.class)) {
            out.add("You understand " + t + " but struggle to apply it — try 3 guided application exercises.");
        }
        int revision = states.getOrDefault("NEEDS_REVISION", 0);
        if (revision > 0) {
            out.add(revision + (revision == 1 ? " topic is" : " topics are") + " due for a short retention check.");
        }
        int practice = states.getOrDefault("NEEDS_PRACTICE", 0);
        if (practice > 0) {
            out.add(practice + (practice == 1 ? " topic needs" : " topics need") + " more practice before it counts as understood.");
        }
        Object rate = retention.get("passRate");
        if (rate != null && ((Number) retention.get("checks")).intValue() >= 3 && ((Number) rate).intValue() < 60) {
            out.add("You passed " + rate + "% of retention checks — shorter, more frequent reviews will help.");
        }
        for (var w : jdbc.queryForList("""
                SELECT q.question_type AS type, round(100 * avg(CASE WHEN a.is_correct THEN 1 ELSE 0 END))::int AS acc
                FROM attempts a JOIN practice_sessions s ON s.id = a.session_id JOIN questions q ON q.id = a.question_id
                WHERE a.user_id = :u AND s.domain = :d AND a.submitted AND a.is_correct IS NOT NULL
                GROUP BY q.question_type HAVING count(*) >= 5 ORDER BY acc LIMIT 1""", p)) {
            if (((Number) w.get("acc")).intValue() < 60) {
                out.add("Your " + typeLabel((String) w.get("type")) + " answers are the weakest (" + w.get("acc") + "% correct) — practise more of them.");
            }
        }
        int planned = ((Number) plan.get("plannedMinutes")).intValue();
        int done = ((Number) plan.get("doneMinutes")).intValue();
        if (planned >= 60 && done < planned / 2) {
            out.add("You completed " + done + " of " + planned + " planned minutes in the last two weeks. A lighter plan may fit better.");
        }
        if (out.isEmpty()) {
            boolean any = states.values().stream().anyMatch(n -> n > 0);
            out.add(any ? "No problems spotted. Keep practising — insights appear as your answers build up."
                    : "Answer some practice questions to see insights here.");
        }
        return out;
    }

    static String typeLabel(String type) {
        return switch (type) {
            case "MCQ" -> "multiple-choice";
            case "MULTI_SELECT" -> "multi-select";
            case "TRUE_FALSE" -> "true/false";
            case "FILL_BLANK" -> "fill-in-the-blank";
            case "NUMERICAL" -> "numerical";
            case "SHORT_ANSWER" -> "short-answer";
            case "LONG_ANSWER" -> "long-answer";
            case "CODE" -> "coding";
            case "JOURNAL_ENTRY" -> "journal-entry";
            default -> type.toLowerCase().replace('_', ' ');
        };
    }
}
