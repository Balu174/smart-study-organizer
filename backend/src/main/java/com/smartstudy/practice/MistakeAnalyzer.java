package com.smartstudy.practice;

import com.smartstudy.ai.AiFeature;
import com.smartstudy.ai.AiGateway;
import com.smartstudy.ai.AiRequest;
import com.smartstudy.ai.PromptTemplates;
import com.smartstudy.practice.PracticeRepository.Attempt;
import com.smartstudy.practice.QuestionBank.Row;
import com.smartstudy.practice.eval.Evaluation;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Decides why an answer was wrong. Rules come first and are free: a misconception tag or a slip detected by the evaluator wins; then
 * "forgotten" (was right a week ago), then "careless" (answered in under 2.5 seconds). The AI is only asked, on request, to explain.
 */
@Service
public class MistakeAnalyzer {

    static final Set<String> STRONG = Set.of("CONCEPTUAL", "CARELESS");
    static final Set<String> QUICK_TYPES = Set.of("MCQ", "TRUE_FALSE", "MULTI_SELECT");

    private final PracticeRepository repo;
    private final AiGateway gateway;
    private final PromptTemplates prompts;

    public MistakeAnalyzer(PracticeRepository repo, AiGateway gateway, PromptTemplates prompts) {
        this.repo = repo;
        this.gateway = gateway;
        this.prompts = prompts;
    }

    public String categorise(UUID userId, Row q, Evaluation ev, Attempt attempt, Integer timeMs, UUID sessionId) {
        if (STRONG.contains(ev.category())) {
            return ev.category();
        }
        if (repo.answeredCorrectlyBefore(userId, q.id(), sessionId, 7)) {
            return "FORGOTTEN";
        }
        if (timeMs != null && timeMs < 2500 && QUICK_TYPES.contains(q.type()) && attempt.hintsUsed() == 0) {
            return "CARELESS";
        }
        return ev.category();
    }

    public String explainWithAi(UUID userId, Row q, Attempt a, Object correct) {
        gateway.requireAvailable();
        String system = prompts.render("mistake", Map.of("stem", q.stem(), "answer", String.valueOf(a.response()),
                "key", String.valueOf(correct) + (q.explanation() == null ? "" : "\n" + q.explanation())));
        return gateway.complete(AiRequest.of(AiFeature.HINT, userId, AiRequest.Tier.FAST, system, "Explain my likely mistake.", 400, false)).text();
    }
}
