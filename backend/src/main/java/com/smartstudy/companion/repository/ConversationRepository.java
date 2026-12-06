package com.smartstudy.companion.repository;

import com.smartstudy.common.jdbc.JsonbSupport;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/** Conversations and messages. Every query is scoped to the owning user. */
@Repository
public class ConversationRepository {

    public record ConversationRow(UUID id, String domain, String contextType, UUID contextId, String title, Instant updatedAt) {}

    public record MessageRow(UUID id, String role, String content, String actionsJson, Instant createdAt) {}

    private final NamedParameterJdbcTemplate jdbc;
    private final JsonbSupport json;

    public ConversationRepository(NamedParameterJdbcTemplate jdbc, JsonbSupport json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    private static ConversationRow conv(java.sql.ResultSet rs, int i) throws java.sql.SQLException {
        return new ConversationRow(rs.getObject("id", UUID.class), rs.getString("domain"), rs.getString("context_type"),
                rs.getObject("context_id", UUID.class), rs.getString("title"), rs.getTimestamp("updated_at").toInstant());
    }

    public List<ConversationRow> list(UUID userId, String contextType, UUID contextId) {
        return jdbc.query("""
                SELECT * FROM conversations WHERE user_id = :u AND NOT archived
                  AND (CAST(:ct AS text) IS NULL OR context_type = :ct)
                  AND (CAST(:cid AS uuid) IS NULL OR context_id = :cid)
                ORDER BY updated_at DESC LIMIT 50""",
                new MapSqlParameterSource("u", userId).addValue("ct", contextType).addValue("cid", contextId),
                ConversationRepository::conv);
    }

    public Optional<ConversationRow> find(UUID userId, UUID id) {
        return jdbc.query("SELECT * FROM conversations WHERE id = :id AND user_id = :u",
                Map.of("id", id, "u", userId), ConversationRepository::conv).stream().findFirst();
    }

    public UUID create(UUID userId, String domain, String contextType, UUID contextId, String title) {
        return jdbc.queryForObject("""
                INSERT INTO conversations (user_id, domain, context_type, context_id, title)
                VALUES (:u, :d, :ct, :cid, :t) RETURNING id""",
                new MapSqlParameterSource("u", userId).addValue("d", domain).addValue("ct", contextType)
                        .addValue("cid", contextId).addValue("t", title), UUID.class);
    }

    public void setTitle(UUID id, String title) {
        jdbc.update("UPDATE conversations SET title = :t WHERE id = :id", Map.of("id", id, "t", title));
    }

    public int delete(UUID userId, UUID id) {
        return jdbc.update("DELETE FROM conversations WHERE id = :id AND user_id = :u", Map.of("id", id, "u", userId));
    }

    public List<MessageRow> messages(UUID conversationId) {
        return jdbc.query("SELECT id, role, content, actions::text AS actions, created_at FROM messages WHERE conversation_id = :c ORDER BY created_at, id",
                Map.of("c", conversationId), (rs, i) -> new MessageRow(rs.getObject("id", UUID.class), rs.getString("role"),
                        rs.getString("content"), rs.getString("actions"), rs.getTimestamp("created_at").toInstant()));
    }

    public int messageCount(UUID conversationId) {
        Integer n = jdbc.queryForObject("SELECT count(*) FROM messages WHERE conversation_id = :c", Map.of("c", conversationId), Integer.class);
        return n == null ? 0 : n;
    }

    public MessageRow addMessage(UUID conversationId, String role, String content, Object actions, int in, int out, String model) {
        UUID id = jdbc.queryForObject("""
                INSERT INTO messages (conversation_id, role, content, actions, input_tokens, output_tokens, model)
                VALUES (:c, :r, :t, :a, :in, :out, :m) RETURNING id""",
                new MapSqlParameterSource("c", conversationId).addValue("r", role).addValue("t", content)
                        .addValue("a", actions == null ? null : json.toJsonb(actions)).addValue("in", in)
                        .addValue("out", out).addValue("m", model), UUID.class);
        jdbc.update("UPDATE conversations SET updated_at = now() WHERE id = :c", Map.of("c", conversationId));
        return messages(conversationId).stream().filter(m -> m.id().equals(id)).findFirst().orElseThrow();
    }
}
