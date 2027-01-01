package tz.ac.atc.lms;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.RequestDispatcher;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
class ReadinessPagesTest {
    @Autowired MockMvc mvc;

    @Test
    void privacyNoticeIsPublic() throws Exception {
        mvc.perform(get("/privacy"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Privacy notice")))
                .andExpect(content().string(containsString("BCrypt")));
    }

    @Test
    void serverErrorUsesFriendlyTemplateWithoutExposingExceptionDetails() throws Exception {
        mvc.perform(
                        get("/error")
                                .accept(org.springframework.http.MediaType.TEXT_HTML)
                                .requestAttr(RequestDispatcher.ERROR_STATUS_CODE, 500)
                                .requestAttr(
                                        RequestDispatcher.ERROR_MESSAGE,
                                        "sensitive database detail"))
                .andExpect(status().isInternalServerError())
                .andExpect(content().string(containsString("We couldn’t complete that request")))
                .andExpect(content().string(not(containsString("sensitive database detail"))));
    }
}
