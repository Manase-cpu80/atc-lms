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
    void adminRoleCannotBeSelectedDuringOnboarding() {
        String email = "no-admin-onboarding@atc.ac.tz";
        users.registerStudent(new RegistrationForm("No Admin", email, "secret-pass"));
        OnboardingForm attempt =
                new OnboardingForm("ADMIN", "IT", "0712345678", "", "", null, null, "", "");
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
                        "Engineering",
                        "0712345678",
                        "",
                        "",
                        null,
                        null,
                        "STF-001",
                        "Lecturer"));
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
        mvc.perform(
                        post("/admin/lecturers/1/approve")
                                .with(user("ordinary-student").roles("STUDENT"))
                                .with(csrf()))
                .andExpect(status().isForbidden());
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
                                .param("department", "Engineering")
                                .param("phone", "0712345678")
                                .param("registrationNumber", "REG-RETURN")
                                .param("programme", "Diploma")
                                .param("ntaLevel", "6")
                                .param("yearOfStudy", "2"))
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
        return new OnboardingForm(
                "STUDENT", "Engineering", "0712345678", number, "Diploma", 6, 2, "", "");
    }

    private static OnboardingForm lecturerForm(String number) {
        return new OnboardingForm(
                "LECTURER", "Engineering", "0712345678", "", "", null, null, number, "Lecturer");
    }
}
