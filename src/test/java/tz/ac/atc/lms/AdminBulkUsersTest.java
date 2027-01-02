package tz.ac.atc.lms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import tz.ac.atc.lms.admin.AdminCsvExportService;
import tz.ac.atc.lms.admin.AdminUserImportService;
import tz.ac.atc.lms.admin.AdminUserImportService.ImportPreview;
import tz.ac.atc.lms.user.Admin;
import tz.ac.atc.lms.user.Instructor;
import tz.ac.atc.lms.user.OnboardingCatalogue;
import tz.ac.atc.lms.user.Student;
import tz.ac.atc.lms.user.UserRepository;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
@Transactional
class AdminBulkUsersTest {
    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired AdminUserImportService imports;
    @Autowired OnboardingCatalogue onboarding;
    @Autowired PasswordEncoder passwordEncoder;

    private Admin admin;

    @BeforeEach
    void setup() {
        admin = users.save(new Admin("Bulk Admin", email("admin"), "hash"));
    }

    @Test
    void csvStudentPreviewAndImportCreatesStudentWithOneTimePasswordSetup() {
        var entry = onboarding.departments().entrySet().iterator().next();
        String department = entry.getKey();
        OnboardingCatalogue.Programme programme = entry.getValue().getFirst();
        String level =
                onboarding.ntaLevels().stream()
                        .filter(item -> item.award().equals(programme.award()))
                        .map(OnboardingCatalogue.NtaLevel::value)
                        .findFirst()
                        .orElseThrow();
        String studentEmail = email("student");
        String csv =
                "name,email,registrationNumber,department,programme,ntaLevel,phone\n"
                        + "Imported Student,"
                        + studentEmail
                        + ",REG-"
                        + UUID.randomUUID()
                        + ","
                        + department
                        + ","
                        + programme.award()
                        + "|"
                        + programme.name()
                        + ","
                        + level
                        + ",0712345678\n";

        ImportPreview preview = imports.preview("STUDENT", csv);
        assertEquals(1, preview.validCount());
        var result = imports.importValidRows(admin.getId(), preview);
        assertEquals(1, result.importedCount());
        Student imported = (Student) users.findByEmail(studentEmail).orElseThrow();
        assertEquals(programme.name(), imported.getProgramme());
        assertEquals(level, imported.getNtaLevel());
        var outcome = result.rows().getFirst();
        assertTrue(outcome.resetToken() != null && !outcome.resetToken().isBlank());
        assertFalse(imported.getPasswordHash().contains(outcome.resetToken()));
        assertTrue(
                imports.preview("STUDENT", csv).rows().getFirst().errors().stream()
                        .anyMatch(error -> error.contains("already in use")));
    }

    @Test
    void lecturerCsvCreatesPendingAccountAndRejectsDuplicateRows() {
        String lecturerEmail = email("lecturer");
        String staffNumber = "STF-" + UUID.randomUUID();
        String department = onboarding.departmentNames().getFirst();
        String title = onboarding.lecturerTitles().getFirst();
        String csv =
                "name,email,staffNumber,department,title,phone\n"
                        + "Imported Lecturer,"
                        + lecturerEmail
                        + ","
                        + staffNumber
                        + ","
                        + department
                        + ","
                        + title
                        + ",0712345679\n"
                        + "Duplicate Lecturer,"
                        + lecturerEmail
                        + ","
                        + staffNumber
                        + ","
                        + department
                        + ","
                        + title
                        + ",0712345680\n";
        ImportPreview preview = imports.preview("LECTURER", csv);
        assertEquals(1, preview.validCount());
        assertEquals(1, preview.invalidCount());
        var result = imports.importValidRows(admin.getId(), preview);
        assertEquals(1, result.importedCount());
        assertFalse(((Instructor) users.findByEmail(lecturerEmail).orElseThrow()).isApproved());
    }

    @Test
    void userAndModuleCsvExportEndpointsAreAdminOnlyAndImportPreviewRequiresAdmin()
            throws Exception {
        Student student = users.save(new Student("Denied", email("denied"), "hash"));
        mvc.perform(get("/admin/users/import").with(user(student.getEmail()).roles("STUDENT")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/admin/users/export.csv").with(user(student.getEmail()).roles("STUDENT")))
                .andExpect(status().isForbidden());
        mvc.perform(
                        get("/admin/modules/export.csv")
                                .with(user(student.getEmail()).roles("STUDENT")))
                .andExpect(status().isForbidden());
        mvc.perform(
                        multipart("/admin/users/import/preview")
                                .file(
                                        new MockMultipartFile(
                                                "file", "users.csv", "text/csv", new byte[0]))
                                .param("kind", "STUDENT")
                                .with(user(student.getEmail()).roles("STUDENT"))
                                .with(csrf()))
                .andExpect(status().isForbidden());
        mvc.perform(
                        post("/admin/users/import/confirm")
                                .with(user(student.getEmail()).roles("STUDENT"))
                                .with(csrf()))
                .andExpect(status().isForbidden());
        mvc.perform(get("/admin/users/export.csv").with(user(admin.getEmail()).roles("ADMIN")))
                .andExpect(status().isOk());
        mvc.perform(get("/admin/modules/export.csv").with(user(admin.getEmail()).roles("ADMIN")))
                .andExpect(status().isOk());
    }

    @Test
    void formulaLikeExportCellsArePrefixedAndQuoted() {
        assertEquals("'=1+1", AdminCsvExportService.safe("=1+1"));
        assertEquals("'  @SUM(A1:A2)", AdminCsvExportService.safe("  @SUM(A1:A2)"));
        assertEquals("ordinary", AdminCsvExportService.safe("ordinary"));
    }

    @Test
    void adminCanLoadImportForm() throws Exception {
        mvc.perform(get("/admin/users/import").with(user(admin.getEmail()).roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(view().name("admin-user-import"));
    }

    private static String email(String prefix) {
        return prefix + "-" + UUID.randomUUID() + "@atc.ac.tz";
    }
}
