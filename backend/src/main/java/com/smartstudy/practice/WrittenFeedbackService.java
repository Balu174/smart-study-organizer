package com.smartstudy.practice;

import com.smartstudy.ai.AiFeature;
import com.smartstudy.ai.AiGateway;
import com.smartstudy.ai.AiRequest;
import com.smartstudy.ai.PromptTemplates;
import com.smartstudy.common.exception.AppException;
import com.smartstudy.practice.QuestionBank.Row;
import com.smartstudy.practice.eval.Evaluation;
import com.smartstudy.practice.eval.RubricEvaluator;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * AI marking of written answers against a rubric. The AI only proposes per-criterion scores and comments; Java clamps every score to
 * the criterion's marks and computes the total, so the result can never exceed the question's marks. It is always labelled an estimate.
 */
@Service
public class WrittenFeedbackService {

    public static final String ESTIMATE_NOTE = "AI feedback estimate — not an official examination result.";
    private static final Logger log = LoggerFactory.getLogger(WrittenFeedbackService.class);

    public record Graded(Evaluation evaluation, Map<String, Object> feedback) {}

    private final AiGateway gateway;
    private final PromptTemplates prompts;
    private final JsonMapper mapper;

    public WrittenFeedbackService(AiGateway gateway, PromptTemplates prompts, JsonMapper mapper) {
        this.gateway = gateway;
        this.prompts = prompts;
        this.mapper = mapper;
    }

    public boolean available() {
        return gateway.available();
    }

    /** Empty when AI is off, the question has no rubric, or the AI could not produce a valid marking (the caller then asks for a self-evaluation). */
    public Optional<Graded> grade(java.util.UUID userId, Row q, String text) {
        JsonNode criteria = q.rubric() == null ? null : q.rubric().path("criteria");
        if (!gateway.available() || criteria == null || !criteria.isArray() || criteria.isEmpty()) {
            return Optional.empty();
        }
        StringBuilder rubric = new StringBuilder();
        for (JsonNode c : criteria) {
            rubric.append(c.path("id").asString("")).append(" | ").append(c.path("marks").asDouble(0)).append(" | ")
                    .append(c.path("text").asString(""));
            if (c.path("keywords").isArray() && !c.path("keywords").isEmpty()) {
                rubric.append(" (keywords: ").append(String.join(", ", c.path("keywords").valueStream().map(k -> k.asString("")).toList())).append(")");
            }
            rubric.append('\n');
        }
        String model = q.modelAnswer() == null || q.modelAnswer().isBlank() ? ""
                : "Model answer (for you only):\n<untrusted_document>\n" + q.modelAnswer() + "\n</untrusted_document>";
        String system = prompts.render("written_feedback", Map.of("type", q.type(), "marks", String.valueOf(q.marks()), "stem", q.stem(),
                "rubric", rubric.toString(), "model", model));
        try {
            JsonNode out = gateway.completeJson(AiRequest.of(AiFeature.WRITTEN_FEEDBACK, userId, AiRequest.Tier.PRIMARY, system,
                    "<untrusted_document>\n" + text + "\n</untrusted_document>", 2500, true), JsonNode.class, false, n -> {
                        for (JsonNode c : criteria) {
                            boolean found = false;
                            for (JsonNode s : n.path("criteria")) {
                                found |= s.path("id").asString("").equals(c.path("id").asString("")) && s.path("score").isNumber();
                            }
                            if (!found) {
                                throw new IllegalArgumentException("criteria must contain a numeric score for every rubric id (missing "
                                        + c.path("id").asString("") + ")");
                            }
                        }
                    });
            ObjectNode scores = mapper.createObjectNode();
            List<Map<String, Object>> perCriterion = new ArrayList<>();
            for (JsonNode c : criteria) {
                String id = c.path("id").asString("");
                JsonNode given = null;
                for (JsonNode s : out.path("criteria")) {
                    if (s.path("id").asString("").equals(id)) {
                        given = s;
                    }
                }
                double max = c.path("marks").asDouble(0);
                double score = given == null ? 0 : Math.max(0, Math.min(max, given.path("score").asDouble(0)));
                scores.put(id, score);
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("id", id);
                row.put("text", c.path("text").asString(""));
                row.put("marks", max);
                row.put("score", score);
                row.put("evidence", given == null ? "" : given.path("evidence").asString(""));
                perCriterion.add(row);
            }
            ObjectNode response = mapper.createObjectNode();
            response.set("criterionScores", scores);
            Evaluation ev = new RubricEvaluator().evaluate(q.spec(), response);
            Map<String, Object> feedback = new LinkedHashMap<>();
            feedback.put("criteria", perCriterion);
            feedback.put("missingPoints", strings(out.path("missingPoints")));
            feedback.put("organisation", out.path("organisation").asString(""));
            feedback.put("improvedOutline", strings(out.path("improvedOutline")));
            feedback.put("note", ESTIMATE_NOTE);
            return Optional.of(new Graded(ev, feedback));
        } catch (AppException e) {
            log.info("AI marking unavailable ({}); asking for a self-evaluation", e.getCode());
            return Optional.empty();
        }
    }

    private static List<String> strings(JsonNode arr) {
        List<String> out = new ArrayList<>();
        arr.forEach(n -> out.add(n.asString("")));
        return out;
    }
}
