package tz.ac.atc.lms;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import tz.ac.atc.lms.course.Course;
import tz.ac.atc.lms.course.CourseRepository;
import tz.ac.atc.lms.course.StudentCurriculumService;
import tz.ac.atc.lms.user.Instructor;
import tz.ac.atc.lms.user.Student;
import tz.ac.atc.lms.user.UserRepository;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
@Transactional
class StudentCurriculumSecurityTest {
    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired CourseRepository courses;
    @Autowired StudentCurriculumService curriculum;

    @Test
    void levelSevenOneAndTwoMapToTheirOwnSemesterHalves() {
        Instructor instructor = instructor();
        saveModule(instructor, "Bachelor of Information Technology", 7, 1, "Semester one");
        saveModule(instructor, "Bachelor of Information Technology", 7, 2, "Semester two");
        saveModule(instructor, "Bachelor of Information Technology", 7, 3, "Semester three");
        saveModule(instructor, "Bachelor of Information Technology", 7, 4, "Semester four");

        var firstHalf = curriculum.modulesFor(student("Information Technology", "7-1"));
        var secondHalf = curriculum.modulesFor(student("Information Technology", "7-2"));

        assertEquals(java.util.Set.of(1, 2), firstHalf.keySet());
        assertEquals(java.util.Set.of(3, 4), secondHalf.keySet());
    }

    @Test
    void mapsOnboardingProgrammeNameAndListsModulesWithoutLessons() throws Exception {
        Instructor instructor = instructor();
        Course module =
                saveModule(
                        instructor,
                        "Diploma in Information Technology",
                        4,
                        1,
                        "ComputerFundamentals and Applications");
        Student student = student("Information Technology", "4");
        users.save(student);

        var groups = curriculum.modulesFor(student);

        assertEquals(6, groups.get(1).size());
        var summary =
                groups.get(1).stream()
                        .filter(item -> item.module().name().equals(module.getTitle()))
                        .findFirst()
                        .orElseThrow();
        assertEquals(module.getId(), summary.course().getId());
        assertEquals(0, summary.publishedLessonCount());
        mvc.perform(get("/student").with(user(student.getEmail()).roles("STUDENT")))
                .andExpect(status().isOk())
                .andExpect(
                        content().string(containsString("ComputerFundamentals and Applications")))
                .andExpect(content().string(containsString("No lessons yet")));
    }

    @Test
    void nonIctProgrammeShowsNoMatchingModules() throws Exception {
        Student student = student("Automotive Engineering", "4");

        mvc.perform(get("/student").with(user(student.getEmail()).roles("STUDENT")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("No modules match your programme")));
    }

    @Test
    void studentCannotOpenAnotherProgrammeOrLevelModule() throws Exception {
        Instructor instructor = instructor();
        Course otherProgramme =
                saveModule(instructor, "Diploma in Computer Science", 4, 1, "CS module");
        Course otherLevel =
                saveModule(instructor, "Diploma in Information Technology", 5, 1, "IT level five");
        Student student = student("Information Technology", "4");
        users.save(student);

        assertThrows(
                AccessDeniedException.class,
                () -> curriculum.requireStudentModule(student, otherProgramme.getId()));
        assertThrows(
                AccessDeniedException.class,
                () -> curriculum.requireStudentModule(student, otherLevel.getId()));
        mvc.perform(
                        get("/student/modules/" + otherProgramme.getId())
                                .with(user(student.getEmail()).roles("STUDENT")))
                .andExpect(status().isForbidden());
        mvc.perform(
                        get("/student/modules/" + otherLevel.getId())
                                .with(user(student.getEmail()).roles("STUDENT")))
                .andExpect(status().isForbidden());
    }

    @Test
    void publishedModuleOpensLessonPageWithProgressAndLessonContent() throws Exception {
        Instructor instructor = instructor();
        Course course =
                saveModule(
                        instructor,
                        "Diploma in Information Technology",
                        4,
                        1,
                        "ComputerFundamentals and Applications");
        var module = course.addModule("Computer basics content");
        module.addReadingLesson("Hardware overview", "Parts of a computer");
        course.publish();
        courses.saveAndFlush(course);
        long lessonId = course.getModules().get(0).getLessons().get(0).getId();
        Student student = student("Information Technology", "4");

        mvc.perform(
                        get("/student/modules/" + course.getId())
                                .with(user(student.getEmail()).roles("STUDENT")))
                .andExpect(status().isOk())
                .andExpect(view().name("student-module"));
        mvc.perform(
                        get("/student/modules/" + course.getId() + "/lessons/" + lessonId)
                                .with(user(student.getEmail()).roles("STUDENT")))
                .andExpect(status().isOk())
                .andExpect(view().name("student-lesson"))
                .andExpect(content().string(containsString("Lesson 1 of 1")))
                .andExpect(content().string(containsString("Parts of a computer")));
    }

    private Instructor instructor() {
        Instructor instructor =
                new Instructor("Curriculum Instructor", email("instructor"), "hash");
        return users.save(instructor);
    }

    private Course saveModule(
            Instructor instructor, String programme, int ntaLevel, int semester, String title) {
        Course course =
                new Course(
                        title,
                        "Description",
                        instructor,
                        programme,
                        ntaLevel,
                        semester,
                        null,
                        null,
                        null);
        return courses.saveAndFlush(course);
    }

    private Student student(String programme, String ntaLevel) {
        return users.save(
                new Student(
                        "Curriculum Student",
                        email("student"),
                        "hash",
                        "REG-" + UUID.randomUUID(),
                        "Information and Communication Technology",
                        programme,
                        ntaLevel,
                        1,
                        "0712345678"));
    }

    private static String email(String prefix) {
        return prefix + "-" + UUID.randomUUID() + "@atc.ac.tz";
    }
}
