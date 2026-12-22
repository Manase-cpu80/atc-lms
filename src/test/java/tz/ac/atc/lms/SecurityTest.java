package tz.ac.atc.lms;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import tz.ac.atc.lms.user.UserRepository;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
class SecurityTest {
    @Autowired MockMvc mvc;
    @Autowired UserRepository users;

    @Test
    void studentCannotOpenAdminPages() throws Exception {
        mvc.perform(get("/admin").with(user("s@atc.ac.tz").roles("STUDENT")))
           .andExpect(status().isForbidden());
    }

    @Test
    void registrationCreatesAStudentWithAHashedPassword() throws Exception {
        mvc.perform(post("/register").with(csrf())
                .param("name", "Asha").param("email", "Asha@atc.ac.tz")
                .param("password", "secret-pass").param("role", "ADMIN"))
           .andExpect(redirectedUrl("/login?registered"));

        var saved = users.findByEmail("asha@atc.ac.tz").orElseThrow();
        assertEquals("STUDENT", saved.role());
        assertNotEquals("secret-pass", saved.getPasswordHash());
    }
}
