package tz.ac.atc.lms.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.security.Principal;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import tz.ac.atc.lms.admin.AdminMfaQrCodeService;
import tz.ac.atc.lms.admin.AdminMfaService;
import tz.ac.atc.lms.admin.AdminSecurityService;
import tz.ac.atc.lms.user.Admin;
import tz.ac.atc.lms.user.User;
import tz.ac.atc.lms.user.UserService;

@Controller
public class AdminSecurityController {
    private final AdminMfaService mfa;
    private final AdminMfaQrCodeService qrCodes;
    private final AdminSecurityService security;
    private final UserService users;

    public AdminSecurityController(
            AdminMfaService mfa,
            AdminMfaQrCodeService qrCodes,
            AdminSecurityService security,
            UserService users) {
        this.mfa = mfa;
        this.qrCodes = qrCodes;
        this.security = security;
        this.users = users;
    }

    @GetMapping("/admin/security")
    String page(Principal principal, HttpServletRequest request, Model model) {
        Admin admin = requireAdmin(principal);
        common(admin, model);
        model.addAttribute("mfaEnabled", mfa.isEnabled(admin.getId()));
        model.addAttribute(
                "sessions",
                security.activeSessions(admin.getId(), request.getSession(false).getId()));
        model.addAttribute("failures", security.failedSignIns(admin.getId(), 0));
        return "admin-security";
    }

    @GetMapping("/admin/security/mfa")
    String setupPage(Principal principal, HttpSession session, Model model) {
        Admin admin = requireAdmin(principal);
        if (mfa.isEnabled(admin.getId())) return "redirect:/admin/security/verify";
        String secret = (String) session.getAttribute("adminMfaSetupSecret");
        if (secret == null) {
            AdminMfaService.Setup setup = mfa.setup(admin.getId());
            secret = setup.secret();
            session.setAttribute("adminMfaSetupSecret", secret);
            session.setAttribute("adminMfaSetupUri", setup.otpauthUri());
        }
        common(admin, model);
        model.addAttribute("secret", secret);
        model.addAttribute(
                "qrCodeDataUri",
                qrCodes.dataUri((String) session.getAttribute("adminMfaSetupUri")));
        return "admin-mfa-setup";
    }

    @PostMapping("/admin/security/mfa/reset")
    String resetSetup(Principal principal, HttpSession session) {
        Admin admin = requireAdmin(principal);
        if (mfa.isEnabled(admin.getId())) return "redirect:/admin/security/verify";
        security.endOtherSessions(admin.getId(), session.getId());
        AdminMfaService.Setup setup = mfa.setup(admin.getId());
        session.setAttribute("adminMfaSetupSecret", setup.secret());
        session.setAttribute("adminMfaSetupUri", setup.otpauthUri());
        return "redirect:/admin/security/mfa?keyReset";
    }

    @PostMapping("/admin/security/mfa/enable")
    String enable(
            @RequestParam String code, Principal principal, HttpSession session, Model model) {
        Admin admin = requireAdmin(principal);
        String secret = (String) session.getAttribute("adminMfaSetupSecret");
        if (secret == null) return "redirect:/admin/security/mfa";
        try {
            model.addAttribute("recoveryCodes", mfa.enable(admin.getId(), secret, code));
            session.removeAttribute("adminMfaSetupSecret");
            session.removeAttribute("adminMfaSetupUri");
            session.setAttribute("adminMfaVerified", true);
            common(admin, model);
            return "admin-mfa-recovery";
        } catch (IllegalArgumentException | IllegalStateException exception) {
            model.addAttribute("error", exception.getMessage());
            model.addAttribute("secret", secret);
            model.addAttribute(
                    "qrCodeDataUri",
                    qrCodes.dataUri((String) session.getAttribute("adminMfaSetupUri")));
            common(admin, model);
            return "admin-mfa-setup";
        }
    }

    @GetMapping("/admin/security/verify")
    String verifyPage(Principal principal, Model model) {
        Admin admin = requireAdmin(principal);
        if (!mfa.isEnabled(admin.getId())) return "redirect:/admin/security/mfa";
        common(admin, model);
        return "admin-mfa-verify";
    }

    @PostMapping("/admin/security/verify")
    String verify(
            @RequestParam String code, Principal principal, HttpSession session, Model model) {
        Admin admin = requireAdmin(principal);
        if (mfa.verify(admin.getId(), code)) {
            session.setAttribute("adminMfaVerified", true);
            return "redirect:/admin";
        }
        model.addAttribute("error", "That authenticator or recovery code is invalid.");
        common(admin, model);
        return "admin-mfa-verify";
    }

    @PostMapping("/admin/security/sessions/end-others")
    String endOtherSessions(Principal principal, HttpServletRequest request) {
        Admin admin = requireAdmin(principal);
        security.endOtherSessions(admin.getId(), request.getSession(false).getId());
        return "redirect:/admin/security?sessionsEnded";
    }

    private void common(Admin admin, Model model) {
        model.addAttribute("user", admin);
        model.addAttribute("pendingUserCount", users.pendingLecturerCount());
    }

    private Admin requireAdmin(Principal principal) {
        User user = users.findByEmail(principal.getName());
        if (!(user instanceof Admin admin) || !admin.isEnabled())
            throw new AccessDeniedException("Administrator access is required");
        return admin;
    }
}
