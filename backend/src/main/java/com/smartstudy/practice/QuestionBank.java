package com.smartstudy.practice;

import com.smartstudy.common.jdbc.JsonbSupport;
import com.smartstudy.practice.eval.QuestionSpec;
import com.smartstudy.studio.ConceptInfo;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Loads questions for practice (the student's own + curated), builds the answer-free view the screen gets, and stores AI questions. */
@Repository
public class QuestionBank {

    public record Row(UUID id, String type, String stem, double marks, boolean application, int difficulty, UUID conceptId, UUID subjectId,
                      UUID unitId, UUID trackId, String origin, Integer examYear, JsonNode options, JsonNode answerKey, JsonNode rubric,
                      String modelAnswer, String explanation, JsonNode hints, JsonNode codeSpec) {
        public QuestionSpec spec() {
            return new QuestionSpec(id, type, marks, application, options, answerKey, rubric, modelAnswer, explanation, hints, codeSpec);
        }
    }

    private final NamedParameterJdbcTemplate jdbc;
    private final JsonbSupport json;
    private final JsonMapper mapper;

    public QuestionBank(NamedParameterJdbcTemplate jdbc, JsonbSupport json, JsonMapper mapper) {
        this.jdbc = jdbc;
        this.json = json;
        this.mapper = mapper;
    }

    private Row row(java.sql.ResultSet rs) throws java.sql.SQLException {
        java.math.BigDecimal marks = rs.getBigDecimal("marks");
        return new Row(rs.getObject("id", UUID.class), rs.getString("question_type"), rs.getString("stem_md"),
                marks == null ? 1.0 : marks.doubleValue(), rs.getBoolean("is_application"),
                rs.getObject("difficulty", Integer.class) == null ? 2 : rs.getInt("difficulty"), rs.getObject("primary_concept_id", UUID.class),
                rs.getObject("subject_id", UUID.class), rs.getObject("unit_id", UUID.class), rs.getObject("skill_track_id", UUID.class),
                rs.getString("origin"), rs.getObject("exam_year", Integer.class), json.read(rs, "options", JsonNode.class),
                json.read(rs, "answer_key", JsonNode.class), json.read(rs, "rubric", JsonNode.class), rs.getString("model_answer_md"),
                rs.getString("explanation_md"), json.read(rs, "hints", JsonNode.class), json.read(rs, "code_spec", JsonNode.class));
    }

    private static final String VISIBLE = "(q.owner_user_id = :u OR q.visibility = 'PUBLIC_CURATED')";

    /** The requested questions the student may see, in the requested order; unknown or foreign ids are dropped. */
    public List<Row> load(UUID userId, Collection<UUID> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        Map<UUID, Row> found = new LinkedHashMap<>();
        jdbc.query("SELECT q.* FROM questions q WHERE q.id IN (:ids) AND " + VISIBLE,
                new MapSqlParameterSource("ids", ids).addValue("u", userId), rs -> {
                    Row r = row(rs);
                    found.put(r.id(), r);
                });
        List<Row> out = new ArrayList<>();
        for (UUID id : ids) {
            if (found.containsKey(id)) {
                out.add(found.get(id));
            }
        }
        return out;
    }

    public Row require(UUID userId, UUID id) {
        return load(userId, List.of(id)).stream().findFirst().orElseThrow(() -> new com.smartstudy.common.exception.NotFoundException("The question"));
    }

    /** Candidate questions for a concept the student may practise. */
    public List<Row> forConcepts(UUID userId, Collection<UUID> conceptIds) {
        if (conceptIds.isEmpty()) {
            return List.of();
        }
        return jdbc.query("""
                SELECT DISTINCT q.* FROM questions q
                WHERE (q.primary_concept_id IN (:c)
                   OR EXISTS (SELECT 1 FROM question_concepts qc WHERE qc.question_id = q.id AND qc.concept_id IN (:c)))
                  AND """ + VISIBLE + " ORDER BY q.difficulty, q.stable_key NULLS LAST, q.created_at",
                new MapSqlParameterSource("c", conceptIds).addValue("u", userId), (rs, i) -> row(rs));
    }

    public List<Row> forSubject(UUID userId, UUID subjectId, boolean pyqOnly) {
        return jdbc.query("SELECT q.* FROM questions q WHERE q.subject_id = :s AND " + VISIBLE
                        + (pyqOnly ? " AND q.origin = 'PREVIOUS_YEAR'" : "") + " ORDER BY q.created_at",
                Map.of("s", subjectId, "u", userId), (rs, i) -> row(rs));
    }

    /** Question ids the student answered in the last {@code hours} hours (to avoid immediate repeats). */
    public java.util.Set<UUID> recentlySeen(UUID userId, int hours) {
        return new java.util.HashSet<>(jdbc.queryForList("SELECT DISTINCT question_id FROM attempts WHERE user_id = :u AND submitted AND created_at > now() - make_interval(hours => :h)",
                Map.of("u", userId, "h", hours), UUID.class));
    }

    public java.util.Set<UUID> everSeen(UUID userId, Collection<UUID> ids) {
        if (ids.isEmpty()) {
            return java.util.Set.of();
        }
        return new java.util.HashSet<>(jdbc.queryForList("SELECT DISTINCT question_id FROM attempts WHERE user_id = :u AND submitted AND question_id IN (:ids)",
                new MapSqlParameterSource("u", userId).addValue("ids", ids), UUID.class));
    }

    /** The concept ids a question teaches (primary first). */
    public List<UUID> conceptsOf(UUID questionId) {
        return jdbc.queryForList("""
                SELECT c FROM (SELECT primary_concept_id AS c, 0 AS o FROM questions WHERE id = :q AND primary_concept_id IS NOT NULL
                               UNION SELECT concept_id, 1 FROM question_concepts WHERE question_id = :q) x ORDER BY o""",
                Map.of("q", questionId), UUID.class);
    }

    public boolean report(UUID questionId) {
        return jdbc.update("UPDATE questions SET report_count = report_count + 1 WHERE id = :id", Map.of("id", questionId)) > 0;
    }

    // ------------------------------------------------------------------ view for the screen (never contains the answer)

    /** The question as the student's screen needs it: no answer key, no misconception tags, no hidden tests, no model answer. */
    public Map<String, Object> view(Row q, UUID viewerId) {
        Map<String, Object> v = new LinkedHashMap<>();
        v.put("id", q.id());
        v.put("type", q.type());
        v.put("stem", q.stem());
        v.put("marks", q.marks());
        v.put("application", q.application());
        v.put("conceptId", q.conceptId());
        v.put("hintCount", q.hints() == null || !q.hints().isArray() ? 0 : q.hints().size());
        if (q.options() != null && q.options().isArray()) {
            List<Map<String, Object>> opts = new ArrayList<>();
            q.options().forEach(o -> opts.add(Map.of("id", o.path("id").asString(""), "text", o.path("text").asString(""))));
            if (q.type().equals("ORDERING")) {
                java.util.Collections.shuffle(opts, new Random(q.id().getMostSignificantBits() ^ viewerId.getLeastSignificantBits()));
            }
            v.put("options", opts);
        }
        JsonNode key = q.answerKey();
        switch (q.type()) {
            case "FILL_BLANK" -> v.put("blanks", key == null ? 1 : Math.max(1, key.path("accepted").size()));
            case "NUMERICAL" -> {
                if (key != null && key.hasNonNull("unit")) {
                    v.put("unit", key.path("unit").asString(""));
                    v.put("requireUnit", key.path("requireUnit").asBoolean(false));
                }
            }
            case "MULTI_SELECT" -> v.put("multiple", true);
            case "SHORT_ANSWER", "LONG_ANSWER" -> v.put("hasRubric", q.rubric() != null && q.rubric().path("criteria").isArray());
            case "CODE" -> {
                JsonNode cs = q.codeSpec() == null ? mapper.createObjectNode() : q.codeSpec();
                Map<String, Object> code = new LinkedHashMap<>();
                code.put("language", cs.path("language").asString("python"));
                code.put("starter", cs.path("starter").asString(""));
                List<Map<String, Object>> tests = new ArrayList<>();
                for (JsonNode t : cs.path("tests")) {
                    if (!t.path("hidden").asBoolean(false)) {
                        tests.add(Map.of("id", t.path("id").asString(""), "input", t.path("input").asString(""), "expected", t.path("expected").asString("")));
                    }
                }
                code.put("visibleTests", tests);
                code.put("hiddenTestCount", (int) cs.path("tests").valueStream().filter(t -> t.path("hidden").asBoolean(false)).count());
                List<Map<String, String>> checks = new ArrayList<>();
                for (JsonNode c : cs.path("selfCheck")) {
                    checks.add(Map.of("id", c.path("id").asString(""), "text", c.path("text").asString("")));
                }
                code.put("selfCheck", checks);
                v.put("code", code);
            }
            default -> { }
        }
        return v;
    }

    // ------------------------------------------------------------------ AI-created questions (private to the student)

    /** Converts one AI question (prompt shape) into a stored, private AI_GENERATED question. Throws IllegalArgumentException when malformed. */
    public UUID insertAi(UUID userId, ConceptInfo concept, JsonNode q, String model) {
        String type = q.path("type").asString("");
        String stem = q.path("stem").asString("");
        if (stem.isBlank() || stem.length() > 4000) {
            throw new IllegalArgumentException("question stem is missing");
        }
        Object options = null;
        Object key;
        JsonNode correct = q.path("correct");
        switch (type) {
            case "MCQ" -> {
                JsonNode opts = q.path("options");
                if (!opts.isArray() || opts.size() < 3 || opts.size() > 6 || !correct.isArray() || correct.size() != 1) {
                    throw new IllegalArgumentException("an MCQ needs 3-6 options and exactly one correct id");
                }
                boolean found = false;
                for (JsonNode o : opts) {
                    found |= o.path("id").asString("").equals(correct.get(0).asString(""));
                    if (o.path("text").asString("").isBlank()) {
                        throw new IllegalArgumentException("an option has no text");
                    }
                }
                if (!found) {
                    throw new IllegalArgumentException("the correct id is not one of the options");
                }
                options = opts;
                key = Map.of("correct", correct);
            }
            case "TRUE_FALSE" -> {
                if (!correct.isBoolean()) {
                    throw new IllegalArgumentException("a true/false question needs correct = true or false");
                }
                options = List.of(Map.of("id", "true", "text", "True"), Map.of("id", "false", "text", "False"));
                key = Map.of("correct", correct.asBoolean());
            }
            case "FILL_BLANK" -> {
                if (!correct.isArray() || correct.isEmpty() || !correct.get(0).isArray() || correct.get(0).isEmpty()) {
                    throw new IllegalArgumentException("a fill-in-the-blank needs a list of accepted answers per blank");
                }
                key = Map.of("accepted", correct);
            }
            case "NUMERICAL" -> {
                if (!correct.has("value") || !correct.path("value").isNumber()) {
                    throw new IllegalArgumentException("a numerical question needs correct.value");
                }
                Map<String, Object> k = new LinkedHashMap<>();
                k.put("value", correct.path("value").asDouble());
                k.put("absTol", correct.path("absTol").asDouble(0));
                if (correct.hasNonNull("unit")) {
                    k.put("unit", correct.path("unit").asString(""));
                }
                key = k;
            }
            default -> throw new IllegalArgumentException("unsupported question type " + type);
        }
        String explanation = q.path("explanation").asString("");
        List<String> hints = new ArrayList<>();
        q.path("hints").forEach(h -> hints.add(h.asString("")));
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO questions (id, origin, owner_user_id, visibility, domain, subject_id, unit_id, skill_track_id, primary_concept_id,
                    question_type, cognitive_level, is_application, marks, difficulty, stem_md, options, answer_key, explanation_md, hints, created_by_model)
                VALUES (:id, 'AI_GENERATED', :u, 'PRIVATE', :domain, :subject, (SELECT unit_id FROM concepts WHERE id = :c), :track, :c,
                    :type, :level, :app, 1, :diff, :stem, :options, :key, :expl, :hints, :model)""",
                new MapSqlParameterSource().addValue("id", id).addValue("u", userId).addValue("domain", concept.domain())
                        .addValue("subject", concept.subjectId()).addValue("track", concept.trackId()).addValue("c", concept.id())
                        .addValue("type", type).addValue("level", q.path("application").asBoolean(false) ? "APPLY" : "UNDERSTAND")
                        .addValue("app", q.path("application").asBoolean(false))
                        .addValue("diff", Math.max(1, Math.min(5, q.path("difficulty").asInt(2))))
                        .addValue("stem", stem).addValue("options", json.toJsonb(options)).addValue("key", json.toJsonb(key))
                        .addValue("expl", explanation.isBlank() ? null : explanation).addValue("hints", json.toJsonb(hints)).addValue("model", model));
        jdbc.update("INSERT INTO question_concepts (question_id, concept_id, confidence, confirmed) VALUES (:q, :c, 1, true)",
                Map.of("q", id, "c", concept.id()));
        return id;
    }
}
