package tz.ac.atc.lms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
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
import tz.ac.atc.lms.course.CourseService;
import tz.ac.atc.lms.course.Lesson;
import tz.ac.atc.lms.user.Admin;
import tz.ac.atc.lms.user.Instructor;
import tz.ac.atc.lms.user.Student;
import tz.ac.atc.lms.user.UserRepository;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
@Transactional
class SidebarRenderingTest {
    private static final Pattern ANCHOR = Pattern.compile("<a\\b([^>]*)>(.*?)</a>", Pattern.DOTALL);
    private static final Pattern HREF = Pattern.compile("\\bhref=\"([^\"]+)\"");
    private static final Pattern CLASS = Pattern.compile("\\bclass=\"([^\"]*)\"");

    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired CourseRepository courses;
    @Autowired CourseService courseService;

    private Student student;
    private Instructor instructor;
    private Admin admin;
    private Course course;
    private long lessonId;

    @BeforeEach
    void createUsersAndModule() {
        student =
                users.save(
                        new Student(
                                "Sidebar Student",
                                email("student"),
                                "hash",
                                "REG-" + UUID.randomUUID(),
                                "Information and Communication Technology",
                                "Information Technology",
                                "4",
                                1,
                                "0712345678"));
        instructor = users.save(new Instructor("Sidebar Instructor", email("lecturer"), "hash"));
        admin = users.save(new Admin("Sidebar Admin", email("admin"), "hash"));

        course =
                courses.saveAndFlush(
                        new Course(
                                "Sidebar Test Module",
                                "Test module",
                                instructor,
                                "Diploma in Information Technology",
                                4,
                                1,
                                null,
                                null,
                                null));
        var section = courseService.addModule(course.getId(), instructor, "Sidebar section");
        Lesson lesson =
                courseService.addReadingLesson(
                        course.getId(),
                        section.getId(),
                        instructor,
                        "Sidebar lesson",
                        "Lesson text");
        lesson.publish();
        course.publish();
        courses.saveAndFlush(course);
        lessonId = lesson.getId();
    }

    @Test
    void studentMenuIsCompleteAndExclusiveOnEveryStudentPage() throws Exception {
        assertMenu(
                student.getEmail(),
                "STUDENT",
                "/student",
                List.of(
                        new PageVariant("/student", "My courses"),
                        new PageVariant("/student/quizzes", "Quizzes"),
                        new PageVariant("/student/grades", "Grades"),
                        new PageVariant("/announcements", "Announcements"),
                        new PageVariant("/student/modules/" + course.getId(), "My courses"),
                        new PageVariant(
                                "/student/modules/" + course.getId() + "/lessons/" + lessonId,
                                "My courses")),
                List.of(
                        new MenuItem("/student", "Dashboard", false),
                        new MenuItem("/student", "My courses", true),
                        new MenuItem("/student/quizzes", "Quizzes", false),
                        new MenuItem("/student/grades", "Grades", false),
                        new MenuItem("/announcements", "Announcements", false)),
                List.of("/instructor", "/admin"));
    }

    @Test
    void instructorMenuIsCompleteAndExclusiveOnEveryInstructorPage() throws Exception {
        assertMenu(
                instructor.getEmail(),
                "INSTRUCTOR",
                "/instructor",
                List.of(
                        new PageVariant("/instructor", "Dashboard"),
                        new PageVariant("/instructor/modules", "My modules"),
                        new PageVariant("/instructor/quizzes", "Quizzes"),
                        new PageVariant("/instructor/results", "Results"),
                        new PageVariant("/announcements", "Announcements"),
                        new PageVariant("/instructor/modules/" + course.getId(), "My modules")),
                List.of(
                        new MenuItem("/instructor", "Dashboard", true),
                        new MenuItem("/instructor/modules", "My modules", false),
                        new MenuItem("/instructor/quizzes", "Quizzes", false),
                        new MenuItem("/instructor/results", "Results", false),
                        new MenuItem("/announcements", "Announcements", false)),
                List.of("/student", "/admin"));
    }

    @Test
    void adminMenuIsCompleteAndExclusiveOnEveryAdminPage() throws Exception {
        assertMenu(
                admin.getEmail(),
                "ADMIN",
                "/admin",
                List.of(
                        new PageVariant("/admin", "Dashboard"),
                        new PageVariant("/admin/users", "Users"),
                        new PageVariant("/admin/lecturers", "Users"),
                        new PageVariant("/admin/modules", "Modules"),
                        new PageVariant("/admin/academic", "Academic setup"),
                        new PageVariant("/admin/promotions", "Semester end"),
                        new PageVariant("/admin/promotions/history", "Semester end"),
                        new PageVariant("/admin/results", "Results"),
                        new PageVariant("/admin/heads", "Department heads"),
                        new PageVariant("/admin/security", "Security"),
                        new PageVariant("/admin/system", "System"),
                        new PageVariant("/admin/reports", "Reports"),
                        new PageVariant("/admin/audit", "Audit log"),
                        new PageVariant("/announcements", "Announcements")),
                List.of(
                        new MenuItem("/admin", "Dashboard", true),
                        new MenuItem("/admin/users", "Users", false),
                        new MenuItem("/admin/heads", "Department heads", false),
                        new MenuItem("/admin/modules", "Modules", false),
                        new MenuItem("/admin/academic", "Academic setup", false),
                        new MenuItem("/admin/promotions", "Semester end", false),
                        new MenuItem("/admin/results", "Results", false),
                        new MenuItem("/announcements", "Announcements", false),
                        new MenuItem("/admin/reports", "Reports", false),
                        new MenuItem("/admin/audit", "Audit log", false),
                        new MenuItem("/admin/security", "Security", false),
                        new MenuItem("/admin/system", "System", false)),
                List.of("/student", "/instructor"));
    }

    private void assertMenu(
            String email,
            String role,
            String dashboardPath,
            List<PageVariant> pages,
            List<MenuItem> menuItems,
            List<String> forbiddenPrefixes)
            throws Exception {
        for (PageVariant page : pages) {
            String html =
                    mvc.perform(get(page.path()).with(user(email).roles(role)))
                            .andExpect(status().isOk())
                            .andReturn()
                            .getResponse()
                            .getContentAsString();

            List<MenuItem> actualItems = sidebarItems(html, role + " sidebar on " + page.path());
            List<MenuItem> expectedItems =
                    menuItems.stream()
                            .map(
                                    item ->
                                            new MenuItem(
                                                    item.href(),
                                                    item.label(),
                                                    item.label().equals(page.activeLabel())))
                            .toList();
            assertEquals(expectedItems, actualItems, role + " sidebar on " + page.path());
            for (String forbiddenPrefix : forbiddenPrefixes) {
                org.junit.jupiter.api.Assertions.assertFalse(
                        actualItems.stream()
                                .anyMatch(item -> item.href().startsWith(forbiddenPrefix)),
                        role
                                + " sidebar must not include "
                                + forbiddenPrefix
                                + " on "
                                + page.path());
            }
            org.junit.jupiter.api.Assertions.assertTrue(
                    actualItems.stream().anyMatch(item -> item.href().equals(dashboardPath)));
        }
    }

    private static List<MenuItem> sidebarItems(String html, String context) {
        int sidebarStart = html.indexOf("<nav class=\"side\"");
        int sidebarEnd = html.indexOf("</nav>", sidebarStart);
        if (sidebarStart < 0 || sidebarEnd < 0)
            throw new AssertionError(
                    "Rendered page did not include the shared sidebar: " + context);

        String sidebar = html.substring(sidebarStart, sidebarEnd);
        Matcher anchors = ANCHOR.matcher(sidebar);
        List<MenuItem> items = new ArrayList<>();
        while (anchors.find()) {
            Matcher href = HREF.matcher(anchors.group(1));
            if (!href.find()) continue;
            Matcher classes = CLASS.matcher(anchors.group(1));
            boolean active = classes.find() && classes.group(1).contains("active");
            String label =
                    anchors.group(2)
                            .replaceAll("(?s).*?class=\"side-label\">([^<]*).*", "$1")
                            .replaceAll("<[^>]+>", " ")
                            .replaceAll("\\s+", " ")
                            .trim();
            items.add(new MenuItem(href.group(1), label, active));
        }
        return items;
    }

    private static String email(String prefix) {
        return prefix + "-" + UUID.randomUUID() + "@atc.ac.tz";
    }

    private record PageVariant(String path, String activeLabel) {}

    private record MenuItem(String href, String label, boolean active) {}
}
