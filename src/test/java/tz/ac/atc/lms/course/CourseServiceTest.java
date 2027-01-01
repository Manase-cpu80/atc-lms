package tz.ac.atc.lms.course;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import tz.ac.atc.lms.user.Admin;
import tz.ac.atc.lms.user.Instructor;
import tz.ac.atc.lms.user.RegistrationForm;
import tz.ac.atc.lms.user.UserRepository;
import tz.ac.atc.lms.user.UserService;

@SpringBootTest
@ActiveProfiles("local")
@Transactional
class CourseServiceTest {
    @Autowired CourseService courseService;
    @Autowired UserService userService;
    @Autowired UserRepository users;

    @Test
    void ownerCanCreatePopulateAndPublishCourse() {
        Instructor owner =
                userService.ensureInstructor(
                        "Owner", "owner.course@atc.ac.tz", UUID.randomUUID().toString());

        Course course = courseService.createCourse(owner, "Clinical Monitoring", "Course desc");
        assertFalse(course.isPublished());

        CourseModule module = courseService.addModule(course.getId(), owner, "Module 1");
        courseService.addReadingLesson(
                course.getId(), module.getId(), owner, "Reading 1", "Body text");
        courseService.addVideoLesson(
                course.getId(), module.getId(), owner, "Video 1", "https://youtu.be/test123");
        Course published = courseService.publishCourse(course.getId(), owner);

        assertTrue(published.isPublished());
        assertFalse(module.getLessons().get(0).isPublished());
        courseService.setLessonPublished(
                course.getId(), module.getId(), module.getLessons().get(0).getId(), owner, true);
        assertTrue(module.getLessons().get(0).isPublished());
        assertEquals(1, courseService.findPublished().size());
        courseService.unpublishCourse(course.getId(), owner);
        assertFalse(courseService.requireOwnedCourse(course.getId(), owner).isPublished());
        assertEquals(0, courseService.findPublished().size());
    }

    @Test
    void otherInstructorCannotModifyOrPublishCourse() {
        Instructor owner =
                userService.ensureInstructor(
                        "Owner", "owner.guard@atc.ac.tz", UUID.randomUUID().toString());
        Instructor intruder =
                userService.ensureInstructor(
                        "Intruder", "intruder.guard@atc.ac.tz", UUID.randomUUID().toString());

        Course course = courseService.createCourse(owner, "Protected Course", "Course desc");
        CourseModule module = courseService.addModule(course.getId(), owner, "Module 1");
        Lesson lesson =
                courseService.addReadingLesson(
                        course.getId(), module.getId(), owner, "Reading", "Text");

        assertThrows(
                AccessDeniedException.class,
                () -> courseService.addModule(course.getId(), intruder, "Unauthorized Module"));
        assertThrows(
                AccessDeniedException.class,
                () -> courseService.renameModule(course.getId(), module.getId(), intruder, "x"));
        assertThrows(
                AccessDeniedException.class,
                () -> courseService.deleteModule(course.getId(), module.getId(), intruder));
        assertThrows(
                AccessDeniedException.class,
                () ->
                        courseService.addReadingLesson(
                                course.getId(), module.getId(), intruder, "R", "Text"));
        assertThrows(
                AccessDeniedException.class,
                () ->
                        courseService.addVideoLesson(
                                course.getId(),
                                module.getId(),
                                intruder,
                                "V",
                                "https://youtu.be/test123"));
        assertThrows(
                AccessDeniedException.class,
                () ->
                        courseService.addPdfLesson(
                                course.getId(), module.getId(), intruder, "PDF", null));
        assertThrows(
                AccessDeniedException.class,
                () ->
                        courseService.editLesson(
                                course.getId(),
                                module.getId(),
                                lesson.getId(),
                                intruder,
                                LessonType.READING,
                                "x",
                                "text",
                                null,
                                null));
        assertThrows(
                AccessDeniedException.class,
                () ->
                        courseService.deleteLesson(
                                course.getId(), module.getId(), lesson.getId(), intruder));
        assertThrows(
                AccessDeniedException.class,
                () ->
                        courseService.setLessonPublished(
                                course.getId(), module.getId(), lesson.getId(), intruder, true));
        assertThrows(
                AccessDeniedException.class,
                () -> courseService.setModulePublished(course.getId(), intruder, true));
        assertThrows(
                AccessDeniedException.class,
                () -> courseService.publishCourse(course.getId(), intruder));
        assertThrows(
                AccessDeniedException.class,
                () -> courseService.unpublishCourse(course.getId(), intruder));
    }

    @Test
    void pdfNotesAreValidatedStoredInDatabaseAndEditable() {
        Instructor owner =
                userService.ensureInstructor(
                        "PDF Owner", "pdf.owner@atc.ac.tz", UUID.randomUUID().toString());
        Course course = courseService.createCourse(owner, "PDF Course", "Course desc");
        CourseModule section = courseService.addModule(course.getId(), owner, "Section");
        byte[] pdf = "%PDF-1.7\nnotes\n%%EOF\n".getBytes(StandardCharsets.US_ASCII);
        MockMultipartFile uploaded = new MockMultipartFile("file", "notes.pdf", "text/plain", pdf);

        Lesson lesson =
                courseService.addPdfLesson(
                        course.getId(), section.getId(), owner, "Notes", uploaded);

        assertEquals(LessonType.PDF_NOTE, lesson.getType());
        assertEquals("notes.pdf", lesson.getPdfFileName());
        assertArrayEquals(pdf, lesson.getPdfData());
        assertFalse(lesson.isPublished());
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        courseService.addPdfLesson(
                                course.getId(),
                                section.getId(),
                                owner,
                                "Spoofed",
                                new MockMultipartFile(
                                        "file",
                                        "notes.pdf",
                                        "application/pdf",
                                        "not a pdf".getBytes(StandardCharsets.US_ASCII))));
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        courseService.addPdfLesson(
                                course.getId(),
                                section.getId(),
                                owner,
                                "Too large",
                                new MockMultipartFile(
                                        "file",
                                        "large.pdf",
                                        "application/pdf",
                                        new byte[(int) CourseService.MAX_PDF_SIZE + 1])));

        MockMultipartFile replacement =
                new MockMultipartFile("file", "updated.pdf", "application/pdf", pdf);
        courseService.editLesson(
                course.getId(),
                section.getId(),
                lesson.getId(),
                owner,
                LessonType.PDF_NOTE,
                "Updated notes",
                null,
                null,
                replacement);
        assertEquals("Updated notes", lesson.getTitle());
        assertEquals("updated.pdf", lesson.getPdfFileName());
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        courseService.addVideoLesson(
                                course.getId(),
                                section.getId(),
                                owner,
                                "External link",
                                "https://youtube.example.evil/watch?v=x"));
    }

    @Test
    void instructorCanEditDeleteAndPublishSectionsAndLessons() {
        Instructor owner =
                userService.ensureInstructor(
                        "Content Owner", "content.owner@atc.ac.tz", UUID.randomUUID().toString());
        Course course = courseService.createCourse(owner, "Content Course", "Description");
        CourseModule section = courseService.addModule(course.getId(), owner, "First section");
        Lesson lesson =
                courseService.addReadingLesson(
                        course.getId(), section.getId(), owner, "Draft", "Initial text");

        courseService.renameModule(course.getId(), section.getId(), owner, "Renamed section");
        courseService.editLesson(
                course.getId(),
                section.getId(),
                lesson.getId(),
                owner,
                LessonType.VIDEO,
                "Video lesson",
                null,
                "https://youtube.com/watch?v=example",
                null);
        assertEquals("Renamed section", section.getTitle());
        assertEquals(LessonType.VIDEO, lesson.getType());
        assertFalse(lesson.isPublished());

        courseService.setLessonPublished(
                course.getId(), section.getId(), lesson.getId(), owner, true);
        assertTrue(lesson.isPublished());
        courseService.setLessonPublished(
                course.getId(), section.getId(), lesson.getId(), owner, false);
        assertFalse(lesson.isPublished());
        courseService.deleteLesson(course.getId(), section.getId(), lesson.getId(), owner);
        assertTrue(section.getLessons().isEmpty());
        courseService.deleteModule(course.getId(), section.getId(), owner);
        assertTrue(course.getModules().isEmpty());
    }

    @Test
    void moduleAssignmentRequiresAdminAndApprovedInstructor() {
        Instructor owner =
                userService.ensureInstructor(
                        "Assignment Owner",
                        "assignment.owner@atc.ac.tz",
                        UUID.randomUUID().toString());
        Instructor next =
                userService.ensureInstructor(
                        "Assignment Next",
                        "assignment.next@atc.ac.tz",
                        UUID.randomUUID().toString());
        Instructor pending =
                users.save(
                        new Instructor(
                                "Pending",
                                "pending-" + UUID.randomUUID() + "@atc.ac.tz",
                                "hash",
                                null,
                                "ICT",
                                "Lecturer",
                                "0712345678",
                                false));
        Course course = courseService.createCourse(owner, "Assignable", "Description");
        Admin admin = new Admin("Admin", "admin.assignment@atc.ac.tz", "hash");

        assertThrows(
                AccessDeniedException.class,
                () -> courseService.assignModule(null, course.getId(), next));
        assertThrows(
                IllegalArgumentException.class,
                () -> courseService.assignModule(admin, course.getId(), pending));

        courseService.assignModule(admin, course.getId(), next);

        assertEquals(
                next.getId(),
                courseService.requireOwnedCourse(course.getId(), next).getInstructor().getId());
        assertThrows(
                AccessDeniedException.class,
                () -> courseService.requireOwnedCourse(course.getId(), owner));
    }

    @Test
    void ensureInstructorRejectsExistingStudentAccount() {
        userService.registerStudent(
                new RegistrationForm(
                        "Student", "student.not.inst@atc.ac.tz", UUID.randomUUID().toString()));

        assertThrows(
                IllegalStateException.class,
                () ->
                        userService.ensureInstructor(
                                "Not Instructor",
                                "student.not.inst@atc.ac.tz",
                                UUID.randomUUID().toString()));
    }

    @Test
    void importedPdfRequiresCourseOwnerAndRemainsDraft() {
        Instructor owner =
                userService.ensureInstructor(
                        "Import Owner", "import.owner@atc.ac.tz", UUID.randomUUID().toString());
        Instructor intruder =
                userService.ensureInstructor(
                        "Import Intruder",
                        "import.intruder@atc.ac.tz",
                        UUID.randomUUID().toString());
        Course course = courseService.createCourse(owner, "Import Course", "Imported notes test");
        byte[] pdf = "%PDF-1.7\nnotes\n%%EOF\n".getBytes(StandardCharsets.US_ASCII);

        assertThrows(
                AccessDeniedException.class,
                () ->
                        courseService.importDraftPdfNote(
                                course.getId(), intruder, "Notes", "notes.pdf", pdf));
        CourseService.ImportedPdf imported =
                courseService.importDraftPdfNote(course.getId(), owner, "Notes", "notes.pdf", pdf);

        assertTrue(imported.created());
        assertFalse(imported.lesson().isPublished());
        assertFalse(
                courseService
                        .importDraftPdfNote(course.getId(), owner, "Notes", "notes.pdf", pdf)
                        .created());
    }

    @Test
    void demoLecturerCreationNeverRepurposesExistingAccount() {
        Instructor existing =
                userService.ensureInstructor(
                        "Existing", "existing.demo@atc.ac.tz", UUID.randomUUID().toString());

        assertThrows(
                IllegalStateException.class,
                () ->
                        userService.ensureDemoInstructor(
                                "Dr. Neema Kileo",
                                existing.getEmail(),
                                UUID.randomUUID().toString(),
                                "DEMO-LECTURER-01",
                                "Information and Communication Technology",
                                "Dr."));
    }
}
