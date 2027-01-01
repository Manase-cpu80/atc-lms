package tz.ac.atc.lms;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import tz.ac.atc.lms.user.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
class OnboardingSecurityTest {
    @Autowired MockMvc mvc;
    @Autowired UserService users;
    @Autowired OnboardingCatalogue catalogue;
    @Autowired UserRepository repository;
    @Autowired PasswordEncoder encoder;

    @Test
    void newAccountsAreForcedThroughOnboardingBeforeAnyDashboard() throws Exception {
        String email = "forced-onboarding@atc.ac.tz";
        users.registerStudent(new RegistrationForm("New Account", email, "secret-pass"));
        mvc.perform(
                        post("/login")
                                .with(csrf())
                                .param("username", email)
                                .param("password", "secret-pass"))
                .andExpect(redirectedUrl("/"));
        mvc.perform(get("/").with(user(email).roles("PENDING")))
                .andExpect(redirectedUrl("/onboarding"));
        mvc.perform(get("/student").with(user(email).roles("PENDING")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/onboarding").with(user(email).roles("PENDING")))
                .andExpect(view().name("onboarding"));
    }

    @Test
    void studentOnboardingRejectsUnknownCatalogueValuesAndAwardLevelMismatch() {
        String invalidCombination = "invalid-combination@atc.ac.tz";
        users.registerStudent(
                new RegistrationForm("Invalid Combination", invalidCombination, "secret-pass"));
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        users.completeOnboarding(
                                invalidCombination,
                                studentForm("REG-X", "Automotive Engineering", "8")));

        String invalidProgramme = "invalid-programme@atc.ac.tz";
        users.registerStudent(
                new RegistrationForm("Invalid Programme", invalidProgramme, "secret-pass"));
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        users.completeOnboarding(
                                invalidProgramme,
                                studentForm("REG-Y", "Cyber Security and Digital Forensics", "6")));

        String invalidLevel = "invalid-level@atc.ac.tz";
        users.registerStudent(new RegistrationForm("Invalid Level", invalidLevel, "secret-pass"));
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        users.completeOnboarding(
                                invalidLevel, studentForm("REG-Z", "Automotive Engineering", "9")));
    }

    @Test
    void lecturerOnboardingRejectsUnknownDepartmentAndTitle() {
        String email = "invalid-lecturer-catalogue@atc.ac.tz";
        users.registerStudent(new RegistrationForm("Invalid Lecturer", email, "secret-pass"));
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        users.completeOnboarding(
                                email,
                                new OnboardingForm(
                                        "LECTURER",
                                        "Engineering",
                                        "0712345678",
                                        "",
                                        "",
                                        "",
                                        "STF-X",
                                        "Dean")));

        String invalidTitle = "invalid-lecturer-title@atc.ac.tz";
        users.registerStudent(new RegistrationForm("Invalid Title", invalidTitle, "secret-pass"));
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        users.completeOnboarding(
                                invalidTitle,
                                new OnboardingForm(
                                        "LECTURER",
                                        "Mechanical Engineering",
                                        "0712345678",
                                        "",
                                        "",
                                        "",
                                        "STF-Y",
                                        "Dean")));
    }

    @Test
    void studyYearIsDerivedFromNtaLevel() {
        assertEquals(1, catalogue.yearOfStudy("4"));
        assertEquals(1, catalogue.yearOfStudy("7-1"));
        assertEquals(2, catalogue.yearOfStudy("5"));
        assertEquals(2, catalogue.yearOfStudy("7-2"));
        assertEquals(3, catalogue.yearOfStudy("6"));
        assertEquals(3, catalogue.yearOfStudy("8"));
    }

    @Test
    void prospectusProgrammesAreLoadedByDepartmentAndAward() {
        assertNotNull(
                catalogue.findProgramme(
                        "Automotive Engineering", "D|Auto-Electrical and Electronics Engineering"));
        assertNotNull(
                catalogue.findProgramme(
                        "Automotive Engineering", "B|Automotive Electronics Engineering"));
        assertNull(
                catalogue.findProgramme(
                        "Mechanical Engineering", "D|Auto-Electrical and Electronics Engineering"));
    }

    @Test
    void duplicateProgrammeNamesRemainDistinctByAwardAndDeriveYear() {
        String email = "bachelor-civil@atc.ac.tz";
        users.registerStudent(new RegistrationForm("Bachelor Civil", email, "secret-pass"));
        users.completeOnboarding(
                email,
                new OnboardingForm(
                        "STUDENT",
                        "Civil Engineering",
                        "0712345678",
                        "REG-B-CIVIL",
                        "B|Civil Engineering",
                        "7-2",
                        "",
                        ""));
        Student student = (Student) repository.findByEmail(email).orElseThrow();
        assertEquals("7-2", student.getNtaLevel());
        assertEquals(2, student.getYearOfStudy());
    }

    @Test
    void adminRoleCannotBeSelectedDuringOnboarding() {
        String email = "no-admin-onboarding@atc.ac.tz";
        users.registerStudent(new RegistrationForm("No Admin", email, "secret-pass"));
        OnboardingForm attempt =
                new OnboardingForm("ADMIN", "IT", "0712345678", "", "", "", "", "");
        assertThrows(
                IllegalArgumentException.class, () -> users.completeOnboarding(email, attempt));
        assertInstanceOf(PendingUser.class, repository.findByEmail(email).orElseThrow());
    }

    @Test
    void pendingLecturerCannotOpenLecturerPages() throws Exception {
        String email = "pending-lecturer@atc.ac.tz";
        users.registerStudent(new RegistrationForm("Pending Lecturer", email, "secret-pass"));
        users.completeOnboarding(
                email,
                new OnboardingForm(
                        "LECTURER",
                        "Mechanical Engineering",
                        "0712345678",
                        "",
                        "",
                        "",
                        "STF-001",
                        "Senior Lecturer"));
        Instructor instructor = (Instructor) repository.findByEmail(email).orElseThrow();
        assertFalse(instructor.isApproved());
        mvc.perform(get("/instructor").with(user(email).roles("PENDING")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/").with(user(email).roles("PENDING")))
                .andExpect(redirectedUrl("/approval"));
    }

    @Test
    void studentCannotOpenLecturerApprovalPageOrApproveAccounts() throws Exception {
        mvc.perform(get("/admin/lecturers").with(user("ordinary-student").roles("STUDENT")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/admin/users").with(user("ordinary-student").roles("STUDENT")))
                .andExpect(status().isForbidden());
        mvc.perform(
                        post("/admin/lecturers/1/approve")
                                .with(user("ordinary-student").roles("STUDENT"))
                                .with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCanApproveOrRejectLecturerUsers() throws Exception {
        String approvedEmail = "admin-approve-user@atc.ac.tz";
        String rejectedEmail = "admin-reject-user@atc.ac.tz";
        users.registerStudent(new RegistrationForm("Approve Me", approvedEmail, "secret-pass"));
        users.registerStudent(new RegistrationForm("Reject Me", rejectedEmail, "secret-pass"));
        users.completeOnboarding(approvedEmail, lecturerForm("STF-APPROVE"));
        users.completeOnboarding(rejectedEmail, lecturerForm("STF-REJECT"));
        String adminEmail = "admin-user-review@atc.ac.tz";
        repository.save(new Admin("User Reviewer", adminEmail, "hash"));
        Instructor approved = (Instructor) repository.findByEmail(approvedEmail).orElseThrow();
        Instructor rejected = (Instructor) repository.findByEmail(rejectedEmail).orElseThrow();

        mvc.perform(get("/admin/users").with(user(adminEmail).roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(view().name("admin-users"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(approvedEmail)))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(rejectedEmail)))
                .andExpect(
                        content().string(org.hamcrest.Matchers.containsString("href=\"/admin\"")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("/admin/modules")))
                .andExpect(
                        content()
                                .string(
                                        org.hamcrest.Matchers.not(
                                                org.hamcrest.Matchers.containsString(
                                                        "Assign modules (soon)"))));
        mvc.perform(get("/admin").with(user(adminEmail).roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("/admin/users")))
                .andExpect(
                        content().string(org.hamcrest.Matchers.containsString("/admin/modules")));
        mvc.perform(
                        post("/admin/users/" + approved.getId() + "/approve")
                                .with(user(adminEmail).roles("ADMIN"))
                                .with(csrf()))
                .andExpect(redirectedUrl("/admin/users"));
        assertTrue(((Instructor) repository.findByEmail(approvedEmail).orElseThrow()).isApproved());

        mvc.perform(
                        post("/admin/users/" + rejected.getId() + "/reject")
                                .with(user(adminEmail).roles("ADMIN"))
                                .with(csrf()))
                .andExpect(redirectedUrl("/admin/users"));
        assertTrue(repository.findByEmail(rejectedEmail).isEmpty());
    }

    @Test
    void duplicateStudentAndLecturerNumbersAreRejected() {
        String firstStudent = "student-number-one@atc.ac.tz";
        String secondStudent = "student-number-two@atc.ac.tz";
        users.registerStudent(new RegistrationForm("First", firstStudent, "secret-pass"));
        users.registerStudent(new RegistrationForm("Second", secondStudent, "secret-pass"));
        users.completeOnboarding(firstStudent, studentForm("REG-1"));
        assertThrows(
                IllegalArgumentException.class,
                () -> users.completeOnboarding(secondStudent, studentForm("REG-1")));

        String firstLecturer = "lecturer-number-one@atc.ac.tz";
        String secondLecturer = "lecturer-number-two@atc.ac.tz";
        users.registerStudent(new RegistrationForm("First L", firstLecturer, "secret-pass"));
        users.registerStudent(new RegistrationForm("Second L", secondLecturer, "secret-pass"));
        users.completeOnboarding(firstLecturer, lecturerForm("STF-1"));
        assertThrows(
                IllegalArgumentException.class,
                () -> users.completeOnboarding(secondLecturer, lecturerForm("STF-1")));
    }

    @Test
    void laterLoginAfterOnboardingGoesToStudentDashboard() throws Exception {
        String email = "returning-student@atc.ac.tz";
        users.registerStudent(new RegistrationForm("Returning Student", email, "secret-pass"));
        var session =
                mvc.perform(
                                post("/login")
                                        .with(csrf())
                                        .param("username", email)
                                        .param("password", "secret-pass"))
                        .andReturn()
                        .getRequest()
                        .getSession(false);
        mvc.perform(
                        post("/onboarding")
                                .session((org.springframework.mock.web.MockHttpSession) session)
                                .with(csrf())
                                .param("role", "STUDENT")
                                .param("department", "Automotive Engineering")
                                .param("phone", "0712345678")
                                .param("registrationNumber", "REG-RETURN")
                                .param("programme", "D|Automotive Engineering")
                                .param("ntaLevel", "6"))
                .andExpect(redirectedUrl("/login?onboardingComplete"));
        mvc.perform(
                        post("/login")
                                .with(csrf())
                                .param("username", email)
                                .param("password", "secret-pass"))
                .andExpect(redirectedUrl("/"));
        mvc.perform(get("/").with(user(email).roles("STUDENT")))
                .andExpect(redirectedUrl("/student"));
        assertTrue(
                encoder.matches(
                        "secret-pass",
                        repository.findByEmail(email).orElseThrow().getPasswordHash()));
    }

    private static OnboardingForm studentForm(String number) {
        return studentForm(number, "Automotive Engineering", "6");
    }

    private static OnboardingForm studentForm(String number, String programme, String level) {
        return new OnboardingForm(
                "STUDENT",
                "Automotive Engineering",
                "0712345678",
                number,
                "D|" + programme,
                level,
                "",
                "");
    }

    private static OnboardingForm lecturerForm(String number) {
        return new OnboardingForm(
                "LECTURER", "Mechanical Engineering", "0712345678", "", "", "", number, "Lecturer");
    }
}
