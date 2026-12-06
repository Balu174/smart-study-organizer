package com.smartstudy.seed;

import com.smartstudy.common.jdbc.JsonbSupport;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Loads the curated lessons and practice questions (Python Fundamentals, Excel for Finance) from {@code seed/studio-content.json}.
 * Runs after {@link SeedLoader} (the concepts must exist). Idempotent: matched by stable key, so a restart updates instead of duplicating.
 * Curated questions are PUBLIC_CURATED (no owner); a lesson's check questions are written as {@code questionKey} and resolved to ids here.
 */
@Component
@Order(20)
public class StudioSeedLoader implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(StudioSeedLoader.class);

    private final NamedParameterJdbcTemplate jdbc;
    private final JsonMapper mapper;
    private final JsonbSupport json;

    public StudioSeedLoader(NamedParameterJdbcTemplate jdbc, JsonMapper mapper, JsonbSupport json) {
        this.jdbc = jdbc;
        this.mapper = mapper;
        this.json = json;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) throws IOException {
        JsonNode file;
        try (InputStream in = new ClassPathResource("seed/studio-content.json").getInputStream()) {
            file = mapper.readTree(in);
        }
        Map<String, UUID> questionIds = new HashMap<>();
        int questions = 0;
        for (JsonNode q : file.path("questions")) {
            UUID id = loadQuestion(q);
            if (id != null) {
                questionIds.put("q-" + q.path("key").asString(""), id);
                questionIds.put(q.path("key").asString(""), id);
                questions++;
            }
        }
        int lessons = 0;
        for (JsonNode l : file.path("lessons")) {
            lessons += loadLesson(l, questionIds) ? 1 : 0;
        }
        log.info("Studio content: {} curated questions, {} curated lessons.", questions, lessons);
    }

    private UUID concept(String key) {
        return jdbc.queryForList("SELECT id FROM concepts WHERE stable_key = :k", Map.of("k", key), UUID.class).stream().findFirst().orElse(null);
    }

    private UUID loadQuestion(JsonNode q) {
        UUID conceptId = concept(q.path("concept").asString(""));
        if (conceptId == null) {
            log.warn("Studio seed: concept {} not found, skipping question {}", q.path("concept").asString(""), q.path("key").asString(""));
            return null;
        }
        String type = q.path("type").asString("");
        MapSqlParameterSource p = new MapSqlParameterSource().addValue("key", q.path("key").asString("")).addValue("c", conceptId)
                .addValue("type", type).addValue("app", q.path("application").asBoolean(false)).addValue("marks", q.path("marks").asDouble(1))
                .addValue("diff", q.path("difficulty").asInt(2)).addValue("stem", q.path("stem").asString(""))
                .addValue("options", q.has("options") ? json.toJsonb(q.path("options")) : null)
                .addValue("key2", q.has("answerKey") ? json.toJsonb(q.path("answerKey")) : null)
                .addValue("rubric", q.has("rubric") ? json.toJsonb(q.path("rubric")) : null)
                .addValue("model", q.hasNonNull("modelAnswer") ? q.path("modelAnswer").asString("") : null)
                .addValue("expl", q.hasNonNull("explanation") ? q.path("explanation").asString("") : null)
                .addValue("hints", json.toJsonb(q.path("hints").isArray() ? q.path("hints") : mapper.createArrayNode()))
                .addValue("code", q.has("codeSpec") ? json.toJsonb(q.path("codeSpec")) : null);
        UUID id = jdbc.queryForObject("""
                INSERT INTO questions (origin, owner_user_id, visibility, domain, subject_id, unit_id, skill_track_id, primary_concept_id, question_type,
                    cognitive_level, is_application, marks, difficulty, stem_md, options, answer_key, rubric, model_answer_md, explanation_md, hints,
                    code_spec, verified, stable_key)
                SELECT 'CURATED', NULL, 'PUBLIC_CURATED', c.domain, NULL, c.unit_id, c.skill_track_id, c.id, :type,
                    CASE WHEN :app THEN 'APPLY' ELSE 'UNDERSTAND' END, :app, :marks, :diff, :stem, :options, :key2, :rubric, :model, :expl, :hints,
                    :code, true, :key
                FROM concepts c WHERE c.id = :c
                ON CONFLICT (stable_key) DO UPDATE SET stem_md = EXCLUDED.stem_md, options = EXCLUDED.options, answer_key = EXCLUDED.answer_key,
                    rubric = EXCLUDED.rubric, model_answer_md = EXCLUDED.model_answer_md, explanation_md = EXCLUDED.explanation_md,
                    hints = EXCLUDED.hints, code_spec = EXCLUDED.code_spec, marks = EXCLUDED.marks, difficulty = EXCLUDED.difficulty,
                    is_application = EXCLUDED.is_application, updated_at = now()
                RETURNING id""", p, UUID.class);
        jdbc.update("INSERT INTO question_concepts (question_id, concept_id, confidence, confirmed) VALUES (:q, :c, 1, true) ON CONFLICT DO NOTHING",
                Map.of("q", id, "c", conceptId));
        return id;
    }

    private boolean loadLesson(JsonNode l, Map<String, UUID> questionIds) {
        UUID conceptId = concept(l.path("concept").asString(""));
        if (conceptId == null) {
            return false;
        }
        ArrayNode blocks = mapper.createArrayNode();
        for (JsonNode b : l.path("blocks")) {
            if (b.path("type").asString("").equals("CHECK_QUESTION") && b.hasNonNull("questionKey")) {
                UUID qid = questionIds.get(b.path("questionKey").asString(""));
                if (qid == null) {
                    throw new IllegalStateException("Studio seed: lesson " + l.path("key").asString("") + " refers to an unknown question "
                            + b.path("questionKey").asString(""));
                }
                blocks.add(mapper.createObjectNode().put("type", "CHECK_QUESTION").put("questionId", qid.toString()));
            } else {
                blocks.add(b);
            }
        }
        ObjectNode content = mapper.createObjectNode();
        content.set("blocks", blocks);
        jdbc.update("""
                INSERT INTO lessons (concept_id, level, style, origin, content, stable_key)
                VALUES (:c, :l, :s, 'CURATED', :content, :key)
                ON CONFLICT (stable_key) DO UPDATE SET content = EXCLUDED.content, version = lessons.version + 1
                  WHERE lessons.content IS DISTINCT FROM EXCLUDED.content""",
                new MapSqlParameterSource().addValue("c", conceptId).addValue("l", l.path("level").asString("BEGINNER"))
                        .addValue("s", l.path("style").asString("BALANCED")).addValue("content", json.toJsonb(content))
                        .addValue("key", l.path("key").asString("")));
        return true;
    }
}
