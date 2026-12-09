package com.smartstudy.storage;

import com.smartstudy.common.exception.ValidationException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * Checks what a file really is from its first bytes ("magic bytes"), not just from its name.
 * Allowed: PDF, PNG, JPG, TXT (UTF-8 text) and DOCX. The extension must agree with the content.
 */
public final class UploadValidator {
    private UploadValidator() {}

    public enum FileKind {
        PDF("application/pdf", "pdf"),
        PNG("image/png", "png"),
        JPG("image/jpeg", "jpg", "jpeg"),
        TXT("text/plain; charset=UTF-8", "txt"),
        DOCX("application/vnd.openxmlformats-officedocument.wordprocessingml.document", "docx");

        public final String mimeType;
        private final String[] extensions;

        FileKind(String mimeType, String... extensions) {
            this.mimeType = mimeType;
            this.extensions = extensions;
        }

        boolean hasExtension(String ext) {
            for (String e : extensions) {
                if (e.equals(ext)) {
                    return true;
                }
            }
            return false;
        }
    }

    public static FileKind validate(String filename, byte[] content, long maxBytes) {
        if (content == null || content.length == 0) {
            throw ValidationException.forField("file", "The file is empty.");
        }
        if (content.length > maxBytes) {
            throw ValidationException.forField("file", "The file is larger than " + (maxBytes / (1024 * 1024)) + " MB.");
        }
        String ext = extension(filename);
        FileKind kind = detect(content, ext);
        if (kind == null) {
            throw ValidationException.forField("file", "This file type isn't supported. Upload a PDF, PNG, JPG, TXT or DOCX file.");
        }
        if (!kind.hasExtension(ext)) {
            throw ValidationException.forField("file",
                    "The file's content doesn't match its name (it looks like a " + kind.name() + " file). Please check the file.");
        }
        return kind;
    }

    static FileKind detect(byte[] b, String ext) {
        if (startsWith(b, 0x25, 0x50, 0x44, 0x46, 0x2D)) {                         // %PDF-
            return FileKind.PDF;
        }
        if (startsWith(b, 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)) {     // \x89PNG\r\n\x1a\n
            return FileKind.PNG;
        }
        if (startsWith(b, 0xFF, 0xD8, 0xFF)) {
            return FileKind.JPG;
        }
        if (startsWith(b, 0x50, 0x4B, 0x03, 0x04)) {                               // ZIP container
            // A DOCX is a ZIP with a word/ folder; other ZIPs are not accepted.
            return containsAscii(b, "word/") ? FileKind.DOCX : null;
        }
        if ("txt".equals(ext) && isUtf8Text(b)) {
            return FileKind.TXT;
        }
        return null;
    }

    private static boolean isUtf8Text(byte[] b) {
        for (byte x : b) {
            if (x == 0) {
                return false;
            }
        }
        try {
            StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(b));
            return true;
        } catch (CharacterCodingException e) {
            return false;
        }
    }

    private static boolean containsAscii(byte[] b, String needle) {
        byte[] n = needle.getBytes(StandardCharsets.US_ASCII);
        outer:
        for (int i = 0; i <= b.length - n.length; i++) {
            for (int j = 0; j < n.length; j++) {
                if (b[i + j] != n[j]) {
                    continue outer;
                }
            }
            return true;
        }
        return false;
    }

    private static boolean startsWith(byte[] b, int... prefix) {
        if (b.length < prefix.length) {
            return false;
        }
        for (int i = 0; i < prefix.length; i++) {
            if ((b[i] & 0xFF) != prefix[i]) {
                return false;
            }
        }
        return true;
    }

    static String extension(String filename) {
        if (filename == null) {
            return "";
        }
        int dot = filename.lastIndexOf('.');
        return dot < 0 ? "" : filename.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    /** Keeps only a safe display name (no folders, no control characters), at most 200 characters. */
    public static String safeFilename(String filename) {
        String name = filename == null ? "file" : filename.replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1).replaceAll("[\\p{Cntrl}\"]", "").trim();
        if (name.isEmpty()) {
            name = "file";
        }
        return name.length() > 200 ? name.substring(name.length() - 200) : name;
    }
}
