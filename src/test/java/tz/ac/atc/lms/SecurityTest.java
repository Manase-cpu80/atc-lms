package tz.ac.atc.lms;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import tz.ac.atc.lms.user.Admin;
import tz.ac.atc.lms.user.Instructor;
import tz.ac.atc.lms.user.RegistrationForm;
import tz.ac.atc.lms.user.Student;
import tz.ac.atc.lms.user.User;
import tz.ac.atc.lms.user.UserRepository;
import tz.ac.atc.lms.user.UserService;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
class SecurityTest {
    private static final String STUDENT_EMAIL = "student.access@atc.ac.tz";
    private static final String INSTRUCTOR_EMAIL = "instructor.access@atc.ac.tz";
    private static final String ADMIN_EMAIL = "admin.access@atc.ac.tz";

    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired UserService userService;

    @BeforeEach
    void addDashboardUsers() {
        saveIfMissing(new Student("Student", STUDENT_EMAIL, "test-hash"));
        saveIfMissing(new Instructor("Instructor", INSTRUCTOR_EMAIL, "test-hash"));
        saveIfMissing(new Admin("Admin", ADMIN_EMAIL, "test-hash"));
    }

    @Test
    void eachRoleCanOpenItsOwnDashboard() throws Exception {
        assertDashboard(STUDENT_EMAIL, "STUDENT", "/student");
        assertDashboard(INSTRUCTOR_EMAIL, "INSTRUCTOR", "/instructor");
        assertDashboard(ADMIN_EMAIL, "ADMIN", "/admin");
    }

    @Test
    void adminDashboardUsesSidebarInsteadOfRepeatingNavigationButtons() throws Exception {
        String html =
                mvc.perform(get("/admin").with(user(ADMIN_EMAIL).roles("ADMIN")))
                        .andExpect(status().isOk())
                        .andReturn()
                        .getResponse()
                        .getContentAsString();

        assertTrue(html.contains("href=\"/admin/users\""));
        assertTrue(html.contains("href=\"/admin/modules\""));
        assertFalse(html.contains("Approve lecturers"));
        assertFalse(html.contains("Assign curriculum modules"));
    }

    @Test
    void usersCannotOpenDashboardsForOtherRoles() throws Exception {
        assertForbidden(STUDENT_EMAIL, "STUDENT", "/instructor");
        assertForbidden(STUDENT_EMAIL, "STUDENT", "/admin");
        assertForbidden(INSTRUCTOR_EMAIL, "INSTRUCTOR", "/student");
        assertForbidden(INSTRUCTOR_EMAIL, "INSTRUCTOR", "/admin");
        assertForbidden(ADMIN_EMAIL, "ADMIN", "/student");
        assertForbidden(ADMIN_EMAIL, "ADMIN", "/instructor");
    }

    @Test
    void stageOneActionsRejectRolesWithoutPermission() throws Exception {
        assertForbidden(STUDENT_EMAIL, "STUDENT", "/instructor/modules");
        assertForbidden(STUDENT_EMAIL, "STUDENT", "/instructor/modules/1");
        assertForbidden(ADMIN_EMAIL, "ADMIN", "/instructor/modules");
        assertForbidden(STUDENT_EMAIL, "STUDENT", "/admin/modules");
        assertForbidden(INSTRUCTOR_EMAIL, "INSTRUCTOR", "/admin/modules");

        String[] instructorPosts = {
            "/instructor/modules/1/sections",
            "/instructor/modules/1/sections/1/edit",
            "/instructor/modules/1/sections/1/delete",
            "/instructor/modules/1/publish",
            "/instructor/modules/1/unpublish",
            "/instructor/modules/1/sections/1/lessons",
            "/instructor/modules/1/sections/1/lessons/1/edit",
            "/instructor/modules/1/sections/1/lessons/1/delete",
            "/instructor/modules/1/sections/1/lessons/1/publish",
            "/instructor/modules/1/sections/1/lessons/1/unpublish"
        };
        for (String path : instructorPosts) {
            mvc.perform(post(path).with(user(STUDENT_EMAIL).roles("STUDENT")).with(csrf()))
                    .andExpect(status().isForbidden());
        }
        mvc.perform(
                        post("/admin/modules/1/assign")
                                .param("lecturerId", "1")
                                .with(user(STUDENT_EMAIL).roles("STUDENT"))
                                .with(csrf()))
                .andExpect(status().isForbidden());
        mvc.perform(
                        post("/admin/modules/1/assign")
                                .param("lecturerId", "1")
                                .with(user(INSTRUCTOR_EMAIL).roles("INSTRUCTOR"))
                                .with(csrf()))
                .andExpect(status().isForbidden());

        mvc.perform(
                        get("/student/modules/1/lessons/1/notes")
                                .with(user(INSTRUCTOR_EMAIL).roles("INSTRUCTOR")))
                .andExpect(status().isForbidden());
        mvc.perform(
                        post("/student/modules/1/lessons/1/complete")
                                .with(user(INSTRUCTOR_EMAIL).roles("INSTRUCTOR"))
                                .with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    void signedOutVisitorsCanLoadTheCollegeLogo() throws Exception {
        mvc.perform(get("/images/atc-logo.png"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/png"));
    }

    @Test
    void userServiceLoadsNormalizedEmailsAndRoles() {
        var details = userService.loadUserByUsername("  " + STUDENT_EMAIL.toUpperCase() + "  ");

        assertEquals(STUDENT_EMAIL, details.getUsername());
        assertTrue(
                details.getAuthorities().stream()
                        .anyMatch(a -> a.getAuthority().equals("ROLE_STUDENT")));
    }

    @Test
    void userServiceRejectsDuplicateRegistration() {
        var form = new RegistrationForm("New Student", "new.student@atc.ac.tz", "secret-pass");

        assertTrue(userService.registerStudent(form));
        assertFalse(userService.registerStudent(form));
    }

    @Test
    void registrationCreatesAStudentWithAHashedPassword() throws Exception {
        mvc.perform(
                        post("/register")
                                .with(csrf())
                                .param("name", "Asha")
                                .param("email", "Asha@atc.ac.tz")
                                .param("password", "secret-pass")
                                .param("role", "ADMIN"))
                .andExpect(redirectedUrl("/login?registered"));

        var saved = users.findByEmail("asha@atc.ac.tz").orElseThrow();
        assertEquals("PENDING", saved.role());
        assertNotEquals("secret-pass", saved.getPasswordHash());
    }

    private void saveIfMissing(User user) {
        if (!users.existsByEmail(user.getEmail())) {
            users.save(user);
        }
    }

    private void assertDashboard(String email, String role, String path) throws Exception {
        mvc.perform(get(path).with(user(email).roles(role)))
                .andExpect(status().isOk())
                .andExpect(view().name(role.equals("ADMIN") ? "admin-dashboard" : "dashboard"))
                .andExpect(
                        content()
                                .string(
                                        org.hamcrest.Matchers.not(
                                                org.hamcrest.Matchers.containsString("soon"))));
    }

    private void assertForbidden(String email, String role, String path) throws Exception {
        mvc.perform(get(path).with(user(email).roles(role))).andExpect(status().isForbidden());
    }
}
