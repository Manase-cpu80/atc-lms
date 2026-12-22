package tz.ac.atc.lms.web;

import jakarta.validation.Valid;
import java.security.Principal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import tz.ac.atc.lms.user.*;

@Controller
public class WebController {
    private final UserService users;

    public WebController(UserService users) {
        this.users = users;
    }

    @GetMapping("/login")
    String login() {
        return "login";
    }

    @GetMapping("/register")
    String registerPage(Model model) {
        model.addAttribute("form", new RegistrationForm("", "", ""));
        return "register";
    }

    @PostMapping("/register")
    String register(@Valid @ModelAttribute("form") RegistrationForm form, BindingResult result) {
        if (!result.hasErrors() && !users.registerStudent(form)) {
            result.rejectValue("email", "taken", "That email is already registered");
        }
        return result.hasErrors() ? "register" : "redirect:/login?registered";
    }

    @GetMapping("/")
    String home(Principal principal) {
        return "redirect:" + users.findByEmail(principal.getName()).dashboardPath();
    }

    @GetMapping({"/student", "/instructor", "/admin"})
    String dashboard(Principal principal, Model model) {
        model.addAttribute("user", users.findByEmail(principal.getName()));
        return "dashboard";
    }
}
