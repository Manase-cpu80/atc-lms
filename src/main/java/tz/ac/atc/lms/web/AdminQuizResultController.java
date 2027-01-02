package tz.ac.atc.lms.web;

import java.security.Principal;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import tz.ac.atc.lms.admin.AdminQuizResultService;
import tz.ac.atc.lms.user.Admin;
import tz.ac.atc.lms.user.User;
import tz.ac.atc.lms.user.UserService;

@Controller
public class AdminQuizResultController {
    private final AdminQuizResultService results;
    private final UserService users;

    public AdminQuizResultController(AdminQuizResultService results, UserService users) {
        this.results = results;
        this.users = users;
    }

    @GetMapping("/admin/results")
    String results(@RequestParam(defaultValue = "0") int page, Principal principal, Model model) {
        Admin admin = requireAdmin(principal);
        model.addAttribute("user", admin);
        model.addAttribute("pendingUserCount", users.pendingLecturerCount());
        model.addAttribute("results", results.page(admin.getId(), page));
        return "admin-results";
    }

    @PostMapping("/admin/results/{id}/approve")
    String approve(@PathVariable long id, Principal principal) {
        results.approve(requireAdmin(principal).getId(), id);
        return "redirect:/admin/results";
    }

    @PostMapping("/admin/results/{id}/publish")
    String publish(@PathVariable long id, Principal principal) {
        results.publish(requireAdmin(principal).getId(), id);
        return "redirect:/admin/results";
    }

    @GetMapping("/admin/results/{id}/history")
    String history(@PathVariable long id, Principal principal, Model model) {
        Admin admin = requireAdmin(principal);
        model.addAttribute("user", admin);
        model.addAttribute("pendingUserCount", users.pendingLecturerCount());
        model.addAttribute("history", results.history(admin.getId(), id));
        model.addAttribute("attemptId", id);
        return "admin-result-history";
    }

    private Admin requireAdmin(Principal principal) {
        User user = users.findByEmail(principal.getName());
        if (!(user instanceof Admin admin) || !admin.isEnabled())
            throw new AccessDeniedException("Administrator access is required");
        return admin;
    }
}
