package tz.ac.atc.lms;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import tz.ac.atc.lms.course.Course;
import tz.ac.atc.lms.course.CourseService;
import tz.ac.atc.lms.user.Admin;
import tz.ac.atc.lms.user.Instructor;
import tz.ac.atc.lms.user.UserRepository;
import tz.ac.atc.lms.user.UserService;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
@Transactional
class StageOneContentControllerTest {
    @Autowired MockMvc mvc;
    @Autowired UserService users;
    @Autowired UserRepository userRepository;
    @Autowired CourseService courses;

    @Test
    void instructorCanManageAssignedModuleAndAdminCanReassignIt() throws Exception {
        String ownerEmail = email("owner");
        String nextEmail = email("next");
        Instructor owner =
                users.ensureInstructor("Owner", ownerEmail, UUID.randomUUID().toString());
        Instructor next = users.ensureInstructor("Next", nextEmail, UUID.randomUUID().toString());
        Admin admin =
                userRepository.save(
                        new Admin("Admin", email("admin"), UUID.randomUUID().toString()));
        Course course = courses.createCourse(owner, "Controller Module", "Description");
        var section = courses.addModule(course.getId(), owner, "First section");
        courses.addReadingLesson(course.getId(), section.getId(), owner, "Lesson", "Lesson text");

        mvc.perform(get("/instructor/modules").with(user(ownerEmail).roles("INSTRUCTOR")))
                .andExpect(status().isOk())
                .andExpect(view().name("instructor-modules"))
                .andExpect(content().string(containsString("/instructor/modules")))
                .andExpect(content().string(containsString("/instructor")));
        mvc.perform(
                        get("/instructor/modules/" + course.getId())
                                .with(user(ownerEmail).roles("INSTRUCTOR")))
                .andExpect(status().isOk())
                .andExpect(view().name("instructor-module"))
                .andExpect(content().string(containsString("/instructor/modules")));
        mvc.perform(get("/admin/modules").with(user(admin.getEmail()).roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(view().name("admin-module-assignments"))
                .andExpect(content().string(containsString("/admin/users")))
                .andExpect(content().string(containsString("/admin/modules")));

        mvc.perform(
                        post("/admin/modules/" + course.getId() + "/assign")
                                .param("lecturerId", next.getId().toString())
                                .with(user(admin.getEmail()).roles("ADMIN"))
                                .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/modules"));

        assertEquals(
                next.getId(),
                courses.requireOwnedCourse(course.getId(), next).getInstructor().getId());
        mvc.perform(
                        get("/instructor/modules/" + course.getId())
                                .with(user(ownerEmail).roles("INSTRUCTOR")))
                .andExpect(status().isForbidden());
        mvc.perform(
                        get("/instructor/modules/" + course.getId())
                                .with(user(nextEmail).roles("INSTRUCTOR")))
                .andExpect(status().isOk());
    }

    private static String email(String prefix) {
        return prefix + "-" + UUID.randomUUID() + "@atc.ac.tz";
    }
}
