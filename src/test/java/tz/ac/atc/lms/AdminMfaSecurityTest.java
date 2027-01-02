package tz.ac.atc.lms;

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

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.userdetails.User;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import tz.ac.atc.lms.admin.AdminMfaService;
import tz.ac.atc.lms.admin.AdminSecurityService;
import tz.ac.atc.lms.admin.FailedSignInRepository;
import tz.ac.atc.lms.user.Admin;
import tz.ac.atc.lms.user.Student;
import tz.ac.atc.lms.user.UserRepository;

@SpringBootTest(
        properties =
                "app.security.admin-mfa-encryption-key=test-only-key-long-enough-for-aes-256-derivation")
@AutoConfigureMockMvc
@ActiveProfiles("local")
@Transactional
class AdminMfaSecurityTest {
    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired AdminMfaService mfa;
    @Autowired FailedSignInRepository failures;
    @Autowired AdminSecurityService security;
    @Autowired SessionRegistry sessions;
    private Admin admin;

    @BeforeEach
    void createAdmin() {
        admin =
                users.save(
                        new Admin(
                                "Security Admin",
                                "security-" + UUID.randomUUID() + "@atc.ac.tz",
                                "hash"));
    }

    @Test
    void authenticatorSetupProtectsSecretAndRecoveryCodesAreOneTime() {
        var setup = mfa.setup(admin.getId());
        long now = Instant.now().getEpochSecond();
        String code = AdminMfaService.totpForBase32(setup.secret(), now);
        var recoveryCodes = mfa.enable(admin.getId(), setup.secret(), code);
        assertEquals(8, recoveryCodes.size());
        assertTrue(mfa.isEnabled(admin.getId()));
        assertNotEquals(
                setup.secret(),
                users.findById(admin.getId()).orElseThrow() instanceof Admin saved
                        ? saved.getMfaSecret()
                        : null);
        assertTrue(mfa.verify(admin.getId(), code));
        String recovery = recoveryCodes.getFirst();
        assertTrue(mfa.verify(admin.getId(), recovery));
        assertFalse(mfa.verify(admin.getId(), recovery));
    }

    @Test
    void mfaGateAndCsrfProtectAdminActionsAndFailedSigninsAreRecorded() throws Exception {
        mvc.perform(
                        get("/admin")
                                .with(user(admin.getEmail()).roles("ADMIN"))
                                .sessionAttr("adminMfaRequired", true)
                                .sessionAttr("adminMfaVerified", false))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/security/verify"));
        long before = failures.count();
        mvc.perform(
                        post("/login")
                                .param("username", admin.getEmail())
                                .param("password", "incorrect")
                                .with(csrf()))
                .andExpect(status().is3xxRedirection());
        assertEquals(before + 1, failures.count());
        mvc.perform(get("/admin/security").with(user(admin.getEmail()).roles("ADMIN")))
                .andExpect(status().isOk());
    }

    @Test
    void unfinishedAdminCanOpenSetupAndReceivesSharedAdminLayoutAndFirstPartyQr() throws Exception {
        mvc.perform(
                        get("/admin/security/mfa")
                                .with(user(admin.getEmail()).roles("ADMIN"))
                                .sessionAttr("adminMfaRequired", true)
                                .sessionAttr("adminMfaVerified", false))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("admin-shell")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("/css/admin.css")))
                .andExpect(
                        content()
                                .string(
                                        org.hamcrest.Matchers.containsString(
                                                "data:image/png;base64,")))
                .andExpect(
                        content().string(org.hamcrest.Matchers.containsString("Manual setup key")))
                .andExpect(
                        content()
                                .string(
                                        org.hamcrest.Matchers.not(
                                                org.hamcrest.Matchers.containsString(
                                                        "Authenticator URI"))));

        mvc.perform(get("/css/admin.css"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/css"));
    }

    @Test
    void unfinishedAdminCanLoadStaticAssetsButOtherAdminPagesRemainGated() throws Exception {
        mvc.perform(
                        get("/css/app.css")
                                .with(user(admin.getEmail()).roles("ADMIN"))
                                .sessionAttr("adminMfaRequired", true)
                                .sessionAttr("adminMfaVerified", false))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/css"));

        mvc.perform(
                        get("/admin")
                                .with(user(admin.getEmail()).roles("ADMIN"))
                                .sessionAttr("adminMfaRequired", true)
                                .sessionAttr("adminMfaVerified", false))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/security/verify"));
    }

    @Test
    void unfinishedSetupKeyCanBeRotatedButOnlyByAdminWithCsrf() throws Exception {
        MvcResult initial =
                mvc.perform(
                                get("/admin/security/mfa")
                                        .with(user(admin.getEmail()).roles("ADMIN"))
                                        .sessionAttr("adminMfaRequired", true)
                                        .sessionAttr("adminMfaVerified", false))
                        .andExpect(status().isOk())
                        .andReturn();
        var session = initial.getRequest().getSession(false);
        String original = (String) session.getAttribute("adminMfaSetupSecret");

        mvc.perform(
                        post("/admin/security/mfa/reset")
                                .with(user(admin.getEmail()).roles("ADMIN"))
                                .with(csrf())
                                .session((org.springframework.mock.web.MockHttpSession) session))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/security/mfa?keyReset"));
        assertNotEquals(original, session.getAttribute("adminMfaSetupSecret"));

        Student student =
                users.save(new Student("Student", "mfa-denied-student@example.com", "hash"));
        mvc.perform(
                        post("/admin/security/mfa/reset")
                                .with(user(student.getEmail()).roles("STUDENT"))
                                .with(csrf()))
                .andExpect(status().isForbidden());
        mvc.perform(post("/admin/security/mfa/reset").with(user(admin.getEmail()).roles("ADMIN")))
                .andExpect(status().isForbidden());
    }

    @Test
    void enabledAdminCannotUseUnfinishedSetupResetToChangeMfa() throws Exception {
        var setup = mfa.setup(admin.getId());
        long now = Instant.now().getEpochSecond();
        mfa.enable(
                admin.getId(), setup.secret(), AdminMfaService.totpForBase32(setup.secret(), now));

        mvc.perform(
                        post("/admin/security/mfa/reset")
                                .with(user(admin.getEmail()).roles("ADMIN"))
                                .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/security/verify"));
        assertTrue(mfa.isEnabled(admin.getId()));
    }

    @Test
    void repeatedAuthenticatorFailuresAreThrottledAndAdminsCanEndOtherSessions() {
        var setup = mfa.setup(admin.getId());
        long now = Instant.now().getEpochSecond();
        mfa.enable(
                admin.getId(), setup.secret(), AdminMfaService.totpForBase32(setup.secret(), now));
        for (int index = 0; index < 5; index++) assertFalse(mfa.verify(admin.getId(), "000000"));
        assertFalse(mfa.verify(admin.getId(), AdminMfaService.totpForBase32(setup.secret(), now)));

        var principal = User.withUsername(admin.getEmail()).password("test").roles("ADMIN").build();
        String current = "current-" + UUID.randomUUID();
        String other = "other-" + UUID.randomUUID();
        sessions.registerNewSession(current, principal);
        sessions.registerNewSession(other, principal);
        assertEquals(2, security.activeSessions(admin.getId(), current).size());
        assertEquals(1, security.endOtherSessions(admin.getId(), current));
        assertEquals(1, security.activeSessions(admin.getId(), current).size());
        sessions.removeSessionInformation(current);
    }
}
