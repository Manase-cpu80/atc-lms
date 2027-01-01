package tz.ac.atc.lms.web;

import java.io.OutputStream;
import java.security.Principal;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;
import tz.ac.atc.lms.admin.AdminCsvExportService;
import tz.ac.atc.lms.user.Admin;
import tz.ac.atc.lms.user.User;
import tz.ac.atc.lms.user.UserService;

@Controller
public class AdminCsvExportController {
    private final AdminCsvExportService exports;
    private final UserService users;

    public AdminCsvExportController(AdminCsvExportService exports, UserService users) {
        this.exports = exports;
        this.users = users;
    }

    @GetMapping("/admin/users/export.csv")
    ResponseEntity<StreamingResponseBody> users(Principal principal) {
        requireAdmin(principal);
        return csv("users.csv", exports::writeUsers);
    }

    @GetMapping("/admin/modules/export.csv")
    ResponseEntity<StreamingResponseBody> modules(Principal principal) {
        requireAdmin(principal);
        return csv("modules.csv", exports::writeModules);
    }

    private void requireAdmin(Principal principal) {
        User user = users.findByEmail(principal.getName());
        if (!(user instanceof Admin admin) || !admin.isEnabled())
            throw new AccessDeniedException("Administrator access is required");
    }

    private static ResponseEntity<StreamingResponseBody> csv(String filename, CsvWriter writer) {
        StreamingResponseBody body = writer::write;
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", java.nio.charset.StandardCharsets.UTF_8))
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + filename + "\"")
                .body(body);
    }

    @FunctionalInterface
    private interface CsvWriter {
        void write(OutputStream output) throws java.io.IOException;
    }
}
