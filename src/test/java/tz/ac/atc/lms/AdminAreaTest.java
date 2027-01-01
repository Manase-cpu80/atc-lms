package tz.ac.atc.lms;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import tz.ac.atc.lms.admin.AcademicCatalogueService;
import tz.ac.atc.lms.admin.AcademicReference;
import tz.ac.atc.lms.admin.AcademicReferenceKind;
import tz.ac.atc.lms.admin.AcademicReferenceRepository;
import tz.ac.atc.lms.admin.AdminAccountService;
import tz.ac.atc.lms.admin.PasswordResetTokenRepository;
import tz.ac.atc.lms.config.CourseAssignmentSchemaUpdater;
import tz.ac.atc.lms.course.Course;
import tz.ac.atc.lms.course.CourseRepository;
import tz.ac.atc.lms.course.LessonRepository;
import tz.ac.atc.lms.user.Admin;
import tz.ac.atc.lms.user.Instructor;
import tz.ac.atc.lms.user.Student;
import tz.ac.atc.lms.user.UserRepository;
import tz.ac.atc.lms.user.UserService;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
@Transactional
class AdminAreaTest {
    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired CourseRepository courses;
    @Autowired LessonRepository lessons;
    @Autowired JdbcTemplate jdbc;
    @Autowired CourseAssignmentSchemaUpdater schemaUpdater;
    @Autowired UserService userService;
    @Autowired AdminAccountService adminAccounts;
    @Autowired AcademicCatalogueService academicCatalogue;
    @Autowired AcademicReferenceRepository academicReferences;
    @Autowired PasswordResetTokenRepository resetTokens;
    @Autowired PasswordEncoder passwordEncoder;

    private Admin admin;

    @BeforeEach
    void setup() {
        admin = users.save(new Admin("Dashboard Admin", email("admin"), "admin-hash"));
    }

    @Test
    void dashboardShowsCountsAttentionChartsAndRealRecentActivity() throws Exception {
        Student student =
                users.save(
                        new Student(
                                "Dashboard Student",
                                email("student"),
                                "student-hash",
                                "REG-ADMIN-1",
                                "ICT",
                                "Bachelor of Computer Science",
                                "7-1",
                                1,
                                "0712345678"));
        Instructor approved =
                users.save(
                        new Instructor(
                                "Approved Lecturer",
                                email("approved"),
                                "approved-hash",
                                "STF-ADMIN-1",
                                "ICT",
                                "Lecturer",
                                "0712345679",
                                true));
        users.save(
                new Instructor(
                        "Waiting Lecturer",
                        email("waiting"),
                        "pending-hash",
                        "STF-ADMIN-2",
                        "ICT",
                        "Lecturer",
                        "0712345680",
                        false));
        Course published =
                courses.save(
                        new Course(
                                "Published module",
                                "Real course",
                                approved,
                                "Bachelor of Computer Science",
                                7,
                                1,
                                "BCS-101",
                                10,
                                null));
        var section = published.addModule("Section one");
        var lesson = section.addReadingLesson("Published lesson", "Real lesson text");
        lesson.publish();
        courses.save(
                new Course(
                        "Unassigned module",
                        "Real course",
                        null,
                        "Bachelor of Computer Science",
                        7,
                        2,
                        "BCS-102",
                        10,
                        null));
        courses.flush();

        mvc.perform(get("/admin").with(user(admin.getEmail()).roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(view().name("admin-dashboard"))
                .andExpect(content().string(containsString("Students")))
                .andExpect(content().string(containsString("Approved lecturers")))
                .andExpect(content().string(containsString("Pending lecturers")))
                .andExpect(content().string(containsString("Published lessons")))
                .andExpect(content().string(containsString("Waiting Lecturer")))
                .andExpect(content().string(containsString("modules need a lecturer")))
                .andExpect(content().string(containsString("assignment=UNASSIGNED")))
                .andExpect(content().string(containsString("programme-chart")))
                .andExpect(content().string(containsString("coverage-chart")))
                .andExpect(content().string(containsString("Published lesson")))
                .andExpect(content().string(not(containsString(student.getPasswordHash()))));
        assertTrue(lessons.findById(lesson.getId()).orElseThrow().isPublished());
    }

    @Test
    void usersCanBeSearchedPagedViewedAndDisabledWithoutShowingHashes() throws Exception {
        Student student =
                users.save(
                        new Student(
                                "Searchable Student",
                                email("searchable"),
                                "never-show-this-hash",
                                "REG-ADMIN-2",
                                "ICT",
                                "Bachelor of Computer Science",
                                "7-1",
                                1,
                                "0712345678"));

        mvc.perform(
                        get("/admin/users")
                                .param("search", "Searchable")
                                .with(user(admin.getEmail()).roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(view().name("admin-users"))
                .andExpect(content().string(containsString("Searchable Student")))
                .andExpect(content().string(not(containsString("never-show-this-hash"))));
        mvc.perform(
                        get("/admin/users/" + student.getId())
                                .with(user(admin.getEmail()).roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(view().name("admin-user-details"))
                .andExpect(content().string(containsString("REG-ADMIN-2")))
                .andExpect(content().string(not(containsString("never-show-this-hash"))));
        mvc.perform(
                        post("/admin/users/" + student.getId() + "/disable")
                                .with(user(admin.getEmail()).roles("ADMIN"))
                                .with(csrf()))
                .andExpect(redirectedUrl("/admin/users/" + student.getId()));
        assertFalse(userService.loadUserByUsername(student.getEmail()).isEnabled());
        mvc.perform(get("/student").with(user(student.getEmail()).roles("STUDENT")))
                .andExpect(redirectedUrl("/login?disabled"));
        mvc.perform(
                        post("/admin/users/" + student.getId() + "/enable")
                                .with(user(admin.getEmail()).roles("ADMIN"))
                                .with(csrf()))
                .andExpect(redirectedUrl("/admin/users/" + student.getId()));
        assertTrue(userService.loadUserByUsername(student.getEmail()).isEnabled());
    }

    @Test
    void userRoleAndStatusFiltersAndPaginationUseDatabasePages() throws Exception {
        users.save(
                new Instructor(
                        "Pending Filter Lecturer",
                        email("pending-filter"),
                        "pending-hash",
                        "STF-ADMIN-4",
                        "ICT",
                        "Lecturer",
                        "0712345682",
                        false));
        users.save(
                new Instructor(
                        "Approved Filter Lecturer",
                        email("approved-filter"),
                        "approved-hash",
                        "STF-ADMIN-5",
                        "ICT",
                        "Lecturer",
                        "0712345683",
                        true));
        users.save(new Student("Filtered Student", email("filtered-student"), "student-hash"));

        mvc.perform(
                        get("/admin/users")
                                .param("role", "INSTRUCTOR")
                                .param("status", "PENDING")
                                .with(user(admin.getEmail()).roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Pending Filter Lecturer")))
                .andExpect(content().string(not(containsString("Approved Filter Lecturer"))))
                .andExpect(content().string(not(containsString("Filtered Student"))));

        for (int index = 0; index < 11; index++)
            users.save(new Student("Paged Student " + index, email("paged"), "hash"));
        mvc.perform(
                        get("/admin/users")
                                .param("page", "1")
                                .param("role", "STUDENT")
                                .with(user(admin.getEmail()).roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Page 2 of 2")))
                .andExpect(content().string(not(containsString("Pending Filter Lecturer"))));
    }

    @Test
    void adminCannotDisableOwnAccount() throws Exception {
        mvc.perform(
                        post("/admin/users/" + admin.getId() + "/disable")
                                .with(user(admin.getEmail()).roles("ADMIN"))
                                .with(csrf()))
                .andExpect(status().isForbidden());
        assertTrue(users.findById(admin.getId()).orElseThrow().isEnabled());
    }

    @Test
    void disablingAlreadyDisabledAdminLeavesEnabledAdminUnaffected() throws Exception {
        Admin disabledAdmin =
                users.save(new Admin("Disabled Admin", email("disabled-admin"), "hash"));
        disabledAdmin.setEnabled(false);
        users.flush();

        mvc.perform(
                        post("/admin/users/" + disabledAdmin.getId() + "/disable")
                                .with(user(admin.getEmail()).roles("ADMIN"))
                                .with(csrf()))
                .andExpect(status().is3xxRedirection());
        assertFalse(users.findById(disabledAdmin.getId()).orElseThrow().isEnabled());
        assertTrue(users.findById(admin.getId()).orElseThrow().isEnabled());
    }

    @Test
    void adminCanEditProfilesAndDuplicateNumbersAreRefused() throws Exception {
        Student student =
                users.save(
                        new Student(
                                "Editable Student",
                                email("editable"),
                                "hash",
                                "REG-EDIT-1",
                                "ICT",
                                "Bachelor of Computer Science",
                                "7-1",
                                1,
                                "0711111111"));
        Student other =
                users.save(
                        new Student(
                                "Other Student",
                                email("other-student"),
                                "hash",
                                "REG-EDIT-2",
                                "ICT",
                                "Bachelor of Computer Science",
                                "7-1",
                                1,
                                "0711111112"));

        mvc.perform(
                        post("/admin/users/" + student.getId() + "/edit")
                                .with(user(admin.getEmail()).roles("ADMIN"))
                                .with(csrf())
                                .param("name", "Updated Student")
                                .param("registrationNumber", "REG-EDIT-3")
                                .param("phone", "0712222222"))
                .andExpect(redirectedUrl("/admin/users/" + student.getId()));
        assertTrue(
                users.findById(student.getId()).orElseThrow().getName().equals("Updated Student"));
        assertTrue(
                users.findById(student.getId())
                        .map(Student.class::cast)
                        .orElseThrow()
                        .getRegistrationNumber()
                        .equals("REG-EDIT-3"));

        mvc.perform(
                        post("/admin/users/" + student.getId() + "/edit")
                                .with(user(admin.getEmail()).roles("ADMIN"))
                                .with(csrf())
                                .param("name", "Updated Student")
                                .param("registrationNumber", "REG-EDIT-2"))
                .andExpect(redirectedUrl("/admin/users/" + student.getId()));
        assertTrue(
                users.findById(student.getId())
                        .map(Student.class::cast)
                        .orElseThrow()
                        .getRegistrationNumber()
                        .equals("REG-EDIT-3"));
        assertTrue(
                users.findById(other.getId())
                        .map(Student.class::cast)
                        .orElseThrow()
                        .getRegistrationNumber()
                        .equals("REG-EDIT-2"));
    }

    @Test
    void adminResetLinkExpiresIsInvalidatedAndCanBeUsedOnlyOnce() throws Exception {
        Student student =
                users.save(
                        new Student(
                                "Reset Student",
                                email("reset"),
                                passwordEncoder.encode("old-password-123")));

        String firstToken = adminAccounts.issueResetLink(admin.getId(), student.getId()).token();
        var secondLink = adminAccounts.issueResetLink(admin.getId(), student.getId());
        assertFalse(adminAccounts.isResetLinkUsable(firstToken));
        assertTrue(adminAccounts.isResetLinkUsable(secondLink.token()));
        var persisted =
                resetTokens
                        .findByTokenHash(
                                java.util.HexFormat.of()
                                        .formatHex(
                                                java.security.MessageDigest.getInstance("SHA-256")
                                                        .digest(
                                                                secondLink
                                                                        .token()
                                                                        .getBytes(
                                                                                java.nio.charset
                                                                                        .StandardCharsets
                                                                                        .UTF_8))))
                        .orElseThrow();
        assertNotEquals(secondLink.token(), persisted.getTokenHash());
        assertTrue(persisted.getExpiresAt().isAfter(java.time.Instant.now()));

        mvc.perform(get("/password-reset").param("token", secondLink.token()))
                .andExpect(status().isOk())
                .andExpect(view().name("password-reset"))
                .andExpect(content().string(containsString("Set a new password")));
        mvc.perform(
                        post("/password-reset")
                                .with(csrf())
                                .param("token", secondLink.token())
                                .param("password", "new-password-456")
                                .param("confirmation", "new-password-456"))
                .andExpect(redirectedUrl("/login?passwordReset"));
        assertTrue(
                passwordEncoder.matches(
                        "new-password-456",
                        users.findById(student.getId()).orElseThrow().getPasswordHash()));
        assertFalse(adminAccounts.isResetLinkUsable(secondLink.token()));
        mvc.perform(
                        post("/password-reset")
                                .with(csrf())
                                .param("token", secondLink.token())
                                .param("password", "another-password-789")
                                .param("confirmation", "another-password-789"))
                .andExpect(status().isOk())
                .andExpect(view().name("password-reset"));
    }

    @Test
    void adminCanManageAndArchiveAcademicReferencesWithoutDeletingHistory() throws Exception {
        mvc.perform(get("/admin/academic").with(user(admin.getEmail()).roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(view().name("admin-academic"))
                .andExpect(content().string(containsString("Academic management")))
                .andExpect(
                        content()
                                .string(
                                        containsString(
                                                "Information and Communication Technology")));

        mvc.perform(
                        post("/admin/academic")
                                .with(user(admin.getEmail()).roles("ADMIN"))
                                .with(csrf())
                                .param("kind", "ACADEMIC_YEAR")
                                .param("name", "2026/2027"))
                .andExpect(redirectedUrl("/admin/academic?kind=ACADEMIC_YEAR"));
        mvc.perform(
                        post("/admin/academic")
                                .with(user(admin.getEmail()).roles("ADMIN"))
                                .with(csrf())
                                .param("kind", "SEMESTER")
                                .param("name", "Semester 1")
                                .param("parentName", "2026/2027")
                                .param("award", "1"))
                .andExpect(redirectedUrl("/admin/academic?kind=SEMESTER"));

        AcademicReference year =
                academicReferences
                        .findByKindAndNameAndParentNameAndAward(
                                AcademicReferenceKind.ACADEMIC_YEAR, "2026/2027", null, null)
                        .orElseThrow();
        AcademicReference semester =
                academicReferences
                        .findAllByKindAndParentNameOrderByNameAsc(
                                AcademicReferenceKind.SEMESTER, "2026/2027")
                        .getFirst();
        long before = academicReferences.count();
        mvc.perform(
                        post("/admin/academic/" + year.getId() + "/archive")
                                .with(user(admin.getEmail()).roles("ADMIN"))
                                .with(csrf()))
                .andExpect(redirectedUrl("/admin/academic"));
        assertTrue(academicReferences.findById(year.getId()).orElseThrow().isArchived());
        assertTrue(academicReferences.findById(semester.getId()).orElseThrow().isArchived());
        assertEquals(before, academicReferences.count());
    }

    @Test
    void adminCanCreateEditArchiveAndRestoreModulesWithoutDeletingContent() throws Exception {
        mvc.perform(
                        post("/admin/modules")
                                .with(user(admin.getEmail()).roles("ADMIN"))
                                .with(csrf())
                                .param("title", "Admin managed module")
                                .param("description", "Curriculum module description")
                                .param("programme", "Information Technology")
                                .param("ntaLevel", "6")
                                .param("semester", "1")
                                .param("moduleCode", "ITD-ADMIN-1"))
                .andExpect(redirectedUrl("/admin/modules"));
        Course module = courses.findFirstByTitleOrderByIdAsc("Admin managed module").orElseThrow();
        var section = module.addModule("Existing section");
        section.addReadingLesson("Existing lesson", "Content must remain");
        courses.saveAndFlush(module);

        mvc.perform(
                        get("/admin/modules/" + module.getId())
                                .with(user(admin.getEmail()).roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(view().name("admin-module-edit"));
        mvc.perform(
                        post("/admin/modules/" + module.getId() + "/edit")
                                .with(user(admin.getEmail()).roles("ADMIN"))
                                .with(csrf())
                                .param("title", "Admin managed module updated")
                                .param("description", "Updated curriculum description")
                                .param("programme", "Information Technology")
                                .param("ntaLevel", "6")
                                .param("semester", "1")
                                .param("moduleCode", "ITD-ADMIN-1"))
                .andExpect(redirectedUrl("/admin/modules/" + module.getId()));
        assertEquals(
                "Admin managed module updated",
                courses.findById(module.getId()).orElseThrow().getTitle());
        mvc.perform(
                        post("/admin/modules/" + module.getId() + "/archive")
                                .with(user(admin.getEmail()).roles("ADMIN"))
                                .with(csrf()))
                .andExpect(redirectedUrl("/admin/modules"));
        Course archived = courses.findById(module.getId()).orElseThrow();
        assertTrue(archived.isArchived());
        assertTrue(archived.getModules().getFirst().getLessons().size() == 1);
        mvc.perform(
                        post("/admin/modules/" + module.getId() + "/restore")
                                .with(user(admin.getEmail()).roles("ADMIN"))
                                .with(csrf()))
                .andExpect(redirectedUrl("/admin/modules"));
        assertFalse(courses.findById(module.getId()).orElseThrow().isArchived());
    }

    @Test
    void moduleFiltersAndAssignmentRemovalUsePersistedModuleData() throws Exception {
        jdbc.execute("alter table courses alter column instructor_id set not null");
        schemaUpdater.run(null);
        Instructor lecturer =
                users.save(
                        new Instructor(
                                "Module Lecturer",
                                email("module-lecturer"),
                                "lecturer-hash",
                                "STF-ADMIN-3",
                                "ICT",
                                "Lecturer",
                                "0712345681",
                                true));
        Course assigned =
                courses.save(
                        new Course(
                                "Assigned search module",
                                "Course",
                                lecturer,
                                "Bachelor of Computer Science",
                                7,
                                1,
                                "BCS-201",
                                10,
                                null));
        courses.save(
                new Course(
                        "Unassigned search module",
                        "Course",
                        null,
                        "Bachelor of Computer Science",
                        7,
                        2,
                        "BCS-202",
                        10,
                        null));
        mvc.perform(
                        get("/admin/modules")
                                .param("assignment", "UNASSIGNED")
                                .param("ntaLevel", "7")
                                .with(user(admin.getEmail()).roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Unassigned search module")))
                .andExpect(content().string(not(containsString("Assigned search module"))));
        mvc.perform(
                        post("/admin/modules/" + assigned.getId() + "/unassign")
                                .with(user(admin.getEmail()).roles("ADMIN"))
                                .with(csrf()))
                .andExpect(redirectedUrl("/admin/modules?assignment=UNASSIGNED"));
        assertTrue(courses.findById(assigned.getId()).orElseThrow().getInstructor() == null);
    }

    @Test
    void nonAdminsCannotViewOrChangeAdminUsersAndModules() throws Exception {
        Student student = users.save(new Student("Denied", email("denied"), "hash"));
        mvc.perform(get("/admin").with(user(student.getEmail()).roles("STUDENT")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/admin/users").with(user(student.getEmail()).roles("STUDENT")))
                .andExpect(status().isForbidden());
        mvc.perform(
                        get("/admin/users/" + student.getId())
                                .with(user(student.getEmail()).roles("STUDENT")))
                .andExpect(status().isForbidden());
        mvc.perform(
                        post("/admin/users/" + student.getId() + "/disable")
                                .with(user(student.getEmail()).roles("STUDENT"))
                                .with(csrf()))
                .andExpect(status().isForbidden());
        mvc.perform(
                        post("/admin/users/" + student.getId() + "/enable")
                                .with(user(student.getEmail()).roles("STUDENT"))
                                .with(csrf()))
                .andExpect(status().isForbidden());
        mvc.perform(
                        post("/admin/users/" + student.getId() + "/edit")
                                .with(user(student.getEmail()).roles("STUDENT"))
                                .with(csrf())
                                .param("name", "Not Allowed"))
                .andExpect(status().isForbidden());
        mvc.perform(
                        post("/admin/users/" + student.getId() + "/password-reset")
                                .with(user(student.getEmail()).roles("STUDENT"))
                                .with(csrf()))
                .andExpect(status().isForbidden());
        mvc.perform(get("/admin/modules").with(user(student.getEmail()).roles("STUDENT")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/admin/academic").with(user(student.getEmail()).roles("STUDENT")))
                .andExpect(status().isForbidden());
        mvc.perform(
                        post("/admin/academic")
                                .with(user(student.getEmail()).roles("STUDENT"))
                                .with(csrf())
                                .param("kind", "DEPARTMENT")
                                .param("name", "No access"))
                .andExpect(status().isForbidden());
        mvc.perform(
                        post("/admin/academic/1/update")
                                .with(user(student.getEmail()).roles("STUDENT"))
                                .with(csrf())
                                .param("name", "No access"))
                .andExpect(status().isForbidden());
        mvc.perform(
                        post("/admin/academic/1/archive")
                                .with(user(student.getEmail()).roles("STUDENT"))
                                .with(csrf()))
                .andExpect(status().isForbidden());
        mvc.perform(
                        post("/admin/modules")
                                .with(user(student.getEmail()).roles("STUDENT"))
                                .with(csrf())
                                .param("title", "No access"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/admin/modules/1").with(user(student.getEmail()).roles("STUDENT")))
                .andExpect(status().isForbidden());
        mvc.perform(
                        post("/admin/modules/1/edit")
                                .with(user(student.getEmail()).roles("STUDENT"))
                                .with(csrf())
                                .param("title", "No access"))
                .andExpect(status().isForbidden());
        mvc.perform(
                        post("/admin/modules/1/archive")
                                .with(user(student.getEmail()).roles("STUDENT"))
                                .with(csrf()))
                .andExpect(status().isForbidden());
        mvc.perform(
                        post("/admin/modules/1/unassign")
                                .with(user(student.getEmail()).roles("STUDENT"))
                                .with(csrf()))
                .andExpect(status().isForbidden());
    }

    private static String email(String prefix) {
        return prefix + "-" + UUID.randomUUID() + "@atc.ac.tz";
    }
}
