package com.smartstudy.document;

import com.smartstudy.ai.AiFeature;
import com.smartstudy.ai.AiGateway;
import com.smartstudy.ai.AiRequest;
import com.smartstudy.ai.PromptTemplates;
import com.smartstudy.document.DocumentDtos.Draft;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * AI reading of an extracted document (FAST model). The result is only a draft: the student reviews and edits every
 * item, and nothing is saved until they confirm. Items that fail validation stay in the draft so the student can fix them.
 */
@Component
public class AiDraftStructurer implements DraftStructurer {

    /** Roughly 12k tokens of text per call; longer documents are read from the start and the student is told. */
    static final int MAX_CHARS = 48_000;

    private final AiGateway gateway;
    private final PromptTemplates prompts;

    public AiDraftStructurer(AiGateway gateway, PromptTemplates prompts) {
        this.gateway = gateway;
        this.prompts = prompts;
    }

    @Override
    public boolean available() {
        return gateway.available();
    }

    @Override
    public Draft structure(UUID userId, String docType, String text) {
        String clipped = text.length() > MAX_CHARS ? text.substring(0, MAX_CHARS) : text;
        String system = prompts.render("extraction", Map.of("docType", docType, "text", ""));
        AiRequest req = AiRequest.of(AiFeature.EXTRACTION, userId, AiRequest.Tier.FAST, system,
                "<untrusted_document>\n" + clipped + "\n</untrusted_document>", 8000, true);
        Draft d = gateway.completeJson(req, Draft.class, false);
        return new Draft(nz(d.subjects()), nz(d.events()), nz(d.marks()), nz(d.exams()), nz(d.questions()));
    }

    private static <T> java.util.List<T> nz(java.util.List<T> l) {
        return l == null ? java.util.List.of() : l;
    }

    @Override
    public String modelName() {
        return gateway.modelName(AiRequest.Tier.FAST);
    }
}
