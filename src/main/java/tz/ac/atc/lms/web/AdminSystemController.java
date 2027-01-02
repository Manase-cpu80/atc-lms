package tz.ac.atc.lms.web;

import java.security.Principal;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import tz.ac.atc.lms.admin.AdminSystemSettingsService;
import tz.ac.atc.lms.user.Admin;
import tz.ac.atc.lms.user.User;
import tz.ac.atc.lms.user.UserService;

@Controller
public class AdminSystemController {
    private final AdminSystemSettingsService settings;
    private final UserService users;

    public AdminSystemController(AdminSystemSettingsService settings, UserService users) {
        this.settings = settings;
        this.users = users;
    }

    @GetMapping("/admin/system")
    String page(Principal principal, Model model) {
        Admin admin = requireAdmin(principal);
        model.addAttribute("user", admin);
        model.addAttribute("pendingUserCount", users.pendingLecturerCount());
        model.addAttribute("settings", settings.current());
        return "admin-system";
    }

    @PostMapping("/admin/system")
    String update(
            @RequestParam String collegeName,
            @RequestParam(required = false) String currentSemester,
            @RequestParam int uploadLimitMb,
            @RequestParam(required = false) MultipartFile logoFile,
            @RequestParam(defaultValue = "false") boolean resetLogo,
            Principal principal,
            RedirectAttributes redirect) {
        Admin admin = requireAdmin(principal);
        try {
            settings.update(
                    admin.getId(),
                    collegeName,
                    currentSemester,
                    uploadLimitMb,
                    logoFile,
                    resetLogo);
            redirect.addFlashAttribute("adminNotice", "System settings saved.");
        } catch (IllegalArgumentException exception) {
            redirect.addFlashAttribute("adminError", exception.getMessage());
        }
        return "redirect:/admin/system";
    }

    private Admin requireAdmin(Principal principal) {
        User user = users.findByEmail(principal.getName());
        if (!(user instanceof Admin admin) || !admin.isEnabled())
            throw new AccessDeniedException("Administrator access is required");
        return admin;
    }
}
