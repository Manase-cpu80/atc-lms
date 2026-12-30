package tz.ac.atc.lms.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.security.Principal;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import tz.ac.atc.lms.user.*;

@Controller
public class WebController {
    private final UserService users;
    private final OnboardingCatalogue catalogue;

    public WebController(UserService users, OnboardingCatalogue catalogue) {
        this.users = users;
        this.catalogue = catalogue;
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

    @GetMapping("/onboarding")
    String onboardingPage(Principal principal, Model model) {
        User user = users.findByEmail(principal.getName());
        if (user instanceof PendingUser) {
            model.addAttribute("form", new OnboardingForm("", "", "", "", "", "", "", ""));
            addOnboardingCatalogue(model);
            return "onboarding";
        }
        return user instanceof Instructor instructor && !instructor.isApproved()
                ? "waiting"
                : "redirect:" + user.dashboardPath();
    }

    @PostMapping("/onboarding")
    String completeOnboarding(
            Principal principal,
            @Valid @ModelAttribute("form") OnboardingForm form,
            BindingResult result,
            Model model,
            HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication) {
        try {
            if (!result.hasErrors()) users.completeOnboarding(principal.getName(), form);
        } catch (IllegalArgumentException ex) {
            result.reject("onboarding", ex.getMessage());
        }
        if (result.hasErrors()) {
            addOnboardingCatalogue(model);
            return "onboarding";
        }
        new SecurityContextLogoutHandler().logout(request, response, authentication);
        return "redirect:/login?onboardingComplete";
    }

    @GetMapping("/approval")
    String approval(Principal principal) {
        User user = users.findByEmail(principal.getName());
        return user instanceof Instructor instructor && !instructor.isApproved()
                ? "waiting"
                : "redirect:" + user.dashboardPath();
    }

    @GetMapping("/admin/lecturers")
    String pendingLecturers(Model model) {
        model.addAttribute("lecturers", users.pendingLecturers());
        return "lecturers";
    }

    @PostMapping("/admin/lecturers/{id}/approve")
    String approveLecturer(@PathVariable long id) {
        users.approveLecturer(id, true);
        return "redirect:/admin/lecturers";
    }

    @PostMapping("/admin/lecturers/{id}/reject")
    String rejectLecturer(@PathVariable long id) {
        users.approveLecturer(id, false);
        return "redirect:/admin/lecturers";
    }

    @GetMapping("/")
    String home(Principal principal) {
        User user = users.findByEmail(principal.getName());
        if (user instanceof PendingUser) return "redirect:/onboarding";
        if (user instanceof Instructor instructor && !instructor.isApproved())
            return "redirect:/approval";
        return "redirect:" + user.dashboardPath();
    }

    @GetMapping({"/student", "/instructor", "/admin"})
    String dashboard(Principal principal, Model model) {
        model.addAttribute("user", users.findByEmail(principal.getName()));
        return "dashboard";
    }

    private void addOnboardingCatalogue(Model model) {
        model.addAttribute("departments", catalogue.departments());
        model.addAttribute("departmentNames", catalogue.departmentNames());
        model.addAttribute("lecturerTitles", catalogue.lecturerTitles());
        model.addAttribute("ntaLevels", catalogue.ntaLevels());
    }
}
