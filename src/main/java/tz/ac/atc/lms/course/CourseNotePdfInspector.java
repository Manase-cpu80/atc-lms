package tz.ac.atc.lms.course;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.regex.Pattern;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Component;

/** Conservative text-only preflight; scanned pages without extracted text are unverified. */
@Component
public class CourseNotePdfInspector {
    private static final Pattern EMAIL =
            Pattern.compile("(?i)\\b[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}\\b");
    private static final Pattern LONG_NUMBER =
            Pattern.compile("(?<!\\w)(?:\\+?\\d[\\d .()/-]{7,}\\d)(?!\\w)");
    private static final Pattern PERSONAL_LABEL =
            Pattern.compile(
                    "(?i)\\b(registration\\s*(?:number|no\\.?|#)|reg\\.?\\s*(?:number|no\\.?|#)|"
                            + "student\\s+name|candidate\\s+name|phone\\s*(?:number|no\\.?|#)?|"
                            + "mobile\\s*(?:number|no\\.?|#)?|personal\\s+details)\\b");
    private static final Pattern ASSESSMENT =
            Pattern.compile(
                    "(?i)\\b(marking\\s+scheme|marks?\\s+(?:obtained|awarded|recorded)|"
                            + "score\\s*sheet|grade\\s*sheet|answer\\s*key|model\\s+answers?|"
                            + "answers?\\s+(?:to|for)\\s+(?:the\\s+)?(?:exam|test|quiz|assignment)|"
                            + "exam\\s+solutions?|test\\s+solutions?|assessment\\s+plan|"
                            + "exam(?:ination)?\\s+paper|test\\s+paper|\\bassignment\\b)\\b");
    private static final Pattern SIGNATURE = Pattern.compile("(?i)\\bsignature\\b");
    private static final Pattern PUBLISHED_BOOK =
            Pattern.compile(
                    "(?i)\\bISBN(?:-\\d{1,5})?\\b|\\bpublished\\s+by\\b|"
                            + "\\ball\\s+rights\\s+reserved\\b|\\bcopyright\\b");
    private static final Pattern BOOK_EDITION =
            Pattern.compile(
                    "(?i)\\b(?:[2-9]\\d*|second|third|fourth|fifth)\\s+edition\\b|"
                            + "\\b(?:author|publisher|edition)\\s*[:.]");

    public Inspection inspect(Path file) {
        try {
            if (!file.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".pdf"))
                return Inspection.rejected("not a PDF file");
            long size = Files.size(file);
            if (size == 0 || size > CourseService.MAX_PDF_SIZE)
                return Inspection.rejected("empty or over the 5 MiB limit");
            byte[] bytes = Files.readAllBytes(file);
            if (!validPdfEnvelope(bytes)) return Inspection.rejected("invalid PDF envelope");
            try (var document = Loader.loadPDF(bytes)) {
                String text = new PDFTextStripper().getText(document);
                String searchable = text.replaceAll("\\s+", " ").strip();
                if (searchable.length() < 80)
                    return Inspection.unverified(
                            "no readable text; page images were not OCR checked");
                if (EMAIL.matcher(searchable).find())
                    return Inspection.rejected("contains an email address");
                if (PERSONAL_LABEL.matcher(searchable).find())
                    return Inspection.rejected("contains a personal detail label");
                if (LONG_NUMBER.matcher(searchable).find())
                    return Inspection.rejected("contains a long phone-like number");
                if (ASSESSMENT.matcher(searchable).find())
                    return Inspection.rejected("contains assessment, answer, or marks terminology");
                if (SIGNATURE.matcher(searchable).find())
                    return Inspection.rejected("contains signature terminology");
                if (PUBLISHED_BOOK.matcher(searchable).find()
                        || BOOK_EDITION.matcher(searchable).find())
                    return Inspection.rejected("appears to contain published-book material");
                return Inspection.approved(searchable.length());
            }
        } catch (IOException | RuntimeException exception) {
            return Inspection.unverified("could not safely read the PDF");
        }
    }

    private static boolean validPdfEnvelope(byte[] bytes) {
        if (bytes.length < 10) return false;
        boolean header = false;
        for (int index = 0; index <= Math.min(bytes.length - 5, 1024); index++) {
            if (bytes[index] == '%'
                    && bytes[index + 1] == 'P'
                    && bytes[index + 2] == 'D'
                    && bytes[index + 3] == 'F'
                    && bytes[index + 4] == '-') {
                header = true;
                break;
            }
        }
        byte[] eof = "%%EOF".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        for (int index = Math.max(0, bytes.length - 1024);
                index <= bytes.length - eof.length;
                index++) {
            boolean matches = true;
            for (int offset = 0; offset < eof.length; offset++)
                matches &= bytes[index + offset] == eof[offset];
            if (matches) return header;
        }
        return false;
    }

    public record Inspection(Decision decision, String reason, int extractedCharacters) {
        static Inspection approved(int extractedCharacters) {
            return new Inspection(
                    Decision.APPROVED,
                    "readable text passed conservative checks",
                    extractedCharacters);
        }

        static Inspection rejected(String reason) {
            return new Inspection(Decision.REJECTED, reason, 0);
        }

        static Inspection unverified(String reason) {
            return new Inspection(Decision.UNVERIFIED, reason, 0);
        }
    }

    public enum Decision {
        APPROVED,
        REJECTED,
        UNVERIFIED
    }
}
