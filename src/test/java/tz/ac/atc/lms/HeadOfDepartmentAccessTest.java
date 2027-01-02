package tz.ac.atc.lms;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import tz.ac.atc.lms.admin.AcademicReference;
import tz.ac.atc.lms.admin.AcademicReferenceKind;
import tz.ac.atc.lms.admin.AcademicReferenceRepository;
import tz.ac.atc.lms.admin.AdminRoleService;
import tz.ac.atc.lms.admin.HeadOfDepartmentService;
import tz.ac.atc.lms.course.Course;
import tz.ac.atc.lms.course.CourseRepository;
import tz.ac.atc.lms.user.Admin;
import tz.ac.atc.lms.user.HeadOfDepartment;
import tz.ac.atc.lms.user.Instructor;
import tz.ac.atc.lms.user.Student;
import tz.ac.atc.lms.user.UserRepository;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
@Transactional
class HeadOfDepartmentAccessTest {
    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired CourseRepository courses;
    @Autowired AcademicReferenceRepository references;
    @Autowired HeadOfDepartmentService department;
    @Autowired AdminRoleService roles;

    private Admin admin;
    private HeadOfDepartment ictHead;
    private Student student;
    private Instructor lecturer;

    @BeforeEach
    void setUp() {
        admin = users.save(new Admin("Admin", email("admin"), "hash"));
        ictHead = users.save(new HeadOfDepartment("ICT Head", email("ict-head"), "hash", "ICT"));
        student =
                users.save(
                        new Student(
                                "Student",
                                email("student"),
                                "hash",
                                "REG-" + UUID.randomUUID(),
                                "ICT",
                                "ICT programme",
                                "4",
                                1,
                                "0712345678"));
        lecturer =
                users.save(
                        new Instructor(
                                "Lecturer",
                                email("lecturer"),
                                "hash",
                                "STA-" + UUID.randomUUID(),
                                "ICT",
                                "Lecturer",
                                "0712345678",
                                true));
        references.save(new AcademicReference(AcademicReferenceKind.DEPARTMENT, "ICT", null, null));
        references.save(
                new AcademicReference(AcademicReferenceKind.DEPARTMENT, "Business", null, null));
        references.save(
                new AcademicReference(
                        AcademicReferenceKind.PROGRAMME, "ICT programme", "ICT", "D"));
        references.save(
                new AcademicReference(
                        AcademicReferenceKind.PROGRAMME, "Business programme", "Business", "D"));
        courses.save(
                new Course(
                        "ICT module",
                        "ICT module",
                        lecturer,
                        "ICT programme",
                        4,
                        1,
                        "ICT-1",
                        10,
                        1));
        courses.save(
                new Course(
                        "Business module",
                        "Business module",
                        lecturer,
                        "Business programme",
                        4,
                        1,
                        "BUS-1",
                        10,
                        1));
        courses.flush();
    }

    @Test
    void departmentHeadSeesOnlyItsOwnModulesAndOtherRolesAreDenied() throws Exception {
        mvc.perform(get("/hod/modules").with(user(ictHead.getEmail()).roles("HEAD_OF_DEPARTMENT")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("ICT module")))
                .andExpect(content().string(not(containsString("Business module"))))
                .andExpect(content().string(not(containsString("/admin/users"))));
        mvc.perform(get("/hod/modules").with(user(student.getEmail()).roles("STUDENT")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/hod/modules").with(user(lecturer.getEmail()).roles("INSTRUCTOR")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/hod/modules").with(user(admin.getEmail()).roles("ADMIN")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/admin/users").with(user(ictHead.getEmail()).roles("HEAD_OF_DEPARTMENT")))
                .andExpect(status().isForbidden());
        assertThrows(AccessDeniedException.class, () -> department.modules(student.getId()));
    }

    @Test
    void onlyAdminsCanCreateDepartmentHeadsWithOneTimeSetupLinks() throws Exception {
        assertThrows(
                AccessDeniedException.class,
                () ->
                        roles.createHeadOfDepartment(
                                student.getId(), "New Head", email("new"), "ICT"));
        String newHeadEmail = email("new-head");
        mvc.perform(
                        post("/admin/heads")
                                .with(user(admin.getEmail()).roles("ADMIN"))
                                .with(csrf())
                                .param("name", "New Head")
                                .param("email", newHeadEmail)
                                .param("department", "ICT"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("One-time setup link")))
                .andExpect(content().string(containsString("/password-reset?token=")));
        var created = users.findByEmail(newHeadEmail).orElseThrow();
        assertInstanceOf(HeadOfDepartment.class, created);
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        roles.createHeadOfDepartment(
                                admin.getId(), "Other Head", created.getEmail(), "ICT"));
    }

    private static String email(String label) {
        return label + "-" + UUID.randomUUID() + "@atc.ac.tz";
    }
}
