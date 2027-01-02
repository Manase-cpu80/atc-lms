package tz.ac.atc.lms.web;

import java.security.Principal;
import org.springframework.data.domain.Page;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import tz.ac.atc.lms.admin.AdminAuditEvent;
import tz.ac.atc.lms.admin.AdminAuditService;
import tz.ac.atc.lms.admin.AdminReportService;
import tz.ac.atc.lms.user.Admin;
import tz.ac.atc.lms.user.User;
import tz.ac.atc.lms.user.UserService;

@Controller
public class AdminOversightController {
    private final AdminAuditService audit;
    private final AdminReportService reports;
    private final UserService users;

    public AdminOversightController(
            AdminAuditService audit, AdminReportService reports, UserService users) {
        this.audit = audit;
        this.reports = reports;
        this.users = users;
    }

    @GetMapping("/admin/audit")
    String audit(@RequestParam(defaultValue = "0") int page, Principal principal, Model model) {
        Admin admin = requireAdmin(principal);
        Page<AdminAuditEvent> events = audit.latest(Math.max(0, Math.min(page, 10000)), 25);
        model.addAttribute("user", admin);
        model.addAttribute("pendingUserCount", users.pendingLecturerCount());
        model.addAttribute(
                "events",
                events.map(
                        event ->
                                new AuditRow(
                                        event.getActorEmail(),
                                        event.getAction(),
                                        java.time.format.DateTimeFormatter.ofPattern(
                                                        "dd MMM yyyy HH:mm")
                                                .withZone(
                                                        java.time.ZoneId.of("Africa/Dar_es_Salaam"))
                                                .format(event.getOccurredAt()))));
        return "admin-audit";
    }

    @GetMapping("/admin/reports")
    String reports(Principal principal, Model model) {
        Admin admin = requireAdmin(principal);
        model.addAttribute("user", admin);
        model.addAttribute("pendingUserCount", users.pendingLecturerCount());
        AdminReportService.Reports data = reports.reports();
        model.addAttribute("reports", data);
        model.addAttribute("quizResults", data.recentQuizResults());
        return "admin-reports";
    }

    private Admin requireAdmin(Principal principal) {
        User user = users.findByEmail(principal.getName());
        if (!(user instanceof Admin admin) || !admin.isEnabled())
            throw new AccessDeniedException("Administrator access is required");
        return admin;
    }

    public record AuditRow(String actor, String action, String occurredAt) {}
}
