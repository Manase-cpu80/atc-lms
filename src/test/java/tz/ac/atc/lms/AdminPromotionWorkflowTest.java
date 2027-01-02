package tz.ac.atc.lms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import tz.ac.atc.lms.admin.AcademicCatalogueService;
import tz.ac.atc.lms.admin.AcademicReferenceKind;
import tz.ac.atc.lms.admin.AdminPromotionService;
import tz.ac.atc.lms.admin.StudentPromotionCarryRepository;
import tz.ac.atc.lms.admin.StudentPromotionDecision;
import tz.ac.atc.lms.admin.StudentPromotionRepository;
import tz.ac.atc.lms.course.Course;
import tz.ac.atc.lms.course.CourseRepository;
import tz.ac.atc.lms.user.Admin;
import tz.ac.atc.lms.user.Student;
import tz.ac.atc.lms.user.StudentAcademicStatus;
import tz.ac.atc.lms.user.UserRepository;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
@Transactional
class AdminPromotionWorkflowTest {
    private static final String PROGRAMME = "Bachelor of Computer Science";

    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired CourseRepository courses;
    @Autowired StudentPromotionRepository promotions;
    @Autowired StudentPromotionCarryRepository carries;
    @Autowired AdminPromotionService service;
    @Autowired AcademicCatalogueService academic;

    @Test
    void previewAndConfirmRecordsPromotionsRepeatersGraduatesAndCarriedModules() {
        Admin admin = users.save(new Admin("Promotion Admin", email("admin"), "hash"));
        Student promoted = student("promoted", "REG-PROMOTED");
        Student repeated = student("repeated", "REG-REPEATED");
        Student graduated = student("graduated", "REG-GRADUATED");
        users.saveAll(List.of(promoted, repeated, graduated));
        Course carried =
                courses.save(
                        new Course(
                                "Programming Fundamentals",
                                "Curriculum module",
                                null,
                                PROGRAMME,
                                7,
                                1,
                                null,
                                null,
                                null));
        String academicYear = "2098/2099";
        academic.create(
                admin.getId(), AcademicReferenceKind.ACADEMIC_YEAR, academicYear, null, null);

        assertEquals(3, service.preview(admin.getId(), PROGRAMME, "7-1", 1).size());
        assertEquals(
                3,
                service.confirm(
                        admin.getId(),
                        PROGRAMME,
                        "7-1",
                        1,
                        academicYear,
                        List.of(
                                new AdminPromotionService.PromotionCommand(
                                        promoted.getId(),
                                        StudentPromotionDecision.PROMOTE,
                                        "7-2",
                                        2,
                                        List.of(carried.getId())),
                                new AdminPromotionService.PromotionCommand(
                                        repeated.getId(),
                                        StudentPromotionDecision.REPEAT,
                                        null,
                                        null,
                                        List.of()),
                                new AdminPromotionService.PromotionCommand(
                                        graduated.getId(),
                                        StudentPromotionDecision.GRADUATE,
                                        null,
                                        null,
                                        List.of()))));

        Student savedPromoted = (Student) users.findById(promoted.getId()).orElseThrow();
        Student savedRepeated = (Student) users.findById(repeated.getId()).orElseThrow();
        Student savedGraduate = (Student) users.findById(graduated.getId()).orElseThrow();
        assertEquals("7-2", savedPromoted.getNtaLevel());
        assertEquals(2, savedPromoted.getYearOfStudy());
        assertEquals("7-1", savedRepeated.getNtaLevel());
        assertEquals(1, savedRepeated.getYearOfStudy());
        assertEquals(StudentAcademicStatus.GRADUATED, savedGraduate.getAcademicStatus());
        assertEquals(3, promotions.count());
        assertEquals(1, carries.count());
        assertEquals(3, service.history(admin.getId()).size());
    }

    @Test
    void nonAdminCannotPreviewOrOpenSemesterEndPages() throws Exception {
        Student student = users.save(student("unauthorized", "REG-UNAUTHORIZED"));
        assertThrows(
                AccessDeniedException.class,
                () -> service.preview(student.getId(), PROGRAMME, "7-1", 1));

        mvc.perform(get("/admin/promotions").with(user(student.getEmail()).roles("STUDENT")))
                .andExpect(status().isForbidden());
        mvc.perform(
                        post("/admin/promotions/preview")
                                .with(user(student.getEmail()).roles("STUDENT"))
                                .with(csrf())
                                .param("programme", PROGRAMME)
                                .param("ntaLevel", "7-1")
                                .param("yearOfStudy", "1")
                                .param("academicYear", "2098/2099"))
                .andExpect(status().isForbidden());
        mvc.perform(
                        post("/admin/promotions/confirm")
                                .with(user(student.getEmail()).roles("STUDENT"))
                                .with(csrf())
                                .param("programme", PROGRAMME)
                                .param("ntaLevel", "7-1")
                                .param("yearOfStudy", "1")
                                .param("academicYear", "2098/2099"))
                .andExpect(status().isForbidden());
        mvc.perform(
                        get("/admin/promotions/history")
                                .with(user(student.getEmail()).roles("STUDENT")))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCanRenderSemesterEndCohortForm() throws Exception {
        Admin admin = users.save(new Admin("Promotion Form Admin", email("form-admin"), "hash"));
        mvc.perform(get("/admin/promotions").with(user(admin.getEmail()).roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(view().name("admin-promotions"));
    }

    private Student student(String key, String registrationNumber) {
        return new Student(
                "Student " + key,
                email(key),
                "hash",
                registrationNumber,
                "Information and Communication Technology",
                PROGRAMME,
                "7-1",
                1,
                "0712345678");
    }

    private static String email(String key) {
        return key + "-" + UUID.randomUUID() + "@example.com";
    }
}
