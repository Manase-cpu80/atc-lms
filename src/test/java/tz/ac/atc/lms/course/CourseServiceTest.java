package tz.ac.atc.lms.course;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import tz.ac.atc.lms.user.Instructor;
import tz.ac.atc.lms.user.RegistrationForm;
import tz.ac.atc.lms.user.UserService;

@SpringBootTest
@ActiveProfiles("local")
@Transactional
class CourseServiceTest {
    @Autowired CourseService courseService;
    @Autowired UserService userService;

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
                course.getId(), module.getId(), owner, "Video 1", "https://example.com/v");
        Course published = courseService.publishCourse(course.getId(), owner);

        assertTrue(published.isPublished());
        assertEquals(1, courseService.findPublished().size());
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

        assertThrows(
                AccessDeniedException.class,
                () -> courseService.addModule(course.getId(), intruder, "Unauthorized Module"));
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
                                "https://example.com"));
        assertThrows(
                AccessDeniedException.class,
                () -> courseService.publishCourse(course.getId(), intruder));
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
}
