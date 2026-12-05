package com.smartstudy.document;

import com.smartstudy.document.DocumentDtos.Draft;

/**
 * Turns extracted text into a reviewable draft (AI structuring). The AI implementation is added together with the
 * AI provider layer; until a bean of this type exists, extraction uses the manual path (empty draft + source text).
 */
public interface DraftStructurer {

    Draft structure(String docType, String text);

    /** The model name recorded on the job, e.g. for "Read by AI (model …)". */
    String modelName();
}
