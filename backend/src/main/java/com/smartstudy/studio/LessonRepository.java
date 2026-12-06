package com.smartstudy.studio;

import com.smartstudy.common.jdbc.JsonbSupport;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.JsonNode;

/** Lessons (curated, or private to the student who asked for them), generation jobs and reading progress. */
@Repository
public class LessonRepository {

    public record Lesson(UUID id, UUID conceptId, String level, String style, String origin, JsonNode content, String language,
                         String aiModel, String qualityStatus, UUID ownerUserId) {}

    public record Job(UUID id, UUID userId, UUID conceptId, String level, String style, String status, UUID lessonId, String errorCode,
                      String errorMessage) {}

    public record Progress(int lastBlockIndex, int checkpointsPassed, JsonNode controlCounts, boolean completed) {}

    private final NamedParameterJdbcTemplate jdbc;
    private final JsonbSupport json;

    public LessonRepository(NamedParameterJdbcTemplate jdbc, JsonbSupport json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    private Lesson lesson(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new Lesson(rs.getObject("id", UUID.class), rs.getObject("concept_id", UUID.class), rs.getString("level"), rs.getString("style"),
                rs.getString("origin"), json.read(rs, "content", JsonNode.class), rs.getString("language"), rs.getString("ai_model"),
                rs.getString("quality_status"), rs.getObject("owner_user_id", UUID.class));
    }

    public Optional<Lesson> curated(UUID conceptId) {
        return jdbc.query("SELECT * FROM lessons WHERE concept_id = :c AND origin = 'CURATED' AND quality_status <> 'HIDDEN' ORDER BY created_at LIMIT 1",
                Map.of("c", conceptId), (rs, i) -> lesson(rs)).stream().findFirst();
    }

    public Optional<Lesson> aiLesson(UUID userId, UUID conceptId, String level, String style) {
        return jdbc.query("""
                SELECT * FROM lessons WHERE concept_id = :c AND owner_user_id = :u AND origin = 'AI' AND level = :l AND style = :s
                  AND quality_status <> 'HIDDEN' ORDER BY created_at DESC LIMIT 1""",
                Map.of("c", conceptId, "u", userId, "l", level, "s", style), (rs, i) -> lesson(rs)).stream().findFirst();
    }

    /** A lesson the student may open: curated, or one of their own. */
    public Optional<Lesson> visible(UUID userId, UUID lessonId) {
        return jdbc.query("SELECT * FROM lessons WHERE id = :id AND (origin = 'CURATED' OR owner_user_id = :u)",
                Map.of("id", lessonId, "u", userId), (rs, i) -> lesson(rs)).stream().findFirst();
    }

    public Optional<Lesson> byStableKey(UUID userId, String key) {
        return jdbc.query("SELECT * FROM lessons WHERE stable_key = :k AND owner_user_id = :u", Map.of("k", key, "u", userId),
                (rs, i) -> lesson(rs)).stream().findFirst();
    }

    public UUID insert(UUID conceptId, String level, String style, String origin, UUID owner, JsonNode content, String model, String promptVersion,
                       String stableKey) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO lessons (id, concept_id, level, style, origin, content, ai_model, prompt_version, owner_user_id, stable_key)
                VALUES (:id, :c, :l, :s, :o, :content, :m, :p, :u, :k)""",
                new MapSqlParameterSource().addValue("id", id).addValue("c", conceptId).addValue("l", level).addValue("s", style)
                        .addValue("o", origin).addValue("content", json.toJsonb(content)).addValue("m", model).addValue("p", promptVersion)
                        .addValue("u", owner).addValue("k", stableKey));
        return id;
    }

    public boolean report(UUID lessonId) {
        return jdbc.update("""
                UPDATE lessons SET report_count = report_count + 1,
                  quality_status = CASE WHEN report_count + 1 >= 3 AND origin <> 'CURATED' THEN 'REPORTED' ELSE quality_status END
                WHERE id = :id""", Map.of("id", lessonId)) > 0;
    }

    // ------------------------------------------------------------------ jobs

    private Job job(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new Job(rs.getObject("id", UUID.class), rs.getObject("user_id", UUID.class), rs.getObject("concept_id", UUID.class),
                rs.getString("level"), rs.getString("style"), rs.getString("status"), rs.getObject("lesson_id", UUID.class),
                rs.getString("error_code"), rs.getString("error_message"));
    }

    public Optional<Job> activeJob(UUID userId, UUID conceptId, String level, String style) {
        return jdbc.query("""
                SELECT * FROM lesson_jobs WHERE user_id = :u AND concept_id = :c AND level = :l AND style = :s
                  AND status IN ('QUEUED', 'GENERATING') AND created_at > now() - interval '10 minutes' ORDER BY created_at DESC LIMIT 1""",
                Map.of("u", userId, "c", conceptId, "l", level, "s", style), (rs, i) -> job(rs)).stream().findFirst();
    }

    public Optional<Job> job(UUID userId, UUID jobId) {
        return jdbc.query("SELECT * FROM lesson_jobs WHERE id = :id AND user_id = :u", Map.of("id", jobId, "u", userId), (rs, i) -> job(rs))
                .stream().findFirst();
    }

    public UUID createJob(UUID userId, UUID conceptId, String level, String style) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO lesson_jobs (id, user_id, concept_id, level, style) VALUES (:id, :u, :c, :l, :s)",
                Map.of("id", id, "u", userId, "c", conceptId, "l", level, "s", style));
        return id;
    }

    public void jobGenerating(UUID id) {
        jdbc.update("UPDATE lesson_jobs SET status = 'GENERATING' WHERE id = :id", Map.of("id", id));
    }

    public void jobReady(UUID id, UUID lessonId) {
        jdbc.update("UPDATE lesson_jobs SET status = 'READY', lesson_id = :l, finished_at = now() WHERE id = :id", Map.of("id", id, "l", lessonId));
    }

    public void jobFailed(UUID id, String code, String message) {
        jdbc.update("UPDATE lesson_jobs SET status = 'FAILED', error_code = :c, error_message = :m, finished_at = now() WHERE id = :id",
                new MapSqlParameterSource("id", id).addValue("c", code).addValue("m", message == null ? null : message.substring(0, Math.min(300, message.length()))));
    }

    // ------------------------------------------------------------------ progress

    public Optional<Progress> progress(UUID userId, UUID lessonId) {
        return jdbc.query("SELECT * FROM lesson_progress WHERE user_id = :u AND lesson_id = :l", Map.of("u", userId, "l", lessonId),
                (rs, i) -> new Progress(rs.getInt("last_block_index"), rs.getInt("checkpoints_passed"), json.read(rs, "control_counts", JsonNode.class),
                        rs.getTimestamp("completed_at") != null)).stream().findFirst();
    }

    public void saveProgress(UUID userId, UUID lessonId, int lastBlock, int checkpoints, boolean completed, Map<String, Integer> controlCounts) {
        jdbc.update("""
                INSERT INTO lesson_progress (user_id, lesson_id, last_block_index, checkpoints_passed, control_counts, completed_at)
                VALUES (:u, :l, :b, :cp, :cc, CASE WHEN :done THEN now() END)
                ON CONFLICT (user_id, lesson_id) DO UPDATE SET last_block_index = GREATEST(lesson_progress.last_block_index, :b),
                  checkpoints_passed = GREATEST(lesson_progress.checkpoints_passed, :cp),
                  control_counts = CASE WHEN :hasCc THEN :cc ELSE lesson_progress.control_counts END,
                  completed_at = COALESCE(lesson_progress.completed_at, CASE WHEN :done THEN now() END), updated_at = now()""",
                new MapSqlParameterSource().addValue("u", userId).addValue("l", lessonId).addValue("b", lastBlock).addValue("cp", checkpoints)
                        .addValue("cc", json.toJsonb(controlCounts == null ? Map.of() : controlCounts)).addValue("hasCc", controlCounts != null)
                        .addValue("done", completed));
    }

    public Optional<Instant> lastOpened(UUID userId, UUID conceptId) {
        return jdbc.query("""
                SELECT max(p.updated_at) FROM lesson_progress p JOIN lessons l ON l.id = p.lesson_id WHERE p.user_id = :u AND l.concept_id = :c""",
                Map.of("u", userId, "c", conceptId), (rs, i) -> rs.getTimestamp(1) == null ? null : rs.getTimestamp(1).toInstant()).stream()
                .filter(java.util.Objects::nonNull).findFirst();
    }
}
