package tz.ac.atc.lms.web;

import java.security.Principal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import tz.ac.atc.lms.admin.AcademicCatalogueService;
import tz.ac.atc.lms.admin.AdminPromotionService;
import tz.ac.atc.lms.admin.StudentPromotionDecision;
import tz.ac.atc.lms.user.Admin;
import tz.ac.atc.lms.user.Student;
import tz.ac.atc.lms.user.User;
import tz.ac.atc.lms.user.UserService;

@Controller
public class AdminPromotionController {
    private final AdminPromotionService promotions;
    private final AcademicCatalogueService academic;
    private final UserService users;

    public AdminPromotionController(
            AdminPromotionService promotions,
            AcademicCatalogueService academic,
            UserService users) {
        this.promotions = promotions;
        this.academic = academic;
        this.users = users;
    }

    @GetMapping("/admin/promotions")
    String form(Principal principal, Model model) {
        Admin admin = requireAdmin(principal);
        model.addAttribute("user", admin);
        model.addAttribute("pendingUserCount", users.pendingLecturerCount());
        model.addAttribute("programmes", academic.activeProgrammeNames());
        model.addAttribute("academicYears", academic.activeAcademicYears());
        return "admin-promotions";
    }

    @PostMapping("/admin/promotions/preview")
    String preview(
            @RequestParam String programme,
            @RequestParam String ntaLevel,
            @RequestParam int yearOfStudy,
            @RequestParam String academicYear,
            Principal principal,
            Model model) {
        Admin admin = requireAdmin(principal);
        if (!academic.hasActiveProgramme(programme))
            throw new IllegalArgumentException("Choose an active programme");
        if (!academic.hasActiveAcademicYear(academicYear))
            throw new IllegalArgumentException("Choose an active academic year");
        List<Student> students =
                promotions.preview(admin.getId(), programme, ntaLevel, yearOfStudy);
        Map<Long, List<tz.ac.atc.lms.course.Course>> carryChoices =
                promotions.carryChoices(admin.getId(), students);
        model.addAttribute("user", admin);
        model.addAttribute("pendingUserCount", users.pendingLecturerCount());
        model.addAttribute("students", students);
        model.addAttribute("carryChoices", carryChoices);
        model.addAttribute("programme", programme);
        model.addAttribute("ntaLevel", ntaLevel);
        model.addAttribute("yearOfStudy", yearOfStudy);
        model.addAttribute("academicYear", academicYear);
        model.addAttribute("decisions", StudentPromotionDecision.values());
        return "admin-promotion-preview";
    }

    @PostMapping("/admin/promotions/confirm")
    String confirm(
            @RequestParam String programme,
            @RequestParam String ntaLevel,
            @RequestParam int yearOfStudy,
            @RequestParam String academicYear,
            @RequestParam MultiValueMap<String, String> form,
            Principal principal,
            RedirectAttributes redirect) {
        Admin admin = requireAdmin(principal);
        List<AdminPromotionService.PromotionCommand> commands = new ArrayList<>();
        for (Map.Entry<String, List<String>> entry : form.entrySet()) {
            if (!entry.getKey().startsWith("decision-")) continue;
            long studentId = parseId(entry.getKey().substring("decision-".length()));
            String decisionValue = first(form, entry.getKey());
            if (decisionValue == null || decisionValue.isBlank())
                throw new IllegalArgumentException("Choose a decision for every student");
            StudentPromotionDecision decision = StudentPromotionDecision.valueOf(decisionValue);
            String targetLevel = first(form, "target-level-" + studentId);
            Integer targetYear = parseOptionalInteger(first(form, "target-year-" + studentId));
            List<Long> carried =
                    form.getOrDefault("carry-" + studentId, List.of()).stream()
                            .map(AdminPromotionController::parseId)
                            .toList();
            commands.add(
                    new AdminPromotionService.PromotionCommand(
                            studentId, decision, targetLevel, targetYear, carried));
        }
        int count =
                promotions.confirm(
                        admin.getId(), programme, ntaLevel, yearOfStudy, academicYear, commands);
        redirect.addFlashAttribute("adminNotice", "Saved decisions for " + count + " students.");
        return "redirect:/admin/promotions/history";
    }

    @GetMapping("/admin/promotions/history")
    String history(Principal principal, Model model) {
        Admin admin = requireAdmin(principal);
        model.addAttribute("user", admin);
        model.addAttribute("pendingUserCount", users.pendingLecturerCount());
        model.addAttribute("history", promotions.history(admin.getId()));
        return "admin-promotion-history";
    }

    private Admin requireAdmin(Principal principal) {
        User user = users.findByEmail(principal.getName());
        if (!(user instanceof Admin admin) || !admin.isEnabled())
            throw new AccessDeniedException("Administrator access is required");
        return admin;
    }

    private static String first(MultiValueMap<String, String> values, String key) {
        return values.getFirst(key);
    }

    private static long parseId(String value) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("The student or module list is invalid", exception);
        }
    }

    private static Integer parseOptionalInteger(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return Integer.valueOf(value);
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Choose a valid next year of study", exception);
        }
    }
}
