package tz.ac.atc.lms;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import tz.ac.atc.lms.course.Course;
import tz.ac.atc.lms.course.CourseRepository;
import tz.ac.atc.lms.user.Admin;
import tz.ac.atc.lms.user.Instructor;
import tz.ac.atc.lms.user.UserRepository;
import tz.ac.atc.lms.user.UserService;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
@Transactional
class AdminModuleFilterTest {
    @Autowired MockMvc mvc;
    @Autowired CourseRepository courses;
    @Autowired UserRepository userRepository;
    @Autowired UserService users;

    private Admin admin;

    @BeforeEach
    void createModules() {
        admin = userRepository.save(new Admin("Admin", email("admin"), "test-hash"));
        Instructor instructor = users.ensureInstructor("Lecturer", email("lecturer"), "test-pass");

        addModule(instructor, "Diploma in Information Technology", 4, 1, "Diploma year one first");
        addModule(instructor, "Diploma in Information Technology", 4, 2, "Diploma year one second");
        addModule(instructor, "Diploma in Information Technology", 5, 2, "Diploma year two second");
        addModule(
                instructor, "Bachelor of Information Technology", 7, 2, "Bachelor year one second");
        addModule(
                instructor, "Bachelor of Information Technology", 7, 3, "Bachelor year two third");
        addModule(
                instructor,
                "Bachelor of Information Technology",
                8,
                1,
                "Bachelor year three first");
    }

    @Test
    void adminCanFilterModulesByCourseYearAndSemester() throws Exception {
        mvc.perform(
                        get("/admin/modules")
                                .param("course", "Bachelor of Information Technology")
                                .param("yearOfStudy", "1")
                                .param("semester", "2")
                                .with(user(admin.getEmail()).roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(view().name("admin-module-assignments"))
                .andExpect(content().string(containsString("Bachelor year one second")))
                .andExpect(content().string(not(containsString("Bachelor year two third"))))
                .andExpect(content().string(not(containsString("Bachelor year three first"))))
                .andExpect(content().string(not(containsString("Diploma year one second"))));
    }

    @Test
    void yearFilterUsesTheOnboardingNtaYearMapping() throws Exception {
        mvc.perform(
                        get("/admin/modules")
                                .param("yearOfStudy", "2")
                                .with(user(admin.getEmail()).roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Diploma year two second")))
                .andExpect(content().string(containsString("Bachelor year two third")))
                .andExpect(content().string(not(containsString("Bachelor year one second"))))
                .andExpect(content().string(not(containsString("Bachelor year three first"))));
    }

    @Test
    void nonAdminsCannotOpenFilteredModuleList() throws Exception {
        mvc.perform(
                        get("/admin/modules")
                                .param("course", "Bachelor of Information Technology")
                                .param("yearOfStudy", "1")
                                .param("semester", "2")
                                .with(user(email("student")).roles("STUDENT")))
                .andExpect(status().isForbidden());
    }

    private void addModule(
            Instructor instructor, String programme, int ntaLevel, int semester, String title) {
        courses.saveAndFlush(
                new Course(
                        title,
                        "Description",
                        instructor,
                        programme,
                        ntaLevel,
                        semester,
                        null,
                        null,
                        null));
    }

    private static String email(String prefix) {
        return prefix + "-" + UUID.randomUUID() + "@atc.ac.tz";
    }
}
