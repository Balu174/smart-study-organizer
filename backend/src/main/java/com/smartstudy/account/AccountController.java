package com.smartstudy.account;

import com.smartstudy.auth.service.SessionLoginHelper;
import com.smartstudy.common.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/me")
@Tag(name = "Account", description = "Download my data, delete my account")
public class AccountController {

    public record DeleteRequest(@NotBlank String password) {}

    private final AccountService service;
    private final CurrentUser currentUser;
    private final SessionLoginHelper sessions;

    public AccountController(AccountService service, CurrentUser currentUser, SessionLoginHelper sessions) {
        this.service = service;
        this.currentUser = currentUser;
        this.sessions = sessions;
    }

    @GetMapping("/export")
    @Operation(summary = "Download everything that belongs to the signed-in student as a zip of JSON files and uploaded files")
    public ResponseEntity<byte[]> export() throws java.io.IOException {
        var buffer = new java.io.ByteArrayOutputStream();
        service.export(currentUser.id(), buffer);
        byte[] body = buffer.toByteArray();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename("my-study-data.zip").build().toString())
                .contentType(MediaType.parseMediaType("application/zip")).contentLength(body.length).body(body);
    }

    @PostMapping("/delete-account")
    @Operation(summary = "Permanently delete the account, its data and its files (password required)")
    public ResponseEntity<Void> delete(@Valid @RequestBody DeleteRequest body, HttpServletRequest request) {
        service.deleteAccount(currentUser.id(), body.password());
        sessions.endSession(request);
        return ResponseEntity.noContent().build();
    }
}
