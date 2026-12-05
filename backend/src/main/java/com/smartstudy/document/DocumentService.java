package com.smartstudy.document;

import com.smartstudy.academic.AcademicProfile;
import com.smartstudy.academic.AcademicProfileService;
import com.smartstudy.common.config.AppProperties;
import com.smartstudy.common.exception.ConflictException;
import com.smartstudy.common.exception.NotFoundException;
import com.smartstudy.common.exception.ValidationException;
import com.smartstudy.document.DocumentDtos.DocumentDto;
import com.smartstudy.document.DocumentRepository.DocumentRow;
import com.smartstudy.storage.StorageService;
import com.smartstudy.storage.UploadValidator;
import java.io.InputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** Upload, list, download and delete private academic documents. */
@Service
public class DocumentService {

    private final DocumentRepository documents;
    private final StorageService storage;
    private final AcademicProfileService profiles;
    private final AppProperties app;

    public DocumentService(DocumentRepository documents, StorageService storage, AcademicProfileService profiles, AppProperties app) {
        this.documents = documents;
        this.storage = storage;
        this.profiles = profiles;
        this.app = app;
    }

    public record Upload(String docType, String filename, byte[] content, String sourceDescription, UUID replacesDocumentId) {}

    @Transactional
    public DocumentDto upload(UUID userId, Upload in) {
        if (in.docType() == null || !in.docType().matches(DocumentDtos.DOC_TYPES)) {
            throw ValidationException.forField("docType", "Choose what kind of document this is.");
        }
        if (in.sourceDescription() != null && in.sourceDescription().length() > 500) {
            throw ValidationException.forField("sourceDescription", "Keep the source description under 500 characters.");
        }
        long max = (long) app.maxUploadMb() * 1024 * 1024;
        UploadValidator.FileKind kind = UploadValidator.validate(in.filename(), in.content(), max);
        String sha = sha256(in.content());
        documents.findBySha(userId, sha).ifPresent(existing -> {
            throw new ConflictException("DUPLICATE_DOCUMENT",
                    "You already uploaded this file as \"" + existing.originalFilename() + "\".");
        });

        DocumentRow previous = null;
        if (in.replacesDocumentId() != null) {
            previous = documents.find(userId, in.replacesDocumentId())
                    .orElseThrow(() -> new NotFoundException("The document to replace"));
            if (!previous.docType().equals(in.docType())) {
                throw ValidationException.forField("replacesDocumentId", "A newer version must be the same kind of document.");
            }
        }
        Optional<AcademicProfile> profile = profiles.findActive(userId);
        String key = storage.store(userId, in.content());
        // If the database insert fails, remove the file again so no orphan is left behind.
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    if (status != STATUS_COMMITTED) {
                        storage.delete(key);
                    }
                }
            });
        }
        UUID id = documents.insert(new DocumentRepository.NewDocument(userId, profile.map(AcademicProfile::id).orElse(null),
                in.docType(), UploadValidator.safeFilename(in.filename()), key, kind.mimeType, in.content().length, sha,
                blank(in.sourceDescription()), profile.map(AcademicProfile::institutionId).orElse(null),
                profile.map(AcademicProfile::universityId).orElse(null), profile.map(AcademicProfile::programmeId).orElse(null),
                profile.map(AcademicProfile::currentSemester).orElse(null), profile.map(AcademicProfile::regulationId).orElse(null),
                profile.map(AcademicProfile::academicYear).orElse(null), previous == null ? null : previous.curriculumId(),
                previous == null ? 1 : previous.version() + 1, previous == null ? null : previous.id()));
        if (previous != null) {
            documents.markOutdated(userId, previous.id());
        }
        return toDto(documents.find(userId, id).orElseThrow());
    }

    public List<DocumentDto> list(UUID userId, String docType) {
        if (docType != null && !docType.matches(DocumentDtos.DOC_TYPES)) {
            throw ValidationException.forField("type", "Unknown document type.");
        }
        return documents.list(userId, docType).stream().map(DocumentService::toDto).toList();
    }

    public DocumentDto get(UUID userId, UUID id) {
        return toDto(require(userId, id));
    }

    public record Download(String filename, String mimeType, long size, InputStream content) {}

    public Download download(UUID userId, UUID id) {
        DocumentRow d = require(userId, id);
        return new Download(d.originalFilename(), d.mimeType(), d.sizeBytes(), storage.open(d.storageKey()));
    }

    /** Deletes the file and its row. Records already confirmed from it stay (their source link is cleared). */
    @Transactional
    public void delete(UUID userId, UUID id) {
        DocumentRow d = require(userId, id);
        documents.delete(userId, id);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                storage.delete(d.storageKey());
            }
        });
    }

    private DocumentRow require(UUID userId, UUID id) {
        return documents.find(userId, id).orElseThrow(() -> new NotFoundException("The document"));
    }

    static DocumentDto toDto(DocumentRow d) {
        return new DocumentDto(d.id(), d.docType(), d.originalFilename(), d.mimeType(), d.sizeBytes(), d.sourceDescription(),
                d.semesterNo(), d.academicYear(), d.version(), d.verificationStatus(), d.visibility(), d.pageCount(),
                d.textExtractable(), d.supersedesDocumentId(), d.curriculumId(), d.extractionStatus(), d.createdAt(), d.updatedAt());
    }

    static String sha256(byte[] content) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String blank(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
