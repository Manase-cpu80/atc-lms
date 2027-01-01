package tz.ac.atc.lms.web;

import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import tz.ac.atc.lms.admin.AdminUserImportService;
import tz.ac.atc.lms.admin.AdminUserImportService.ImportOutcome;
import tz.ac.atc.lms.admin.AdminUserImportService.ImportPreview;
import tz.ac.atc.lms.admin.AdminUserImportService.ImportResult;
import tz.ac.atc.lms.user.Admin;
import tz.ac.atc.lms.user.User;
import tz.ac.atc.lms.user.UserService;

@Controller
public class AdminUserImportController {
    private static final String PREVIEW_SESSION_KEY = "adminUserImportPreview";
    private final AdminUserImportService imports;
    private final UserService users;

    public AdminUserImportController(AdminUserImportService imports, UserService users) {
        this.imports = imports;
        this.users = users;
    }

    @GetMapping("/admin/users/import")
    String form(Principal principal, Model model) {
        addAdmin(model, requireAdmin(principal));
        return "admin-user-import";
    }

    @PostMapping("/admin/users/import/preview")
    String preview(
            @RequestParam String kind,
            @RequestParam("file") MultipartFile file,
            Principal principal,
            jakarta.servlet.http.HttpSession session,
            Model model,
            RedirectAttributes redirect) {
        Admin admin = requireAdmin(principal);
        if (file.isEmpty()) {
            redirect.addFlashAttribute("adminError", "Choose a CSV file first.");
            return "redirect:/admin/users/import";
        }
        try {
            if (file.getSize() > 5L * 1024 * 1024)
                throw new IllegalArgumentException("CSV files must be 5 MB or smaller");
            ImportPreview importPreview =
                    imports.preview(kind, new String(file.getBytes(), StandardCharsets.UTF_8));
            session.setAttribute(PREVIEW_SESSION_KEY, importPreview);
            addAdmin(model, admin);
            model.addAttribute("preview", importPreview);
            return "admin-user-import";
        } catch (java.io.IOException | IllegalArgumentException exception) {
            redirect.addFlashAttribute("adminError", exception.getMessage());
            return "redirect:/admin/users/import";
        }
    }

    @PostMapping("/admin/users/import/confirm")
    String confirm(
            Principal principal,
            jakarta.servlet.http.HttpSession session,
            Model model,
            RedirectAttributes redirect) {
        Admin admin = requireAdmin(principal);
        Object stored = session.getAttribute(PREVIEW_SESSION_KEY);
        if (!(stored instanceof ImportPreview preview)) {
            redirect.addFlashAttribute(
                    "adminError", "Upload and preview a CSV file before importing.");
            return "redirect:/admin/users/import";
        }
        ImportResult result = imports.importValidRows(admin.getId(), preview);
        session.removeAttribute(PREVIEW_SESSION_KEY);
        addAdmin(model, admin);
        model.addAttribute("result", result);
        model.addAttribute(
                "resetLinks",
                result.rows().stream()
                        .filter(ImportOutcome::imported)
                        .map(
                                row ->
                                        new ResetLinkRow(
                                                row.row().name(),
                                                row.row().email(),
                                                ServletUriComponentsBuilder.fromCurrentContextPath()
                                                        .path("/password-reset")
                                                        .queryParam("token", row.resetToken())
                                                        .build()
                                                        .toUriString(),
                                                DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm")
                                                        .withZone(ZoneId.of("Africa/Dar_es_Salaam"))
                                                        .format(row.expiresAt())))
                        .toList());
        return "admin-user-import-result";
    }

    private void addAdmin(Model model, Admin admin) {
        model.addAttribute("user", admin);
        model.addAttribute("pendingUserCount", users.pendingLecturerCount());
    }

    private Admin requireAdmin(Principal principal) {
        User user = users.findByEmail(principal.getName());
        if (!(user instanceof Admin admin))
            throw new org.springframework.security.access.AccessDeniedException(
                    "Administrator access is required");
        return admin;
    }

    public record ResetLinkRow(String name, String email, String url, String expiresAt) {}
}
