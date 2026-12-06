package com.smartstudy.document;

import com.smartstudy.common.exception.AppException;
import com.smartstudy.common.exception.ConflictException;
import com.smartstudy.common.exception.NotFoundException;
import com.smartstudy.common.exception.ValidationException;
import jakarta.validation.Validator;
import com.smartstudy.common.jobs.JobsConfig;
import com.smartstudy.document.DocumentDtos.ConfirmResult;
import com.smartstudy.document.DocumentDtos.Draft;
import com.smartstudy.document.DocumentDtos.ExtractionDto;
import com.smartstudy.document.DocumentRepository.DocumentRow;
import com.smartstudy.document.ExtractionJobRepository.JobRow;
import com.smartstudy.storage.StorageService;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The extraction pipeline: QUEUED → EXTRACTING_TEXT → (AI_STRUCTURING when AI is available) → AWAITING_CONFIRMATION
 * → CONFIRMED (or CANCELLED when the student rejects it, FAILED on errors). Runs on the bounded jobs executor; the
 * UI polls {@code GET …/extraction}. Nothing becomes a record until the student confirms.
 */
@Service
public class ExtractionService {

    private static final Logger log = LoggerFactory.getLogger(ExtractionService.class);
    /** How much of the source text is kept to show beside the review form. */
    static final int SOURCE_TEXT_LIMIT = 60_000;
    static final String SCANNED_NOTE = "This looks like a scanned document. Automatic reading of scanned pages is coming later. "
            + "You can enter the details manually.";
    static final String NO_TEXT_NOTE = "Automatic reading of images and Word files is coming later. You can enter the details manually.";
    static final String MANUAL_NOTE = "AI reading is not connected, so please enter the details yourself. "
            + "The text we could read from your file is shown beside the form.";

    private final DocumentRepository documents;
    private final ExtractionJobRepository jobs;
    private final StorageService storage;
    private final TextExtractor extractor;
    private final ObjectProvider<DraftStructurer> structurer;
    private final DraftImporter importer;
    private final TaskExecutor executor;
    private final Validator validator;

    public ExtractionService(DocumentRepository documents, ExtractionJobRepository jobs, StorageService storage,
                             TextExtractor extractor, ObjectProvider<DraftStructurer> structurer, DraftImporter importer,
                             @Qualifier(JobsConfig.JOBS_EXECUTOR) TaskExecutor executor, Validator validator) {
        this.validator = validator;
        this.documents = documents;
        this.jobs = jobs;
        this.storage = storage;
        this.extractor = extractor;
        this.structurer = structurer;
        this.importer = importer;
        this.executor = executor;
    }

    /** Starts reading the document in the background. Returns the existing job if one is still open. */
    public ExtractionDto start(UUID userId, UUID documentId) {
        DocumentRow doc = requireDocument(userId, documentId);
        var latest = jobs.latest(userId, documentId);
        if (latest.isPresent() && latest.get().active()) {
            return toDto(doc, latest.get());
        }
        if (latest.isPresent() && "CONFIRMED".equals(latest.get().status())) {
            throw new ConflictException("ALREADY_CONFIRMED",
                    "This document's details were already confirmed. Upload a newer version to change them.");
        }
        DraftStructurer s = structurer.getIfAvailable();
        String method = s != null && s.available() ? "AI" : "MANUAL";
        UUID jobId = jobs.insert(userId, documentId, method);
        try {
            executor.execute(() -> run(jobId));
        } catch (TaskRejectedException e) {
            jobs.markFailed(jobId, "JOB_QUEUE_FULL", "Too many documents are being read right now. Please try again in a minute.");
        }
        return toDto(doc, jobs.find(jobId).orElseThrow());
    }

    /** The background part. Never throws: failures are recorded on the job. */
    void run(UUID jobId) {
        JobRow job = jobs.find(jobId).orElse(null);
        if (job == null) {
            return;
        }
        try {
            jobs.markStarted(jobId);
            DocumentRow doc = documents.find(job.userId(), job.documentId()).orElseThrow(() -> new NotFoundException("The document"));
            byte[] bytes;
            try (InputStream in = storage.open(doc.storageKey())) {
                bytes = in.readAllBytes();
            }
            TextExtractor.Result text = extractor.extract(doc.mimeType(), bytes);
            documents.setTextInfo(doc.id(), text.pageCount(), text.extractable());
            List<String> notes = new ArrayList<>();
            Draft draft = Draft.empty();
            DraftStructurer ai = structurer.getIfAvailable();
            if (ai != null && !ai.available()) {
                ai = null;
            }
            if (!text.extractable()) {
                notes.add(doc.mimeType().startsWith("application/pdf") ? SCANNED_NOTE : NO_TEXT_NOTE);
            } else if (ai == null) {
                notes.add(MANUAL_NOTE);
            } else {
                try {
                    jobs.markStructuring(jobId);
                    draft = ai.structure(job.userId(), doc.docType(), text.text());
                    notes.add("Read by AI (" + ai.modelName() + ") — please check every item, especially dates, marks and portions.");
                } catch (AppException e) {
                    notes.add("AI reading was not available (" + e.getMessage() + ") so please enter the details yourself. "
                            + "The text we could read from your file is shown beside the form.");
                }
            }
            String source = text.text().length() > SOURCE_TEXT_LIMIT ? text.text().substring(0, SOURCE_TEXT_LIMIT) : text.text();
            jobs.markAwaiting(jobId, source, draft, notes);
        } catch (AppException e) {
            jobs.markFailed(jobId, e.getCode(), e.getMessage());
        } catch (IOException | RuntimeException e) {
            log.error("Extraction job {} failed", jobId, e);
            jobs.markFailed(jobId, "EXTRACTION_FAILED", "We couldn't read this document. You can enter the details manually.");
        }
    }

    public ExtractionDto get(UUID userId, UUID documentId) {
        DocumentRow doc = requireDocument(userId, documentId);
        return toDto(doc, jobs.latest(userId, documentId).orElseThrow(() -> new NotFoundException("The extraction")));
    }

    public ExtractionDto saveDraft(UUID userId, UUID documentId, int version, Draft draft) {
        DocumentRow doc = requireDocument(userId, documentId);
        JobRow job = requireAwaiting(userId, documentId);
        if (jobs.saveDraft(userId, job.id(), version, draft) == 0) {
            throw ConflictException.versionMismatch();
        }
        return toDto(doc, jobs.find(job.id()).orElseThrow());
    }

    /** Writes every item of the draft in one transaction and closes the job. */
    @Transactional
    public ConfirmResult confirm(UUID userId, UUID documentId, int version) {
        DocumentRow doc = requireDocument(userId, documentId);
        JobRow job = requireAwaiting(userId, documentId);
        if (job.version() != version) {
            throw ConflictException.versionMismatch();
        }
        validateDraft(job.draft());
        ConfirmResult result = importer.importDraft(userId, doc, job.draft());
        if (jobs.finish(userId, job.id(), version, "CONFIRMED", null) == 0) {
            throw ConflictException.versionMismatch();   // rolls back everything written above
        }
        return result;
    }

    public ExtractionDto reject(UUID userId, UUID documentId) {
        DocumentRow doc = requireDocument(userId, documentId);
        JobRow job = requireAwaiting(userId, documentId);
        jobs.finish(userId, job.id(), job.version(), "CANCELLED", "REJECTED_BY_STUDENT");
        return toDto(doc, jobs.find(job.id()).orElseThrow());
    }

    /** Drafts filled by AI never passed request validation, so every draft is checked again before it is written. */
    private void validateDraft(Draft draft) {
        if (draft == null) {
            return;
        }
        var violations = validator.validate(draft);
        if (!violations.isEmpty()) {
            var errors = violations.stream()
                    .map(v -> new ValidationException.FieldError(v.getPropertyPath().toString(), v.getMessage()))
                    .sorted(java.util.Comparator.comparing(ValidationException.FieldError::field)).toList();
            throw new ValidationException("Some items need attention before they can be saved.", errors);
        }
    }

    private JobRow requireAwaiting(UUID userId, UUID documentId) {
        JobRow job = jobs.latest(userId, documentId).orElseThrow(() -> new NotFoundException("The extraction"));
        if (!"AWAITING_CONFIRMATION".equals(job.status())) {
            throw new ConflictException("EXTRACTION_NOT_READY", switch (job.status()) {
                case "QUEUED", "EXTRACTING_TEXT", "AI_STRUCTURING" -> "The document is still being read. Please wait a moment.";
                case "CONFIRMED" -> "These details were already confirmed.";
                default -> "This extraction is closed. Start a new one.";
            });
        }
        return job;
    }

    private DocumentRow requireDocument(UUID userId, UUID id) {
        return documents.find(userId, id).orElseThrow(() -> new NotFoundException("The document"));
    }

    private static ExtractionDto toDto(DocumentRow doc, JobRow j) {
        return new ExtractionDto(j.id(), doc.id(), doc.docType(), j.status(), j.method(), doc.textExtractable(), j.sourceText(),
                j.draft(), j.notes() == null ? List.of() : j.notes(), j.errorCode(), j.errorMessage(), j.version(), j.updatedAt());
    }
}
