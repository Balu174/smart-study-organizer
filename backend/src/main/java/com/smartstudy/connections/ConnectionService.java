package com.smartstudy.connections;

import com.smartstudy.academic.CurriculumAccess;
import com.smartstudy.ai.AiFeature;
import com.smartstudy.ai.AiGateway;
import com.smartstudy.ai.AiRequest;
import com.smartstudy.ai.PromptTemplates;
import com.smartstudy.common.exception.NotFoundException;
import jakarta.validation.constraints.NotNull;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * "Connect your learning" (M.21): curated links from a subject's category to skill tracks, plus AI suggestions
 * stored per student. Connections are only pointers: they never change mastery in either section.
 */
@Service
public class ConnectionService {

    public record ConnectionDto(UUID id, String source, String relation, String rationale, UUID trackId, String trackTitle,
                                UUID subjectId) {}

    public record SuggestRequest(@NotNull UUID subjectId) {}

    public record Suggestions(List<Suggestion> suggestions) {}

    public record Suggestion(String trackId, String relation, String rationale) {}

    private final NamedParameterJdbcTemplate jdbc;
    private final CurriculumAccess access;
    private final AiGateway gateway;
    private final PromptTemplates prompts;

    public ConnectionService(NamedParameterJdbcTemplate jdbc, CurriculumAccess access, AiGateway gateway, PromptTemplates prompts) {
        this.jdbc = jdbc;
        this.access = access;
        this.gateway = gateway;
        this.prompts = prompts;
    }

    public List<ConnectionDto> forSubject(UUID me, UUID subjectId) {
        access.readableBySubject(me, subjectId);
        String category = category(subjectId);
        return jdbc.query("""
                SELECT cc.id, cc.source, cc.relation, cc.rationale, t.id AS track_id, t.title, cc.academic_subject_id
                FROM concept_connections cc JOIN skill_tracks t ON t.id = cc.skill_track_id
                WHERE cc.skill_track_id IS NOT NULL AND (t.curated OR t.owner_user_id = :me)
                  AND ((cc.source = 'CURATED' AND cc.academic_subject_category = :cat)
                    OR (cc.source = 'AI_SUGGESTED' AND cc.user_id = :me AND cc.academic_subject_id = :s))
                ORDER BY cc.source, t.title""", Map.of("me", me, "cat", category, "s", subjectId),
                (rs, i) -> new ConnectionDto(rs.getObject("id", UUID.class), rs.getString("source"), rs.getString("relation"),
                        rs.getString("rationale"), rs.getObject("track_id", UUID.class), rs.getString("title"),
                        rs.getObject("academic_subject_id", UUID.class)));
    }

    /** FAST model picks from the visible tracks only; unknown ids are discarded. Stored as suggestions. */
    @Transactional
    public List<ConnectionDto> suggest(UUID me, UUID subjectId) {
        access.readableBySubject(me, subjectId);
        String subject = jdbc.queryForObject("SELECT name FROM subjects WHERE id = :s", Map.of("s", subjectId), String.class);
        String topics = String.join("; ", jdbc.queryForList("""
                SELECT c.title FROM concepts c JOIN units u ON u.id = c.unit_id WHERE u.subject_id = :s
                ORDER BY u.order_index, c.order_index LIMIT 25""", Map.of("s", subjectId), String.class));
        Map<String, String> tracks = new HashMap<>();
        StringBuilder list = new StringBuilder();
        jdbc.query("SELECT id, title FROM skill_tracks WHERE curated OR owner_user_id = :me ORDER BY title",
                Map.of("me", me), rs -> {
                    tracks.put(rs.getString("id"), rs.getString("title"));
                    list.append(rs.getString("id")).append(" | ").append(rs.getString("title")).append('\n');
                });
        String system = prompts.render("connections", Map.of("subject", subject, "topics", topics.isEmpty() ? "(none added yet)" : topics,
                "tracks", list.toString()));
        Suggestions out = gateway.completeJson(AiRequest.of(AiFeature.MAPPING, me, AiRequest.Tier.FAST, system, "Suggest connections.", 1200, true),
                Suggestions.class);
        String category = category(subjectId);
        int saved = 0;
        for (Suggestion s : out.suggestions() == null ? List.<Suggestion>of() : out.suggestions()) {
            if (saved == 4 || s.trackId() == null || !tracks.containsKey(s.trackId()) || s.rationale() == null || s.rationale().isBlank()
                    || s.relation() == null || !List.of("APPLIES", "RELATED", "BUILDS_ON").contains(s.relation())) {
                continue;
            }
            jdbc.update("""
                    INSERT INTO concept_connections (academic_subject_category, academic_subject_id, skill_track_id, relation, rationale, source, user_id)
                    VALUES (:cat, :s, CAST(:t AS uuid), :rel, :why, 'AI_SUGGESTED', :me)
                    ON CONFLICT (user_id, academic_subject_id, skill_track_id) WHERE source = 'AI_SUGGESTED'
                    DO UPDATE SET rationale = EXCLUDED.rationale, relation = EXCLUDED.relation""",
                    new MapSqlParameterSource("cat", category).addValue("s", subjectId).addValue("t", s.trackId())
                            .addValue("rel", s.relation()).addValue("why", s.rationale().strip().substring(0, Math.min(400, s.rationale().strip().length())))
                            .addValue("me", me));
            saved++;
        }
        return forSubject(me, subjectId);
    }

    /** Dismiss one of the student's own AI suggestions. Curated connections cannot be removed. */
    public void dismiss(UUID me, UUID id) {
        if (jdbc.update("DELETE FROM concept_connections WHERE id = :id AND user_id = :me AND source = 'AI_SUGGESTED'",
                Map.of("id", id, "me", me)) == 0) {
            throw new NotFoundException("The suggestion");
        }
    }

    private String category(UUID subjectId) {
        List<String> c = jdbc.queryForList("SELECT subject_category FROM subjects WHERE id = :s", Map.of("s", subjectId), String.class);
        if (c.isEmpty()) {
            throw new NotFoundException("The subject");
        }
        return c.getFirst();
    }
}
