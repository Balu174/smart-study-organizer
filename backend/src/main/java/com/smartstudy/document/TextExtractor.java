package com.smartstudy.document;

import com.smartstudy.common.exception.ExtractionFailedException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Component;

/** Reads the text of a PDF (page by page, with PDFBox) or a plain-text file. */
@Component
public class TextExtractor {

    /** Fewer readable characters per page than this means the PDF is most likely scanned images. */
    static final int MIN_CHARS_PER_PAGE = 40;

    public record Result(String text, Integer pageCount, boolean extractable) {}

    public Result extract(String mimeType, byte[] content) {
        if (mimeType.startsWith("application/pdf")) {
            return pdf(content);
        }
        if (mimeType.startsWith("text/plain")) {
            String text = new String(content, StandardCharsets.UTF_8);
            return new Result(text, null, !text.isBlank());
        }
        return new Result("", null, false);   // images and Word files: automatic reading is a future enhancement
    }

    private Result pdf(byte[] content) {
        try (PDDocument doc = Loader.loadPDF(content)) {
            int pages = doc.getNumberOfPages();
            StringBuilder all = new StringBuilder();
            PDFTextStripper stripper = new PDFTextStripper();
            for (int p = 1; p <= pages; p++) {
                stripper.setStartPage(p);
                stripper.setEndPage(p);
                all.append(stripper.getText(doc)).append('\n');
            }
            String text = all.toString();
            long visible = text.chars().filter(c -> !Character.isWhitespace(c)).count();
            boolean extractable = pages > 0 && visible >= (long) MIN_CHARS_PER_PAGE * pages;
            return new Result(text.strip(), pages, extractable);
        } catch (InvalidPasswordException e) {
            throw new ExtractionFailedException("PDF_PROTECTED",
                    "This PDF is password-protected, so we can't read it. You can enter the details manually.");
        } catch (IOException e) {
            throw new ExtractionFailedException("PDF_UNREADABLE",
                    "We couldn't read this PDF. It may be damaged. You can enter the details manually.");
        }
    }
}
