package com.smartstudy.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.smartstudy.common.exception.ValidationException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class UploadValidatorTest {

    static final long MB = 1024 * 1024;
    static final byte[] PDF = "%PDF-1.7\n...".getBytes(StandardCharsets.US_ASCII);
    static final byte[] PNG = {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0, 0};

    @Test
    void acceptsRealTypesByContent() {
        assertThat(UploadValidator.validate("syllabus.PDF", PDF, MB)).isEqualTo(UploadValidator.FileKind.PDF);
        assertThat(UploadValidator.validate("photo.png", PNG, MB)).isEqualTo(UploadValidator.FileKind.PNG);
        assertThat(UploadValidator.validate("notes.txt", "Unit 1 — Journal entries".getBytes(StandardCharsets.UTF_8), MB))
                .isEqualTo(UploadValidator.FileKind.TXT);
    }

    @Test
    void rejectsAFakePdfAndMismatchedNames() {
        assertThatThrownBy(() -> UploadValidator.validate("fake.pdf", "just text".getBytes(StandardCharsets.UTF_8), MB))
                .isInstanceOf(ValidationException.class).hasMessageContaining("isn't supported");
        assertThatThrownBy(() -> UploadValidator.validate("image.pdf", PNG, MB))
                .isInstanceOf(ValidationException.class).hasMessageContaining("doesn't match");
        assertThatThrownBy(() -> UploadValidator.validate("program.exe", new byte[] {0x4D, 0x5A, 0, 1}, MB))
                .isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> UploadValidator.validate("binary.txt", new byte[] {65, 0, 66}, MB))
                .isInstanceOf(ValidationException.class);
    }

    @Test
    void rejectsEmptyAndTooLargeFiles() {
        assertThatThrownBy(() -> UploadValidator.validate("a.pdf", new byte[0], MB)).hasMessageContaining("empty");
        assertThatThrownBy(() -> UploadValidator.validate("a.pdf", PDF, 4)).hasMessageContaining("larger");
    }

    @Test
    void filenamesAreReducedToASafeDisplayName() {
        assertThat(UploadValidator.safeFilename("../../etc/passwd")).isEqualTo("passwd");
        assertThat(UploadValidator.safeFilename("C:\\Users\\me\\syl\"labus.pdf")).isEqualTo("syllabus.pdf");
        assertThat(UploadValidator.safeFilename("  ")).isEqualTo("file");
    }
}
