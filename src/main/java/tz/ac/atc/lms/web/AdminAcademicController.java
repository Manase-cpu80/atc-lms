package tz.ac.atc.lms.web;

import java.security.Principal;
import java.util.Arrays;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import tz.ac.atc.lms.admin.AcademicCatalogueService;
import tz.ac.atc.lms.admin.AcademicReferenceKind;
import tz.ac.atc.lms.user.Admin;
import tz.ac.atc.lms.user.User;
import tz.ac.atc.lms.user.UserService;

@Controller
public class AdminAcademicController {
    private final AcademicCatalogueService catalogue;
    private final UserService users;

    public AdminAcademicController(AcademicCatalogueService catalogue, UserService users) {
        this.catalogue = catalogue;
        this.users = users;
    }

    @GetMapping("/admin/academic")
    String academic(@RequestParam(required = false) String kind, Principal principal, Model model) {
        Admin admin = requireAdmin(principal);
        AcademicReferenceKind selected = parseKind(kind);
        model.addAttribute("user", admin);
        model.addAttribute("pendingUserCount", users.pendingLecturerCount());
        model.addAttribute(
                "references",
                selected == null
                        ? Arrays.stream(AcademicReferenceKind.values())
                                .flatMap(value -> catalogue.allReferences(value).stream())
                                .toList()
                        : catalogue.allReferences(selected));
        model.addAttribute("kinds", AcademicReferenceKind.values());
        model.addAttribute("departments", catalogue.activeDepartmentNames());
        model.addAttribute(
                "years",
                catalogue.allReferences(AcademicReferenceKind.ACADEMIC_YEAR).stream()
                        .filter(reference -> !reference.isArchived())
                        .map(reference -> reference.getName())
                        .toList());
        model.addAttribute("selectedKind", selected == null ? "" : selected.name());
        return "admin-academic";
    }

    @PostMapping("/admin/academic")
    String create(
            @RequestParam String kind,
            @RequestParam String name,
            @RequestParam(required = false) String parentName,
            @RequestParam(required = false) String award,
            Principal principal,
            RedirectAttributes redirect) {
        Admin admin = requireAdmin(principal);
        try {
            catalogue.create(
                    admin.getId(), AcademicReferenceKind.valueOf(kind), name, parentName, award);
            redirect.addFlashAttribute("adminNotice", "Academic item created.");
        } catch (IllegalArgumentException exception) {
            redirect.addFlashAttribute("adminError", exception.getMessage());
        }
        return "redirect:/admin/academic?kind=" + kind;
    }

    @PostMapping("/admin/academic/{id}/update")
    String update(
            @PathVariable long id,
            @RequestParam String name,
            @RequestParam(required = false) String parentName,
            @RequestParam(required = false) String award,
            Principal principal,
            RedirectAttributes redirect) {
        Admin admin = requireAdmin(principal);
        try {
            catalogue.update(admin.getId(), id, name, parentName, award);
            redirect.addFlashAttribute("adminNotice", "Academic item updated.");
        } catch (IllegalArgumentException exception) {
            redirect.addFlashAttribute("adminError", exception.getMessage());
        }
        return "redirect:/admin/academic";
    }

    @PostMapping("/admin/academic/{id}/archive")
    String archive(@PathVariable long id, Principal principal) {
        Admin admin = requireAdmin(principal);
        catalogue.setArchived(admin.getId(), id, true);
        return "redirect:/admin/academic";
    }

    @PostMapping("/admin/academic/{id}/restore")
    String restore(@PathVariable long id, Principal principal) {
        Admin admin = requireAdmin(principal);
        catalogue.setArchived(admin.getId(), id, false);
        return "redirect:/admin/academic";
    }

    private Admin requireAdmin(Principal principal) {
        User user = users.findByEmail(principal.getName());
        if (!(user instanceof Admin admin))
            throw new AccessDeniedException("Administrator access is required");
        return admin;
    }

    private static AcademicReferenceKind parseKind(String kind) {
        if (kind == null || kind.isBlank()) return null;
        try {
            return AcademicReferenceKind.valueOf(kind);
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }
}
