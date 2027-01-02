package tz.ac.atc.lms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import tz.ac.atc.lms.admin.AdminSystemSettingsService;
import tz.ac.atc.lms.course.CourseService;
import tz.ac.atc.lms.user.Admin;
import tz.ac.atc.lms.user.Instructor;
import tz.ac.atc.lms.user.Student;
import tz.ac.atc.lms.user.UserRepository;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
@Transactional
class AdminSystemSettingsTest {
    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired AdminSystemSettingsService settings;
    @Autowired CourseService courses;
    private Admin admin;
    private Student student;

    @BeforeEach
    void setup() {
        admin = users.save(new Admin("System Admin", email("admin"), "hash"));
        student = users.save(new Student("System Student", email("student"), "hash"));
    }

    @Test
    void adminCanViewAndUpdateSystemSettingsAndStorageIsReal() throws Exception {
        mvc.perform(get("/admin/system").with(user(admin.getEmail()).roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(view().name("admin-system"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Storage use")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("/admin/system")));

        mvc.perform(
                        multipart("/admin/system")
                                .param("collegeName", "College example")
                                .param("uploadLimitMb", "1")
                                .file(
                                        new MockMultipartFile(
                                                "logoFile", "logo.png", "image/png", tinyPng()))
                                .with(user(admin.getEmail()).roles("ADMIN"))
                                .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/system"));
        assertEquals(1024L * 1024, settings.uploadLimitBytes());
        assertEquals("/branding/logo", settings.branding().logoPath());
        mvc.perform(get("/branding/logo"))
                .andExpect(status().isOk())
                .andExpect(
                        org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                                .contentType("image/png"));

        Instructor instructor =
                users.save(
                        new Instructor(
                                "Uploader",
                                email("instructor"),
                                "hash",
                                "STF-SETTINGS-1",
                                "ICT",
                                "Lecturer",
                                "0712345678",
                                true));
        var course = courses.createCourse(instructor, "Upload limit module", "Description");
        var section = courses.addModule(course.getId(), instructor, "Notes");
        byte[] smallPdf = "%PDF-1.4\n%%EOF".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        courses.addPdfLesson(
                course.getId(),
                section.getId(),
                instructor,
                "Stored note",
                new MockMultipartFile("file", "small.pdf", "application/pdf", smallPdf));
        assertEquals(smallPdf.length + tinyPng().length, settings.current().storageBytes());
        byte[] overLimit = new byte[(int) (1024 * 1024 + 1)];
        overLimit[0] = '%';
        org.junit.jupiter.api.Assertions.assertThrows(
                IllegalArgumentException.class,
                () ->
                        courses.addPdfLesson(
                                course.getId(),
                                section.getId(),
                                instructor,
                                "Too large",
                                new MockMultipartFile(
                                        "file", "notes.pdf", "application/pdf", overLimit)));
    }

    @Test
    void nonAdminCannotViewOrChangeSystemSettings() throws Exception {
        mvc.perform(get("/admin/system").with(user(student.getEmail()).roles("STUDENT")))
                .andExpect(status().isForbidden());
        mvc.perform(
                        post("/admin/system")
                                .param("collegeName", "Changed")
                                .param("uploadLimitMb", "1")
                                .with(user(student.getEmail()).roles("STUDENT"))
                                .with(csrf()))
                .andExpect(status().isForbidden());
        assertEquals(AdminSystemSettingsService.MAX_UPLOAD_BYTES, settings.uploadLimitBytes());
    }

    @Test
    void rejectsUnsupportedLogoAndUploadLimitOverApplicationMaximum() {
        org.junit.jupiter.api.Assertions.assertThrows(
                IllegalArgumentException.class,
                () -> settings.update(admin.getId(), "", "", 5, null, false));
        org.junit.jupiter.api.Assertions.assertThrows(
                IllegalArgumentException.class,
                () -> settings.update(admin.getId(), "ATC", "", 6, null, false));
        org.junit.jupiter.api.Assertions.assertThrows(
                IllegalArgumentException.class,
                () ->
                        settings.update(
                                admin.getId(),
                                "ATC",
                                "",
                                5,
                                new MockMultipartFile(
                                        "logoFile",
                                        "not-image.png",
                                        "image/png",
                                        "not image".getBytes()),
                                false));
        assertEquals(AdminSystemSettingsService.MAX_UPLOAD_BYTES, settings.uploadLimitBytes());
    }

    @Test
    void resettingToDefaultKeepsPreviouslyUploadedLogoBytes() throws Exception {
        byte[] logo = tinyPng();
        settings.update(
                admin.getId(),
                "ATC",
                "",
                5,
                new MockMultipartFile("logoFile", "logo.png", "image/png", logo),
                false);
        settings.update(admin.getId(), "ATC", "", 5, null, true);
        assertEquals("/images/atc-logo.png", settings.branding().logoPath());
        assertEquals(logo.length, settings.current().storageBytes());
        mvc.perform(get("/branding/logo"))
                .andExpect(status().isOk())
                .andExpect(
                        org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                                .contentType("image/png"));
    }

    private static String email(String prefix) {
        return prefix + "-" + UUID.randomUUID() + "@atc.ac.tz";
    }

    private static byte[] tinyPng() {
        try {
            BufferedImage image = new BufferedImage(2, 2, BufferedImage.TYPE_INT_ARGB);
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            ImageIO.write(image, "png", output);
            return output.toByteArray();
        } catch (java.io.IOException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
