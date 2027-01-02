package tz.ac.atc.lms.web;

import java.security.Principal;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import tz.ac.atc.lms.admin.AcademicCatalogueService;
import tz.ac.atc.lms.admin.AdminRoleService;
import tz.ac.atc.lms.user.Admin;
import tz.ac.atc.lms.user.User;
import tz.ac.atc.lms.user.UserService;

@Controller
public class AdminHeadsController {
    private final AdminRoleService roles;
    private final AcademicCatalogueService catalogue;
    private final UserService users;

    public AdminHeadsController(
            AdminRoleService roles, AcademicCatalogueService catalogue, UserService users) {
        this.roles = roles;
        this.catalogue = catalogue;
        this.users = users;
    }

    @GetMapping("/admin/heads")
    String page(Principal principal, Model model) {
        addModel(requireAdmin(principal), model);
        return "admin-heads";
    }

    @PostMapping("/admin/heads")
    String create(
            @RequestParam String name,
            @RequestParam String email,
            @RequestParam String department,
            Principal principal,
            Model model) {
        Admin admin = requireAdmin(principal);
        try {
            model.addAttribute(
                    "resetLink",
                    roles.createHeadOfDepartment(admin.getId(), name, email, department).token());
        } catch (IllegalArgumentException exception) {
            model.addAttribute("error", exception.getMessage());
        }
        addModel(admin, model);
        return "admin-heads";
    }

    private void addModel(Admin admin, Model model) {
        model.addAttribute("user", admin);
        model.addAttribute("pendingUserCount", users.pendingLecturerCount());
        model.addAttribute("departments", catalogue.activeDepartmentNames());
    }

    private Admin requireAdmin(Principal principal) {
        User user = users.findByEmail(principal.getName());
        if (!(user instanceof Admin admin) || !admin.isEnabled())
            throw new AccessDeniedException("Administrator access is required");
        return admin;
    }
}
