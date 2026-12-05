package com.smartstudy.document;

import com.smartstudy.common.security.CurrentUser;
import com.smartstudy.document.DocumentDtos.ConfirmResult;
import com.smartstudy.document.DocumentDtos.DocumentDto;
import com.smartstudy.document.DocumentDtos.Draft;
import com.smartstudy.document.DocumentDtos.ExtractionDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/academic/documents")
@Tag(name = "Academic documents")
public class DocumentController {

    private final DocumentService documents;
    private final ExtractionService extraction;
    private final CurrentUser currentUser;

    public DocumentController(DocumentService documents, ExtractionService extraction, CurrentUser currentUser) {
        this.documents = documents;
        this.extraction = extraction;
        this.currentUser = currentUser;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Upload a private document (PDF, PNG, JPG, TXT or DOCX)")
    public DocumentDto upload(@RequestParam("file") MultipartFile file, @RequestParam("docType") String docType,
                              @RequestParam(required = false) String sourceDescription,
                              @RequestParam(required = false) UUID replacesDocumentId) throws IOException {
        return documents.upload(currentUser.id(), new DocumentService.Upload(docType, file.getOriginalFilename(),
                file.getBytes(), sourceDescription, replacesDocumentId));
    }

    @GetMapping
    public List<DocumentDto> list(@RequestParam(required = false) String type) {
        return documents.list(currentUser.id(), type);
    }

    @GetMapping("/{id}")
    public DocumentDto get(@PathVariable UUID id) {
        return documents.get(currentUser.id(), id);
    }

    @GetMapping("/{id}/download")
    public ResponseEntity<InputStreamResource> download(@PathVariable UUID id) {
        var d = documents.download(currentUser.id(), id);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(d.filename(), StandardCharsets.UTF_8).build().toString())
                .contentType(MediaType.parseMediaType(d.mimeType()))
                .contentLength(d.size())
                .body(new InputStreamResource(d.content()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        documents.delete(currentUser.id(), id);
    }

    @PostMapping("/{id}/extract")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Start reading the document in the background; poll GET …/extraction")
    public ExtractionDto extract(@PathVariable UUID id) {
        return extraction.start(currentUser.id(), id);
    }

    @GetMapping("/{id}/extraction")
    public ExtractionDto extraction(@PathVariable UUID id) {
        return extraction.get(currentUser.id(), id);
    }

    @PutMapping("/{id}/extraction")
    @Operation(summary = "Save edits to the draft. Send the version you edited in If-Match.")
    public ExtractionDto saveDraft(@PathVariable UUID id, @RequestHeader("If-Match") int version, @Valid @RequestBody Draft draft) {
        return extraction.saveDraft(currentUser.id(), id, version, draft);
    }

    @PostMapping("/{id}/extraction/confirm")
    @Operation(summary = "Write all draft items as records in one transaction")
    public ConfirmResult confirm(@PathVariable UUID id, @RequestHeader("If-Match") int version) {
        return extraction.confirm(currentUser.id(), id, version);
    }

    @PostMapping("/{id}/extraction/reject")
    public ExtractionDto reject(@PathVariable UUID id) {
        return extraction.reject(currentUser.id(), id);
    }
}
