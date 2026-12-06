package com.smartstudy.document;

import com.smartstudy.document.DocumentDtos.Draft;

/**
 * Turns extracted text into a reviewable draft (AI structuring). The AI implementation is added together with the
 * AI provider layer; when AI is not available, extraction uses the manual path (empty draft + source text).
 */
public interface DraftStructurer {

    /** True when a model is configured; otherwise the manual path is used. */
    boolean available();

    Draft structure(java.util.UUID userId, String docType, String text);

    /** The model name recorded on the job, e.g. for "Read by AI (model …)". */
    String modelName();
}
