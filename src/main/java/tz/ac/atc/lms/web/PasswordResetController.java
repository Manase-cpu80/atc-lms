package tz.ac.atc.lms.web;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import tz.ac.atc.lms.admin.AdminAccountService;

@Controller
public class PasswordResetController {
    private final AdminAccountService accounts;

    public PasswordResetController(AdminAccountService accounts) {
        this.accounts = accounts;
    }

    @GetMapping("/password-reset")
    String form(@RequestParam(required = false) String token, Model model) {
        model.addAttribute("token", token == null ? "" : token);
        model.addAttribute("usable", accounts.isResetLinkUsable(token));
        return "password-reset";
    }

    @PostMapping("/password-reset")
    String reset(
            @RequestParam String token,
            @RequestParam String password,
            @RequestParam String confirmation,
            Model model) {
        try {
            if (accounts.completePasswordReset(token, password, confirmation))
                return "redirect:/login?passwordReset";
            model.addAttribute("error", "This reset link has expired or has already been used.");
        } catch (IllegalArgumentException exception) {
            model.addAttribute("error", exception.getMessage());
        }
        model.addAttribute("token", token);
        model.addAttribute("usable", accounts.isResetLinkUsable(token));
        return "password-reset";
    }
}
