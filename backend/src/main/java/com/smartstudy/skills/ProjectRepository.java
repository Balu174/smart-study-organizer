package com.smartstudy.skills;

import com.smartstudy.common.jdbc.JsonbSupport;
import com.smartstudy.skills.SkillDtos.Submission;
import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import tools.jackson.core.type.TypeReference;

/** Practical projects and their milestones. Every query is scoped to the owner. */
@Repository
public class ProjectRepository {

    public record ProjectRow(UUID id, UUID userId, UUID goalId, String templateKey, String title, String description,
                             String status, int version, Instant createdAt) {}

    /** Self-check state is kept in {@code feedback}: {@code {"source":"SELF","checkedItems":[0,2]}}. */
    public record Feedback(String source, List<Integer> checkedItems) {}

    public record MilestoneRow(UUID id, UUID projectId, int orderIndex, String title, String description, List<String> checklist,
                               List<UUID> linkedConceptIds, int minutes, String status, Submission submission, Feedback feedback,
                               Instant submittedAt, Instant completedAt) {}

    public record NewMilestone(String title, String description, List<String> checklist, List<UUID> linkedConceptIds, int minutes) {}

    private static final TypeReference<List<String>> STRINGS = new TypeReference<>() {};

    private final NamedParameterJdbcTemplate jdbc;
    private final JsonbSupport json;

    public ProjectRepository(NamedParameterJdbcTemplate jdbc, JsonbSupport json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    private static ProjectRow project(ResultSet rs) throws SQLException {
        return new ProjectRow(rs.getObject("id", UUID.class), rs.getObject("user_id", UUID.class), rs.getObject("goal_id", UUID.class),
                rs.getString("template_key"), rs.getString("title"), rs.getString("description"), rs.getString("status"),
                rs.getInt("version"), rs.getTimestamp("created_at").toInstant());
    }

    private MilestoneRow milestone(ResultSet rs) throws SQLException {
        Array ids = rs.getArray("linked_concept_ids");
        var submitted = rs.getTimestamp("submitted_at");
        var completed = rs.getTimestamp("completed_at");
        List<String> checklist = json.read(rs, "acceptance_checklist", STRINGS);
        return new MilestoneRow(rs.getObject("id", UUID.class), rs.getObject("project_id", UUID.class), rs.getInt("order_index"),
                rs.getString("title"), rs.getString("description"), checklist == null ? List.of() : checklist,
                ids == null ? List.of() : List.of((UUID[]) ids.getArray()), rs.getInt("estimated_minutes"), rs.getString("status"),
                json.read(rs, "submission", Submission.class), json.read(rs, "feedback", Feedback.class),
                submitted == null ? null : submitted.toInstant(), completed == null ? null : completed.toInstant());
    }

    public List<ProjectRow> list(UUID userId, UUID goalId) {
        return jdbc.query("""
                SELECT * FROM projects WHERE user_id = :u AND (CAST(:g AS uuid) IS NULL OR goal_id = :g)
                ORDER BY CASE status WHEN 'ACTIVE' THEN 0 WHEN 'COMPLETED' THEN 1 ELSE 2 END, created_at DESC""",
                new MapSqlParameterSource("u", userId).addValue("g", goalId), (rs, i) -> project(rs));
    }

    public Optional<ProjectRow> find(UUID userId, UUID id) {
        return jdbc.query("SELECT * FROM projects WHERE id = :id AND user_id = :u", Map.of("id", id, "u", userId), (rs, i) -> project(rs))
                .stream().findFirst();
    }

    public Optional<ProjectRow> forGoalAndTemplate(UUID userId, UUID goalId, String templateKey) {
        return jdbc.query("""
                SELECT * FROM projects WHERE user_id = :u AND goal_id = :g AND template_key = :k AND status <> 'ARCHIVED'
                ORDER BY created_at LIMIT 1""", Map.of("u", userId, "g", goalId, "k", templateKey), (rs, i) -> project(rs))
                .stream().findFirst();
    }

    public UUID insert(UUID userId, UUID goalId, String templateKey, String title, String description, List<NewMilestone> milestones) {
        UUID id = jdbc.queryForObject("""
                INSERT INTO projects (user_id, goal_id, template_key, title, description)
                VALUES (:u, :g, :k, :t, :d) RETURNING id""",
                new MapSqlParameterSource("u", userId).addValue("g", goalId).addValue("k", templateKey).addValue("t", title)
                        .addValue("d", description), UUID.class);
        for (int i = 0; i < milestones.size(); i++) {
            NewMilestone m = milestones.get(i);
            jdbc.update("""
                    INSERT INTO project_milestones (project_id, order_index, title, description, acceptance_checklist,
                        linked_concept_ids, estimated_minutes)
                    VALUES (:p, :o, :t, :d, :c, :ids, :m)""",
                    new MapSqlParameterSource("p", id).addValue("o", i).addValue("t", m.title()).addValue("d", m.description())
                            .addValue("c", json.toJsonb(m.checklist())).addValue("ids", m.linkedConceptIds().toArray(UUID[]::new))
                            .addValue("m", m.minutes()));
        }
        return id;
    }

    public List<MilestoneRow> milestones(UUID projectId) {
        return jdbc.query("SELECT * FROM project_milestones WHERE project_id = :p ORDER BY order_index", Map.of("p", projectId),
                (rs, i) -> milestone(rs));
    }

    /** Milestones of the goal's active projects (for scheduling). */
    public List<MilestoneRow> milestonesOfGoal(UUID userId, UUID goalId) {
        return jdbc.query("""
                SELECT m.* FROM project_milestones m JOIN projects p ON p.id = m.project_id
                WHERE p.user_id = :u AND p.goal_id = :g AND p.status = 'ACTIVE' ORDER BY p.created_at, m.order_index""",
                Map.of("u", userId, "g", goalId), (rs, i) -> milestone(rs));
    }

    public Optional<MilestoneRow> milestone(UUID userId, UUID projectId, UUID milestoneId) {
        return jdbc.query("""
                SELECT m.* FROM project_milestones m JOIN projects p ON p.id = m.project_id
                WHERE m.id = :m AND p.id = :p AND p.user_id = :u""", Map.of("m", milestoneId, "p", projectId, "u", userId),
                (rs, i) -> milestone(rs)).stream().findFirst();
    }

    public void submit(UUID milestoneId, Submission s) {
        jdbc.update("""
                UPDATE project_milestones SET submission = :s, submitted_at = now(),
                    status = CASE WHEN status = 'COMPLETED' THEN status ELSE 'SUBMITTED' END, updated_at = now()
                WHERE id = :id""", new MapSqlParameterSource("id", milestoneId).addValue("s", json.toJsonb(s)));
    }

    public void saveSelfCheck(UUID milestoneId, List<Integer> checked) {
        jdbc.update("UPDATE project_milestones SET feedback = :f, updated_at = now() WHERE id = :id",
                new MapSqlParameterSource("id", milestoneId).addValue("f", json.toJsonb(new Feedback("SELF", checked))));
    }

    /** Returns true only for the call that actually completed it (so XP/evidence can be awarded exactly once later). */
    public boolean complete(UUID milestoneId) {
        return jdbc.update("""
                UPDATE project_milestones SET status = 'COMPLETED', completed_at = now(), updated_at = now()
                WHERE id = :id AND status <> 'COMPLETED'""", Map.of("id", milestoneId)) == 1;
    }

    public void setStatus(UUID userId, UUID id, String status) {
        jdbc.update("UPDATE projects SET status = :s, version = version + 1, updated_at = now() WHERE id = :id AND user_id = :u",
                Map.of("id", id, "u", userId, "s", status));
    }

    public void delete(UUID userId, UUID id) {
        jdbc.update("DELETE FROM projects WHERE id = :id AND user_id = :u", Map.of("id", id, "u", userId));
    }
}
