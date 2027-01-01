package tz.ac.atc.lms.course;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import tz.ac.atc.lms.user.Instructor;
import tz.ac.atc.lms.user.UserService;

@SpringBootTest
@ActiveProfiles("local")
@Transactional
class CourseNotesImportServiceTest {
    @Autowired CourseNotesImportService importer;
    @Autowired CourseService courses;
    @Autowired UserService users;
    @Autowired CourseRepository courseRepository;
    @Autowired CourseNotePdfInspector inspector;

    @TempDir Path temp;

    @Test
    void dryRunScreensNotesWithoutWritingAndImportCreatesDraftIdempotently() throws Exception {
        Path source71 = Files.createDirectory(temp.resolve("first-year"));
        Path source72 = Files.createDirectory(temp.resolve("second-year"));
        byte[] pdf =
                notePdf(
                        "Lecture notes explain programming concepts and examples for students. These notes show how to apply each programming idea step by step.");
        Files.write(source71.resolve("lecture notes.pdf"), pdf);
        Path manifest = writeManifest("bcs-7-1\t1\tProgramming in C\tlecture notes.pdf\n");

        CourseNotesImportService.Report preview =
                importer.importManifest(manifest, source71, source72, true, null);

        assertEquals(1, preview.ready());
        assertEquals(0, preview.imported());
        assertEquals(0, courseRepository.count());

        CourseNotesImportService.Report firstImport =
                importer.importManifest(manifest, source71, source72, false, "demo-password");
        CourseNotesImportService.Report secondImport =
                importer.importManifest(
                        manifest, source71, source72, false, "ignored-on-existing-demo");

        assertEquals(1, firstImport.imported());
        assertEquals(0, secondImport.imported());
        assertEquals("ALREADY_PRESENT", secondImport.entries().getFirst().status());
        Course course =
                courseRepository
                        .findByProgrammeAndNtaLevelAndSemesterAndTitle(
                                "Bachelor of Computer Science", 7, 1, "Programming in C")
                        .orElseThrow();
        assertTrue(course.getInstructor().isDemoAccount());
        assertTrue(course.getInstructor().isApproved());
        assertEquals("DEMO-LECTURER-01", course.getInstructor().getStaffNumber());
        assertEquals(
                "Information and Communication Technology", course.getInstructor().getDepartment());
        assertEquals("Dr.", course.getInstructor().getTitle());
        assertEquals(1, course.getModules().size());
        assertEquals("Imported course notes", course.getModules().getFirst().getTitle());
        assertEquals(1, course.getModules().getFirst().getLessons().size());
        assertFalse(course.getModules().getFirst().getLessons().getFirst().isPublished());
        assertEquals(
                pdf.length,
                course.getModules().getFirst().getLessons().getFirst().getPdfData().length);
    }

    @Test
    void blocksExistingAssignmentAndDoesNotReplaceTheLecturer() throws Exception {
        Instructor existing =
                users.ensureInstructor(
                        "Existing Lecturer",
                        "existing-" + UUID.randomUUID() + "@example.com",
                        "pw");
        courses.createCurriculumCourse(
                existing,
                "Bachelor of Computer Science",
                7,
                1,
                "Programming in C",
                null,
                null,
                null);
        Path source71 = Files.createDirectory(temp.resolve("first-year"));
        Path source72 = Files.createDirectory(temp.resolve("second-year"));
        Files.write(
                source71.resolve("notes.pdf"),
                notePdf(
                        "Lecture notes explain programming concepts and examples for students. These notes show how to apply each programming idea step by step."));
        Path manifest = writeManifest("bcs-7-1\t1\tProgramming in C\tnotes.pdf\n");

        CourseNotesImportService.Report report =
                importer.importManifest(manifest, source71, source72, true, null);

        assertEquals("BLOCKED", report.entries().getFirst().status());
        Course course =
                courseRepository
                        .findByProgrammeAndNtaLevelAndSemesterAndTitle(
                                "Bachelor of Computer Science", 7, 1, "Programming in C")
                        .orElseThrow();
        assertEquals(existing.getId(), course.getInstructor().getId());
        assertTrue(course.getModules().isEmpty());
    }

    @Test
    void skipsPdfWithPersonalInformationAndUnreadableScannedPdf() throws Exception {
        Path personal = temp.resolve("personal.pdf");
        Path scanned = temp.resolve("scanned.pdf");
        Files.write(
                personal,
                notePdf(
                        "Student name and registration number details are included. Contact: learner@example.com."));
        Files.write(scanned, notePdf(""));

        assertEquals(
                CourseNotePdfInspector.Decision.REJECTED, inspector.inspect(personal).decision());
        assertEquals(
                CourseNotePdfInspector.Decision.UNVERIFIED, inspector.inspect(scanned).decision());
    }

    @Test
    void rejectsAnswersMarksSignaturesPublishedBooksAndPhoneNumbers() throws Exception {
        String[] doubtfulText = {
            "The answer key provides the correct answers for the examination. "
                    + "It includes worked solutions and a detailed marking scheme for instructors.",
            "The student phone number is recorded for contact. Registration number: "
                    + "123456789012. These are personal details for one learner.",
            "Signature: ____________________. Marks obtained are listed for each student. "
                    + "This is a class assessment record and must not be shared.",
            "ISBN 9781234567890. Published by Example Press. This is the third edition "
                    + "of a published book, with chapters and an author index."
        };

        for (String text : doubtfulText) {
            Path file = temp.resolve(UUID.randomUUID() + ".pdf");
            Files.write(file, notePdf(text));
            assertEquals(
                    CourseNotePdfInspector.Decision.REJECTED, inspector.inspect(file).decision());
        }
    }

    @Test
    void rejectsInvalidTrackAndModuleInsteadOfGuessing() throws Exception {
        Path source71 = Files.createDirectory(temp.resolve("first-year"));
        Path source72 = Files.createDirectory(temp.resolve("second-year"));
        Path manifest = writeManifest("bcs-7-1\t1\tProgramming-ish in C\tnotes.pdf\n");

        CourseNotesImportService.Report report =
                importer.importManifest(manifest, source71, source72, true, null);

        assertEquals("SKIPPED", report.entries().getFirst().status());
        assertEquals(0, report.ready());
    }

    private Path writeManifest(String row) throws Exception {
        Path manifest = temp.resolve("approved-notes.tsv");
        Files.writeString(
                manifest, "track\tsemester\tmodule\trelativePath\n" + row, StandardCharsets.UTF_8);
        return manifest;
    }

    private static byte[] notePdf(String text) throws Exception {
        try (PDDocument document = new PDDocument();
                ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            PDPage page = new PDPage();
            document.addPage(page);
            if (!text.isEmpty()) {
                try (PDPageContentStream content = new PDPageContentStream(document, page)) {
                    content.beginText();
                    content.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                    content.newLineAtOffset(50, 700);
                    content.showText(text);
                    content.endText();
                }
            }
            document.save(output);
            return output.toByteArray();
        }
    }
}
