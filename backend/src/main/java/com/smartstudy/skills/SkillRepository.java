package com.smartstudy.skills;

import com.smartstudy.common.jdbc.JsonbSupport;
import com.smartstudy.skills.SkillDtos.GoalConcept;
import com.smartstudy.skills.SkillDtos.ProjectTemplate;
import com.smartstudy.skills.SkillDtos.TemplateMilestone;
import com.smartstudy.skills.SkillDtos.TrackConcept;
import com.smartstudy.skills.SkillDtos.TrackSummary;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import tools.jackson.core.type.TypeReference;

/** Skill tracks (shared, read-only), the student's goals and the concepts of their custom (manual) goals. */
@Repository
public class SkillRepository {

    public record GoalRow(UUID id, UUID userId, String title, String motivation, String desiredOutcome, String currentLevel,
                          int weeklyMinutes, LocalDate targetDate, UUID skillTrackId, String skillTrackTitle, String status,
                          LocalDate projectedCompletionDate, String projectionReason, Instant createdAt) {}

    /** A concept the skill planner schedules, with the student's state. */
    public record PlanConceptRow(UUID id, String title, String summary, int orderIndex, int estimatedMinutes, String state,
                                 double masteryScore) {}

    private static final TypeReference<List<TemplateMilestone>> MILESTONES = new TypeReference<>() {};

    private final NamedParameterJdbcTemplate jdbc;
    private final JsonbSupport json;

    public SkillRepository(NamedParameterJdbcTemplate jdbc, JsonbSupport json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    // ------------------------------------------------------------------ tracks

    private static final String TRACKS = """
            SELECT t.*, (SELECT count(*) FROM concepts c WHERE c.skill_track_id = t.id) AS concept_count,
                   (SELECT count(*) FROM project_templates p WHERE p.skill_track_id = t.id) AS project_count
            FROM skill_tracks t
            """;

    private static TrackSummary track(ResultSet rs) throws SQLException {
        return new TrackSummary(rs.getObject("id", UUID.class), rs.getString("stable_key"), rs.getString("title"),
                rs.getString("category"), rs.getString("level"), rs.getString("description"), rs.getBoolean("curated"),
                rs.getInt("concept_count"), rs.getInt("project_count"));
    }

    /** Shared tracks plus the student's own. Curated tracks first, then by title. */
    public List<TrackSummary> tracks(UUID userId, String category, String q) {
        return jdbc.query(TRACKS + """
                WHERE (t.owner_user_id IS NULL OR t.owner_user_id = :u)
                  AND (CAST(:c AS text) IS NULL OR t.category = :c)
                  AND (CAST(:q AS text) IS NULL OR t.title ILIKE '%' || CAST(:q AS text) || '%'
                       OR t.description ILIKE '%' || CAST(:q AS text) || '%')
                ORDER BY t.curated DESC, t.title""",
                new MapSqlParameterSource("u", userId).addValue("c", category).addValue("q", q), (rs, i) -> track(rs));
    }

    public Optional<TrackSummary> track(UUID userId, UUID id) {
        return jdbc.query(TRACKS + "WHERE t.id = :id AND (t.owner_user_id IS NULL OR t.owner_user_id = :u)",
                Map.of("id", id, "u", userId), (rs, i) -> track(rs)).stream().findFirst();
    }

    public List<TrackConcept> trackConcepts(UUID trackId) {
        Map<UUID, List<UUID>> pre = prerequisites("c.skill_track_id = :x", trackId);
        return jdbc.query("SELECT * FROM concepts c WHERE c.skill_track_id = :x ORDER BY c.order_index, c.title", Map.of("x", trackId),
                (rs, i) -> new TrackConcept(rs.getObject("id", UUID.class), rs.getString("stable_key"), rs.getString("title"),
                        rs.getString("summary"), rs.getString("kind"), rs.getInt("estimated_minutes"), rs.getInt("difficulty"),
                        rs.getInt("order_index"), pre.getOrDefault(rs.getObject("id", UUID.class), List.of())));
    }

    public List<ProjectTemplate> templates(UUID trackId) {
        return jdbc.query("SELECT * FROM project_templates WHERE skill_track_id = :x ORDER BY title", Map.of("x", trackId),
                (rs, i) -> new ProjectTemplate(rs.getObject("id", UUID.class), rs.getString("stable_key"), rs.getString("title"),
                        rs.getString("description"), json.read(rs, "milestones", MILESTONES)));
    }

    public Optional<ProjectTemplate> template(String key) {
        return jdbc.query("SELECT * FROM project_templates WHERE stable_key = :k", Map.of("k", key),
                (rs, i) -> new ProjectTemplate(rs.getObject("id", UUID.class), rs.getString("stable_key"), rs.getString("title"),
                        rs.getString("description"), json.read(rs, "milestones", MILESTONES))).stream().findFirst();
    }

    public Optional<UUID> templateTrack(String key) {
        return jdbc.queryForList("SELECT skill_track_id FROM project_templates WHERE stable_key = :k", Map.of("k", key), UUID.class)
                .stream().findFirst();
    }

    /** Seeded concept keys → ids (milestone templates link concepts by key). */
    public Map<String, UUID> conceptIdsByKey(UUID trackId) {
        Map<String, UUID> out = new HashMap<>();
        jdbc.query("SELECT stable_key, id FROM concepts WHERE skill_track_id = :x AND stable_key IS NOT NULL", Map.of("x", trackId),
                rs -> {
                    out.put(rs.getString(1), rs.getObject(2, UUID.class));
                });
        return out;
    }

    private Map<UUID, List<UUID>> prerequisites(String where, UUID param) {
        Map<UUID, List<UUID>> out = new HashMap<>();
        jdbc.query("""
                SELECT p.concept_id, p.prerequisite_concept_id FROM concept_prerequisites p JOIN concepts c ON c.id = p.concept_id
                WHERE p.strength = 'REQUIRED' AND p.confirmed AND\s""" + where + " ORDER BY p.created_at", Map.of("x", param),
                rs -> {
                    out.computeIfAbsent(rs.getObject(1, UUID.class), k -> new ArrayList<>()).add(rs.getObject(2, UUID.class));
                });
        return out;
    }

    // ------------------------------------------------------------------ goals

    private static GoalRow goal(ResultSet rs) throws SQLException {
        Date target = rs.getDate("target_date");
        Date projected = rs.getDate("projected_completion_date");
        return new GoalRow(rs.getObject("id", UUID.class), rs.getObject("user_id", UUID.class), rs.getString("title"),
                rs.getString("motivation"), rs.getString("desired_outcome"), rs.getString("current_level"),
                rs.getInt("weekly_minutes"), target == null ? null : target.toLocalDate(), rs.getObject("skill_track_id", UUID.class),
                rs.getString("track_title"), rs.getString("status"), projected == null ? null : projected.toLocalDate(),
                rs.getString("projection_reason"), rs.getTimestamp("created_at").toInstant());
    }

    private static final String GOALS = """
            SELECT g.*, t.title AS track_title FROM learning_goals g LEFT JOIN skill_tracks t ON t.id = g.skill_track_id
            """;

    public List<GoalRow> goals(UUID userId, String status) {
        return jdbc.query(GOALS + """
                WHERE g.user_id = :u AND (CAST(:s AS text) IS NULL OR g.status = :s)
                ORDER BY CASE g.status WHEN 'ACTIVE' THEN 0 WHEN 'PAUSED' THEN 1 WHEN 'COMPLETED' THEN 2 ELSE 3 END, g.created_at DESC""",
                new MapSqlParameterSource("u", userId).addValue("s", status), (rs, i) -> goal(rs));
    }

    public Optional<GoalRow> goal(UUID userId, UUID id) {
        return jdbc.query(GOALS + "WHERE g.user_id = :u AND g.id = :id", Map.of("u", userId, "id", id), (rs, i) -> goal(rs))
                .stream().findFirst();
    }

    private static MapSqlParameterSource goalParams(UUID userId, SkillDtos.GoalInput in) {
        return new MapSqlParameterSource("u", userId).addValue("t", in.title().trim()).addValue("m", blankToNull(in.motivation()))
                .addValue("o", blankToNull(in.desiredOutcome()))
                .addValue("l", in.currentLevel() == null ? "BEGINNER" : in.currentLevel()).addValue("w", in.weeklyMinutes())
                .addValue("d", in.targetDate() == null ? null : Date.valueOf(in.targetDate())).addValue("track", in.skillTrackId());
    }

    public UUID insertGoal(UUID userId, SkillDtos.GoalInput in) {
        return jdbc.queryForObject("""
                INSERT INTO learning_goals (user_id, domain, title, motivation, desired_outcome, current_level, weekly_minutes,
                    target_date, skill_track_id)
                VALUES (:u, 'SKILL', :t, :m, :o, :l, :w, :d, :track) RETURNING id""", goalParams(userId, in), UUID.class);
    }

    public void updateGoal(UUID userId, UUID id, SkillDtos.GoalInput in, String status) {
        jdbc.update("""
                UPDATE learning_goals SET title = :t, motivation = :m, desired_outcome = :o, current_level = :l, weekly_minutes = :w,
                    target_date = :d, skill_track_id = :track, status = :s, updated_at = now()
                WHERE id = :id AND user_id = :u""", goalParams(userId, in).addValue("id", id).addValue("s", status));
    }

    public void setProjection(UUID id, LocalDate date, String reason) {
        jdbc.update("UPDATE learning_goals SET projected_completion_date = :d, projection_reason = :r, updated_at = now() WHERE id = :id",
                new MapSqlParameterSource("id", id).addValue("d", date == null ? null : Date.valueOf(date)).addValue("r", reason));
    }

    public void deleteGoal(UUID userId, UUID id) {
        jdbc.update("DELETE FROM learning_goals WHERE id = :id AND user_id = :u", Map.of("id", id, "u", userId));
    }

    // ------------------------------------------------------------------ concepts to plan

    public List<PlanConceptRow> trackPlanConcepts(UUID userId, UUID trackId) {
        return planConcepts("c.skill_track_id = :x", userId, trackId);
    }

    public List<PlanConceptRow> goalPlanConcepts(UUID userId, UUID goalId) {
        return planConcepts("c.goal_id = :x AND c.owner_user_id = :u", userId, goalId);
    }

    private List<PlanConceptRow> planConcepts(String where, UUID userId, UUID param) {
        return jdbc.query("""
                SELECT c.id, c.title, c.summary, c.order_index, c.estimated_minutes, coalesce(m.state, 'NOT_STARTED') AS state,
                       coalesce(m.mastery_score, 0) AS mastery_score
                FROM concepts c LEFT JOIN concept_mastery m ON m.concept_id = c.id AND m.user_id = :u
                WHERE\s""" + where + " ORDER BY c.order_index, c.title",
                new MapSqlParameterSource("u", userId).addValue("x", param),
                (rs, i) -> new PlanConceptRow(rs.getObject("id", UUID.class), rs.getString("title"), rs.getString("summary"),
                        rs.getInt("order_index"), rs.getInt("estimated_minutes"), rs.getString("state"), rs.getDouble("mastery_score")));
    }

    public Map<UUID, List<UUID>> trackPrerequisites(UUID trackId) {
        return prerequisites("c.skill_track_id = :x", trackId);
    }

    public Map<UUID, List<UUID>> goalPrerequisites(UUID goalId) {
        return prerequisites("c.goal_id = :x", goalId);
    }

    // ------------------------------------------------------------------ manual builder

    public List<GoalConcept> goalConcepts(UUID userId, UUID goalId) {
        Map<UUID, List<UUID>> pre = goalPrerequisites(goalId);
        return jdbc.query("""
                SELECT c.*, coalesce(m.state, 'NOT_STARTED') AS state FROM concepts c
                LEFT JOIN concept_mastery m ON m.concept_id = c.id AND m.user_id = :u
                WHERE c.goal_id = :g AND c.owner_user_id = :u ORDER BY c.order_index, c.created_at""",
                Map.of("u", userId, "g", goalId),
                (rs, i) -> new GoalConcept(rs.getObject("id", UUID.class), rs.getString("title"), rs.getString("summary"),
                        rs.getString("kind"), rs.getInt("estimated_minutes"), rs.getInt("order_index"),
                        pre.getOrDefault(rs.getObject("id", UUID.class), List.of()), rs.getString("state")));
    }

    public UUID insertGoalConcept(UUID userId, UUID goalId, SkillDtos.ConceptInput in) {
        return jdbc.queryForObject("""
                INSERT INTO concepts (domain, goal_id, owner_user_id, title, summary, kind, estimated_minutes, order_index)
                VALUES ('SKILL', :g, :u, :t, :s, :k, :m,
                        (SELECT coalesce(max(order_index), -1) + 1 FROM concepts WHERE goal_id = :g)) RETURNING id""",
                conceptParams(userId, goalId, in), UUID.class);
    }

    public int updateGoalConcept(UUID userId, UUID goalId, UUID conceptId, SkillDtos.ConceptInput in) {
        return jdbc.update("""
                UPDATE concepts SET title = :t, summary = :s, kind = :k, estimated_minutes = :m, updated_at = now()
                WHERE id = :id AND goal_id = :g AND owner_user_id = :u""", conceptParams(userId, goalId, in).addValue("id", conceptId));
    }

    private static MapSqlParameterSource conceptParams(UUID userId, UUID goalId, SkillDtos.ConceptInput in) {
        return new MapSqlParameterSource("u", userId).addValue("g", goalId).addValue("t", in.title().trim())
                .addValue("s", blankToNull(in.summary())).addValue("k", in.kind() == null ? "CONCEPTUAL" : in.kind())
                .addValue("m", in.estimatedMinutes() == null ? 60 : in.estimatedMinutes());
    }

    public int deleteGoalConcept(UUID userId, UUID goalId, UUID conceptId) {
        return jdbc.update("DELETE FROM concepts WHERE id = :id AND goal_id = :g AND owner_user_id = :u",
                Map.of("id", conceptId, "g", goalId, "u", userId));
    }

    public void replacePrerequisites(UUID userId, UUID conceptId, List<UUID> prerequisites) {
        jdbc.update("DELETE FROM concept_prerequisites WHERE concept_id = :c", Map.of("c", conceptId));
        for (UUID p : prerequisites) {
            jdbc.update("""
                    INSERT INTO concept_prerequisites (concept_id, prerequisite_concept_id, strength, source, confirmed, added_by_user_id)
                    VALUES (:c, :p, 'REQUIRED', 'STUDENT_ADDED', true, :u) ON CONFLICT DO NOTHING""",
                    Map.of("c", conceptId, "p", p, "u", userId));
        }
    }

    public void setOrder(UUID userId, UUID goalId, List<UUID> ids) {
        MapSqlParameterSource[] batch = new MapSqlParameterSource[ids.size()];
        for (int i = 0; i < ids.size(); i++) {
            batch[i] = new MapSqlParameterSource("id", ids.get(i)).addValue("o", i).addValue("g", goalId).addValue("u", userId);
        }
        jdbc.batchUpdate("UPDATE concepts SET order_index = :o, updated_at = now() WHERE id = :id AND goal_id = :g AND owner_user_id = :u",
                batch);
    }

    static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
