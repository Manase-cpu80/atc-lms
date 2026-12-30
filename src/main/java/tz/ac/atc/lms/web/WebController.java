package tz.ac.atc.lms.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.security.Principal;
import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import tz.ac.atc.lms.course.Course;
import tz.ac.atc.lms.course.Lesson;
import tz.ac.atc.lms.course.StudentCurriculumService;
import tz.ac.atc.lms.user.*;

@Controller
public class WebController {
    private final UserService users;
    private final OnboardingCatalogue catalogue;
    private final StudentCurriculumService studentCurriculum;

    public WebController(
            UserService users,
            OnboardingCatalogue catalogue,
            StudentCurriculumService studentCurriculum) {
        this.users = users;
        this.catalogue = catalogue;
        this.studentCurriculum = studentCurriculum;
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

    @GetMapping({"/admin/users", "/admin/lecturers"})
    String pendingLecturers(Principal principal, Model model) {
        model.addAttribute("user", users.findByEmail(principal.getName()));
        model.addAttribute("lecturers", users.pendingLecturers());
        return "lecturers";
    }

    @PostMapping({"/admin/users/{id}/approve", "/admin/lecturers/{id}/approve"})
    String approveLecturer(@PathVariable long id) {
        users.approveLecturer(id, true);
        return "redirect:/admin/users";
    }

    @PostMapping({"/admin/users/{id}/reject", "/admin/lecturers/{id}/reject"})
    String rejectLecturer(@PathVariable long id) {
        users.approveLecturer(id, false);
        return "redirect:/admin/users";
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
        User user = users.findByEmail(principal.getName());
        model.addAttribute("user", user);
        if (user instanceof Admin)
            model.addAttribute("pendingUserCount", users.pendingLecturers().size());
        if (user instanceof Student student)
            model.addAttribute("modulesBySemester", studentCurriculum.modulesFor(student));
        return "dashboard";
    }

    @GetMapping("/student/modules/{courseId}")
    String studentModule(@PathVariable long courseId, Principal principal, Model model) {
        Student student = requireStudent(principal);
        Course course = studentCurriculum.requireStudentModule(student, courseId);
        model.addAttribute("user", student);
        model.addAttribute("course", course);
        model.addAttribute(
                "lessons",
                course.getModules().stream()
                        .flatMap(module -> module.getLessons().stream())
                        .toList());
        return "student-module";
    }

    @GetMapping("/student/modules/{courseId}/lessons/{lessonId}")
    String studentLesson(
            @PathVariable long courseId,
            @PathVariable long lessonId,
            Principal principal,
            Model model) {
        Student student = requireStudent(principal);
        Course course = studentCurriculum.requireStudentModule(student, courseId);
        Lesson lesson = studentCurriculum.requireStudentLesson(student, courseId, lessonId);
        List<Lesson> lessons =
                course.getModules().stream()
                        .flatMap(module -> module.getLessons().stream())
                        .toList();
        model.addAttribute("user", student);
        model.addAttribute("course", course);
        model.addAttribute("lesson", lesson);
        model.addAttribute("lessonNumber", lessons.indexOf(lesson) + 1);
        model.addAttribute("lessonCount", lessons.size());
        return "student-lesson";
    }

    private Student requireStudent(Principal principal) {
        User user = users.findByEmail(principal.getName());
        if (!(user instanceof Student student))
            throw new org.springframework.security.access.AccessDeniedException(
                    "A student account is required");
        return student;
    }

    private void addOnboardingCatalogue(Model model) {
        model.addAttribute("departments", catalogue.departments());
        model.addAttribute("departmentNames", catalogue.departmentNames());
        model.addAttribute("lecturerTitles", catalogue.lecturerTitles());
        model.addAttribute("ntaLevels", catalogue.ntaLevels());
    }
}
