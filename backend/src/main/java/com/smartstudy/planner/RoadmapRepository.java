package com.smartstudy.planner;

import com.smartstudy.common.jdbc.JsonbSupport;
import com.smartstudy.planner.PlanModels.PlanSummary;
import com.smartstudy.planner.PlanModels.PlannedItem;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import tools.jackson.core.type.TypeReference;

/** Roadmaps (exam plans and skill roadmaps), their items and the plan-change history. Always scoped to the owner. */
@Repository
public class RoadmapRepository {

    public record RoadmapRow(UUID id, UUID userId, String domain, UUID examId, UUID goalId, String mode, String status,
                             String generatedBy, int planVersion, LocalDate lastAutoReplanOn, PlanSummary summary,
                             Map<DayOfWeek, Integer> minutesOverrides, int version, Instant updatedAt) {}

    public record ItemRow(UUID id, UUID roadmapId, UUID conceptId, UUID projectMilestoneId, String activityType, String title,
                          LocalDate date, int minutes, int orderIndex, String priority, String status, boolean foundation,
                          String reason, Integer actualMinutes, Instant completedAt) {

        public boolean replaceable() {
            return "PENDING".equals(status) || "DEPRIORITISED".equals(status);
        }
    }

    public record ChangeRow(UUID id, UUID roadmapId, String trigger, String summary, Map<String, Object> details,
                            boolean requiresAcceptance, Boolean accepted, Instant decidedAt, Instant createdAt) {}

    private static final TypeReference<Map<DayOfWeek, Integer>> OVERRIDES = new TypeReference<>() {};
    private static final TypeReference<Map<String, Object>> DETAILS = new TypeReference<>() {};

    private final NamedParameterJdbcTemplate jdbc;
    private final JsonbSupport json;

    public RoadmapRepository(NamedParameterJdbcTemplate jdbc, JsonbSupport json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    private RoadmapRow roadmap(ResultSet rs) throws SQLException {
        Date last = rs.getDate("last_auto_replan_on");
        return new RoadmapRow(rs.getObject("id", UUID.class), rs.getObject("user_id", UUID.class), rs.getString("domain"),
                rs.getObject("exam_id", UUID.class), rs.getObject("goal_id", UUID.class), rs.getString("mode"),
                rs.getString("status"), rs.getString("generated_by"), rs.getInt("plan_version"),
                last == null ? null : last.toLocalDate(), json.read(rs, "triage_summary", PlanSummary.class),
                json.read(rs, "minutes_overrides", OVERRIDES), rs.getInt("version"), rs.getTimestamp("updated_at").toInstant());
    }

    private static ItemRow item(ResultSet rs) throws SQLException {
        Date d = rs.getDate("scheduled_date");
        var completed = rs.getTimestamp("completed_at");
        return new ItemRow(rs.getObject("id", UUID.class), rs.getObject("roadmap_id", UUID.class),
                rs.getObject("concept_id", UUID.class), rs.getObject("project_milestone_id", UUID.class),
                rs.getString("activity_type"), rs.getString("title"), d == null ? null : d.toLocalDate(),
                rs.getInt("estimated_minutes"), rs.getInt("order_index"), rs.getString("priority"), rs.getString("status"),
                rs.getBoolean("is_foundation"), rs.getString("reason"), rs.getObject("actual_minutes", Integer.class),
                completed == null ? null : completed.toInstant());
    }

    private ChangeRow change(ResultSet rs) throws SQLException {
        var decided = rs.getTimestamp("decided_at");
        return new ChangeRow(rs.getObject("id", UUID.class), rs.getObject("roadmap_id", UUID.class), rs.getString("trigger"),
                rs.getString("summary"), json.read(rs, "details", DETAILS), rs.getBoolean("requires_acceptance"),
                (Boolean) rs.getObject("accepted"), decided == null ? null : decided.toInstant(),
                rs.getTimestamp("created_at").toInstant());
    }

    public Optional<RoadmapRow> activeForExam(UUID userId, UUID examId) {
        return jdbc.query("SELECT * FROM roadmaps WHERE user_id = :u AND exam_id = :e AND status = 'ACTIVE'",
                Map.of("u", userId, "e", examId), (rs, i) -> roadmap(rs)).stream().findFirst();
    }

    public Optional<RoadmapRow> activeForGoal(UUID userId, UUID goalId) {
        return jdbc.query("SELECT * FROM roadmaps WHERE user_id = :u AND goal_id = :g AND status = 'ACTIVE'",
                Map.of("u", userId, "g", goalId), (rs, i) -> roadmap(rs)).stream().findFirst();
    }

    public Optional<RoadmapRow> find(UUID userId, UUID id) {
        return jdbc.query("SELECT * FROM roadmaps WHERE user_id = :u AND id = :id", Map.of("u", userId, "id", id),
                (rs, i) -> roadmap(rs)).stream().findFirst();
    }

    /** Active exam plans that still have pending sessions dated before {@code before} (used by the daily check). */
    public List<RoadmapRow> activeAcademicWithPendingBefore(LocalDate before) {
        return jdbc.query("""
                SELECT r.* FROM roadmaps r WHERE r.domain = 'ACADEMIC' AND r.status = 'ACTIVE' AND EXISTS (
                    SELECT 1 FROM roadmap_items i WHERE i.roadmap_id = r.id AND i.status = 'PENDING' AND i.scheduled_date < :d)""",
                Map.of("d", Date.valueOf(before)), (rs, i) -> roadmap(rs));
    }

    public List<RoadmapRow> activeAcademic(UUID userId) {
        return jdbc.query("SELECT * FROM roadmaps WHERE user_id = :u AND domain = 'ACADEMIC' AND status = 'ACTIVE'",
                Map.of("u", userId), (rs, i) -> roadmap(rs));
    }

    public UUID insert(UUID userId, String domain, UUID examId, UUID goalId, String mode, String generatedBy, int planVersion,
                       PlanSummary summary, Map<DayOfWeek, Integer> overrides) {
        return jdbc.queryForObject("""
                INSERT INTO roadmaps (user_id, domain, exam_id, goal_id, mode, generated_by, plan_version, triage_summary,
                    minutes_overrides) VALUES (:u, :d, :e, :g, :m, :gen, :pv, :s, :o) RETURNING id""",
                new MapSqlParameterSource("u", userId).addValue("d", domain).addValue("e", examId).addValue("g", goalId)
                        .addValue("m", mode).addValue("gen", generatedBy).addValue("pv", planVersion)
                        .addValue("s", json.toJsonb(summary)).addValue("o", json.toJsonb(overrides)), UUID.class);
    }

    public void setStatus(UUID id, String status) {
        jdbc.update("UPDATE roadmaps SET status = :s, version = version + 1, updated_at = now() WHERE id = :id",
                Map.of("id", id, "s", status));
    }

    public void applied(UUID id, PlanSummary summary, boolean bumpPlanVersion) {
        jdbc.update("""
                UPDATE roadmaps SET triage_summary = :s, plan_version = plan_version + :b, version = version + 1, updated_at = now()
                WHERE id = :id""",
                new MapSqlParameterSource("id", id).addValue("s", json.toJsonb(summary)).addValue("b", bumpPlanVersion ? 1 : 0));
    }

    public void setLastAutoReplan(UUID id, LocalDate day) {
        jdbc.update("UPDATE roadmaps SET last_auto_replan_on = :d WHERE id = :id",
                new MapSqlParameterSource("id", id).addValue("d", Date.valueOf(day)));
    }

    public List<ItemRow> items(UUID roadmapId) {
        return jdbc.query("SELECT * FROM roadmap_items WHERE roadmap_id = :r ORDER BY scheduled_date NULLS LAST, order_index",
                Map.of("r", roadmapId), (rs, i) -> item(rs));
    }

    public void insertItems(UUID roadmapId, List<PlannedItem> items) {
        int base = jdbc.queryForObject("SELECT coalesce(max(order_index), -1) + 1 FROM roadmap_items WHERE roadmap_id = :r",
                Map.of("r", roadmapId), Integer.class);
        MapSqlParameterSource[] batch = items.stream().map(i -> new MapSqlParameterSource("r", roadmapId)
                .addValue("c", i.conceptId()).addValue("t", i.activityType()).addValue("title", i.title())
                .addValue("d", i.date() == null ? null : Date.valueOf(i.date())).addValue("m", i.minutes())
                .addValue("o", base + i.orderIndex()).addValue("p", i.priority()).addValue("s", i.status())
                .addValue("f", i.foundation()).addValue("why", i.reason())
                .addValue("pm", i.projectMilestoneId())).toArray(MapSqlParameterSource[]::new);
        jdbc.batchUpdate("""
                INSERT INTO roadmap_items (roadmap_id, concept_id, activity_type, title, scheduled_date, estimated_minutes,
                    order_index, priority, status, is_foundation, reason, project_milestone_id)
                VALUES (:r, :c, :t, :title, :d, :m, :o, :p, :s, :f, :why, :pm)""", batch);
    }

    public int deleteReplaceable(UUID roadmapId) {
        return jdbc.update("DELETE FROM roadmap_items WHERE roadmap_id = :r AND status IN ('PENDING', 'DEPRIORITISED')",
                Map.of("r", roadmapId));
    }

    /** Keeps the student's history when a plan is regenerated: finished/missed items move to the new plan. */
    public void moveHistory(UUID from, UUID to) {
        jdbc.update("""
                UPDATE roadmap_items SET roadmap_id = :to, updated_at = now()
                WHERE roadmap_id = :from AND status IN ('DONE', 'SKIPPED', 'MISSED', 'IN_PROGRESS')""",
                Map.of("from", from, "to", to));
    }

    /** Pending sessions from before today become MISSED. Returns their titles. */
    public List<String> markMissed(UUID roadmapId, LocalDate today) {
        return jdbc.queryForList("""
                UPDATE roadmap_items SET status = 'MISSED', updated_at = now()
                WHERE roadmap_id = :r AND status = 'PENDING' AND scheduled_date < :d RETURNING title""",
                new MapSqlParameterSource("r", roadmapId).addValue("d", Date.valueOf(today)), String.class);
    }

    public Optional<ItemRow> itemOwnedBy(UUID userId, UUID itemId) {
        return jdbc.query("""
                SELECT i.* FROM roadmap_items i JOIN roadmaps r ON r.id = i.roadmap_id WHERE i.id = :id AND r.user_id = :u""",
                Map.of("id", itemId, "u", userId), (rs, i) -> item(rs)).stream().findFirst();
    }

    /** Project work in a skill roadmap is done when its milestone is completed. */
    public void completeMilestoneItems(UUID milestoneId) {
        jdbc.update("""
                UPDATE roadmap_items SET status = 'DONE', completed_at = coalesce(completed_at, now()), updated_at = now()
                WHERE project_milestone_id = :m AND status <> 'DONE'""", Map.of("m", milestoneId));
    }

    public void updateItem(UUID itemId, String status, Integer actualMinutes) {
        jdbc.update("""
                UPDATE roadmap_items SET status = :s, actual_minutes = coalesce(CAST(:a AS int), actual_minutes),
                    completed_at = CASE WHEN :s = 'DONE' THEN coalesce(completed_at, now()) ELSE NULL END, updated_at = now()
                WHERE id = :id""",
                new MapSqlParameterSource("id", itemId).addValue("s", status).addValue("a", actualMinutes));
    }

    public UUID insertChange(UUID roadmapId, String trigger, String summary, Map<String, Object> details, boolean requiresAcceptance) {
        return jdbc.queryForObject("""
                INSERT INTO plan_changes (roadmap_id, trigger, summary, details, requires_acceptance)
                VALUES (:r, :t, :s, :d, :q) RETURNING id""",
                new MapSqlParameterSource("r", roadmapId).addValue("t", trigger).addValue("s", summary)
                        .addValue("d", json.toJsonb(details)).addValue("q", requiresAcceptance), UUID.class);
    }

    public List<ChangeRow> changes(UUID roadmapId) {
        return jdbc.query("SELECT * FROM plan_changes WHERE roadmap_id = :r ORDER BY created_at DESC", Map.of("r", roadmapId),
                (rs, i) -> change(rs));
    }

    public Optional<ChangeRow> pendingChange(UUID roadmapId) {
        return jdbc.query("""
                SELECT * FROM plan_changes WHERE roadmap_id = :r AND requires_acceptance AND accepted IS NULL
                ORDER BY created_at DESC LIMIT 1""", Map.of("r", roadmapId), (rs, i) -> change(rs)).stream().findFirst();
    }

    public Optional<ChangeRow> changeOwnedBy(UUID userId, UUID changeId) {
        return jdbc.query("""
                SELECT c.* FROM plan_changes c JOIN roadmaps r ON r.id = c.roadmap_id WHERE c.id = :id AND r.user_id = :u""",
                Map.of("id", changeId, "u", userId), (rs, i) -> change(rs)).stream().findFirst();
    }

    public void decide(UUID changeId, boolean accepted) {
        jdbc.update("UPDATE plan_changes SET accepted = :a, decided_at = now() WHERE id = :id",
                new MapSqlParameterSource("id", changeId).addValue("a", accepted));
    }

    /** An older undecided proposal is replaced by a newer one. */
    public void closePending(UUID roadmapId) {
        jdbc.update("""
                UPDATE plan_changes SET accepted = false, decided_at = now()
                WHERE roadmap_id = :r AND requires_acceptance AND accepted IS NULL""", Map.of("r", roadmapId));
    }
}
