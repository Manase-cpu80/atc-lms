package tz.ac.atc.lms.web;

import java.security.Principal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import tz.ac.atc.lms.admin.AdminDashboardService;
import tz.ac.atc.lms.user.Admin;
import tz.ac.atc.lms.user.User;
import tz.ac.atc.lms.user.UserService;

@Controller
public class AdminDashboardController {
    private final AdminDashboardService dashboard;
    private final UserService users;

    public AdminDashboardController(AdminDashboardService dashboard, UserService users) {
        this.dashboard = dashboard;
        this.users = users;
    }

    @GetMapping("/admin")
    String dashboard(Principal principal, Model model) {
        User user = users.findByEmail(principal.getName());
        if (!(user instanceof Admin admin))
            throw new org.springframework.security.access.AccessDeniedException(
                    "Administrator access is required");
        model.addAttribute("user", admin);
        model.addAttribute("pendingUserCount", users.pendingLecturerCount());
        model.addAttribute("dashboard", dashboard.dashboard());
        return "admin-dashboard";
    }
}
