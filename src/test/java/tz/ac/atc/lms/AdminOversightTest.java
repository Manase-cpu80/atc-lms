package tz.ac.atc.lms;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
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
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import tz.ac.atc.lms.admin.AdminAuditService;
import tz.ac.atc.lms.admin.AdminReportService;
import tz.ac.atc.lms.admin.AnnouncementService;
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
class AdminOversightTest {
    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired CourseRepository courses;
    @Autowired AnnouncementService announcements;
    @Autowired AdminAuditService audit;
    @Autowired AdminReportService reports;

    private Admin admin;
    private Instructor first;
    private Instructor second;
    private Course firstCourse;
    private Course secondCourse;

    @BeforeEach
    void setup() {
        admin = users.save(new Admin("Audit Admin", email("admin"), "hash"));
        first =
                users.save(
                        new Instructor(
                                "First Lecturer",
                                email("first"),
                                "hash",
                                "STA-" + UUID.randomUUID(),
                                "ICT",
                                "Lecturer",
                                "0712345678",
                                true));
        second =
                users.save(
                        new Instructor(
                                "Second Lecturer",
                                email("second"),
                                "hash",
                                "STA-" + UUID.randomUUID(),
                                "ICT",
                                "Lecturer",
                                "0712345679",
                                true));
        firstCourse = courses.save(new Course("First owned module", "Description", first));
        secondCourse = courses.save(new Course("Second owned module", "Description", second));
    }

    @Test
    void lecturerAnnouncementRequiresOwnershipAndOnlyAppearsToItsStudentsAndLecturer() {
        announcements.create(admin.getId(), "Campus update", "Everyone can see this", null);
        announcements.create(
                first.getId(), "Module update", "First module only", firstCourse.getId());

        var firstVisible = announcements.visibleTo(first);
        var secondVisible = announcements.visibleTo(second);
        var student = users.save(new Student("Announcement Student", email("student"), "hash"));
        assertEquals(2, firstVisible.size());
        assertEquals(1, secondVisible.size());
        assertEquals(1, announcements.visibleTo(student).size());
        org.junit.jupiter.api.Assertions.assertThrows(
                org.springframework.security.access.AccessDeniedException.class,
                () ->
                        announcements.create(
                                first.getId(), "Not mine", "Blocked", secondCourse.getId()));
    }

    @Test
    void adminAuditAndReportsAreAdminOnlyAndAdminMutationsAreRecordedWithoutPayload()
            throws Exception {
        Student student = users.save(new Student("Target student", email("target"), "secret-hash"));
        mvc.perform(
                        post("/admin/users/" + student.getId() + "/disable")
                                .with(user(admin.getEmail()).roles("ADMIN"))
                                .with(csrf()))
                .andExpect(status().is3xxRedirection());
        var events = audit.latest(0, 25);
        assertTrue(
                events.getContent().stream()
                        .anyMatch(event -> event.getAction().contains("/disable")));
        assertTrue(
                events.getContent().stream()
                        .noneMatch(event -> event.getAction().contains("secret-hash")));
        assertTrue(reports.reports().modules() >= 2);

        mvc.perform(get("/admin/audit").with(user(admin.getEmail()).roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Admin audit log")))
                .andExpect(content().string(not(containsString("secret-hash"))));
        mvc.perform(get("/admin/reports").with(user(admin.getEmail()).roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(
                        content()
                                .string(
                                        containsString(
                                                "No quiz submissions have been recorded yet")));
        Student activeStudent = users.save(new Student("Active student", email("active"), "hash"));
        mvc.perform(get("/admin/audit").with(user(activeStudent.getEmail()).roles("STUDENT")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/admin/reports").with(user(activeStudent.getEmail()).roles("STUDENT")))
                .andExpect(status().isForbidden());
        mvc.perform(
                        post("/announcements")
                                .with(user(activeStudent.getEmail()).roles("STUDENT"))
                                .with(csrf())
                                .param("title", "No")
                                .param("body", "No"))
                .andExpect(status().isForbidden());
    }

    @Test
    void announcementPageIsAvailableToSignedInRolesAndIncludesOnlyVisibleEntries()
            throws Exception {
        announcements.create(admin.getId(), "Shared notice", "Campus", null);
        mvc.perform(get("/announcements").with(user(first.getEmail()).roles("INSTRUCTOR")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Shared notice")));
        mvc.perform(get("/announcements").with(user(admin.getEmail()).roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Shared notice")));
    }

    @Test
    void departmentHeadCannotAccessCollegeWideOversightOrPostAnnouncements() throws Exception {
        HeadOfDepartment head =
                users.save(new HeadOfDepartment("Department Head", email("head"), "hash", "ICT"));
        mvc.perform(get("/admin/audit").with(user(head.getEmail()).roles("HEAD_OF_DEPARTMENT")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/admin/reports").with(user(head.getEmail()).roles("HEAD_OF_DEPARTMENT")))
                .andExpect(status().isForbidden());
        mvc.perform(
                        post("/announcements")
                                .with(user(head.getEmail()).roles("HEAD_OF_DEPARTMENT"))
                                .with(csrf())
                                .param("title", "No")
                                .param("body", "No"))
                .andExpect(status().isForbidden());
    }

    private static String email(String prefix) {
        return prefix + "-" + UUID.randomUUID() + "@atc.ac.tz";
    }
}
