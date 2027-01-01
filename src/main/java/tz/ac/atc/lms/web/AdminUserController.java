package tz.ac.atc.lms.web;

import java.security.Principal;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import tz.ac.atc.lms.admin.AcademicCatalogueService;
import tz.ac.atc.lms.admin.AdminAccountService;
import tz.ac.atc.lms.admin.AdminUserDirectoryService;
import tz.ac.atc.lms.admin.AdminUserEditForm;
import tz.ac.atc.lms.user.Admin;
import tz.ac.atc.lms.user.OnboardingCatalogue;
import tz.ac.atc.lms.user.User;
import tz.ac.atc.lms.user.UserService;

@Controller
@RequestMapping("/admin/users")
public class AdminUserController {
    private final AdminUserDirectoryService directory;
    private final AdminAccountService accounts;
    private final UserService users;
    private final OnboardingCatalogue catalogue;
    private final AcademicCatalogueService academicCatalogue;

    public AdminUserController(
            AdminUserDirectoryService directory,
            AdminAccountService accounts,
            UserService users,
            OnboardingCatalogue catalogue,
            AcademicCatalogueService academicCatalogue) {
        this.directory = directory;
        this.accounts = accounts;
        this.users = users;
        this.catalogue = catalogue;
        this.academicCatalogue = academicCatalogue;
    }

    @GetMapping
    String users(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String role,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            Principal principal,
            Model model) {
        Admin admin = requireAdmin(principal);
        Page<AdminUserDirectoryService.UserRow> results =
                directory.search(search, role, status, page, 10, admin.getId());
        model.addAttribute("user", admin);
        model.addAttribute("pendingUserCount", users.pendingLecturerCount());
        model.addAttribute("usersPage", results);
        model.addAttribute("search", search == null ? "" : search);
        model.addAttribute("selectedRole", role == null ? "" : role);
        model.addAttribute("selectedStatus", status == null ? "" : status);
        return "admin-users";
    }

    @GetMapping("/{id}")
    String details(@PathVariable long id, Principal principal, Model model) {
        Admin admin = requireAdmin(principal);
        model.addAttribute("user", admin);
        model.addAttribute("pendingUserCount", users.pendingLecturerCount());
        model.addAttribute("account", directory.details(id, admin.getId()));
        model.addAttribute("departments", usersCatalogueDepartments());
        model.addAttribute("titles", usersCatalogueTitles());
        return "admin-user-details";
    }

    @PostMapping("/{id}/edit")
    String edit(
            @PathVariable long id,
            @org.springframework.web.bind.annotation.ModelAttribute AdminUserEditForm form,
            Principal principal,
            RedirectAttributes redirect) {
        Admin admin = requireAdmin(principal);
        try {
            accounts.updateProfile(admin.getId(), id, form);
            redirect.addFlashAttribute("adminNotice", "User details were saved.");
        } catch (IllegalArgumentException exception) {
            redirect.addFlashAttribute("adminError", exception.getMessage());
        }
        return "redirect:/admin/users/" + id;
    }

    @PostMapping("/{id}/password-reset")
    String issuePasswordReset(@PathVariable long id, Principal principal, Model model) {
        Admin admin = requireAdmin(principal);
        var issued = accounts.issueResetLink(admin.getId(), id);
        model.addAttribute("user", admin);
        model.addAttribute("pendingUserCount", users.pendingLecturerCount());
        model.addAttribute("account", directory.details(id, admin.getId()));
        model.addAttribute(
                "resetUrl",
                ServletUriComponentsBuilder.fromCurrentContextPath()
                        .path("/password-reset")
                        .queryParam("token", issued.token())
                        .build()
                        .toUriString());
        model.addAttribute("expiresAt", issued.expiresAt());
        model.addAttribute(
                "expiresAtLabel",
                java.time.format.DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm")
                        .withZone(java.time.ZoneId.of("Africa/Dar_es_Salaam"))
                        .format(issued.expiresAt()));
        return "admin-reset-link";
    }

    @PostMapping("/{id}/disable")
    String disable(@PathVariable long id, Principal principal) {
        Admin admin = requireAdmin(principal);
        accounts.setEnabled(admin.getId(), id, false);
        return "redirect:/admin/users/" + id;
    }

    @PostMapping("/{id}/enable")
    String enable(@PathVariable long id, Principal principal) {
        Admin admin = requireAdmin(principal);
        accounts.setEnabled(admin.getId(), id, true);
        return "redirect:/admin/users/" + id;
    }

    private java.util.List<String> usersCatalogueDepartments() {
        return academicCatalogue.activeDepartmentNames();
    }

    private java.util.List<String> usersCatalogueTitles() {
        return catalogue.lecturerTitles();
    }

    private Admin requireAdmin(Principal principal) {
        User user = users.findByEmail(principal.getName());
        if (!(user instanceof Admin admin))
            throw new org.springframework.security.access.AccessDeniedException(
                    "Administrator access is required");
        return admin;
    }
}
