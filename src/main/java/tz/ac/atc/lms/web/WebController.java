package tz.ac.atc.lms.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.security.Principal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import tz.ac.atc.lms.admin.AcademicCatalogueService;
import tz.ac.atc.lms.course.Course;
import tz.ac.atc.lms.course.CourseService;
import tz.ac.atc.lms.course.Lesson;
import tz.ac.atc.lms.course.StudentCurriculumService;
import tz.ac.atc.lms.course.StudentProgressService;
import tz.ac.atc.lms.user.*;

@Controller
public class WebController {
    private final UserService users;
    private final OnboardingCatalogue catalogue;
    private final AcademicCatalogueService academicCatalogue;
    private final StudentCurriculumService studentCurriculum;
    private final StudentProgressService studentProgress;
    private final CourseService courses;

    public WebController(
            UserService users,
            OnboardingCatalogue catalogue,
            AcademicCatalogueService academicCatalogue,
            StudentCurriculumService studentCurriculum,
            StudentProgressService studentProgress,
            CourseService courses) {
        this.users = users;
        this.catalogue = catalogue;
        this.academicCatalogue = academicCatalogue;
        this.studentCurriculum = studentCurriculum;
        this.studentProgress = studentProgress;
        this.courses = courses;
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
    String pendingLecturers(Principal principal, Model model) {
        model.addAttribute("user", users.findByEmail(principal.getName()));
        List<Instructor> lecturers = users.pendingLecturers();
        model.addAttribute("lecturers", lecturers);
        model.addAttribute("pendingUserCount", lecturers.size());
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

    @GetMapping({"/student", "/instructor"})
    String dashboard(Principal principal, Model model) {
        User user = users.findByEmail(principal.getName());
        model.addAttribute("user", user);
        if (user instanceof Student student) {
            Map<Integer, List<StudentCurriculumService.StudentModuleSummary>> modules =
                    studentCurriculum.modulesFor(student);
            model.addAttribute("modulesBySemester", modules);
            Map<Long, Integer> completedCounts = new LinkedHashMap<>();
            modules.values().stream()
                    .flatMap(List::stream)
                    .filter(module -> module.course() != null)
                    .forEach(
                            module ->
                                    completedCounts.put(
                                            module.course().getId(),
                                            studentProgress.completedCount(
                                                    student, module.course())));
            model.addAttribute("completedCounts", completedCounts);
        } else if (user instanceof Instructor instructor) {
            model.addAttribute("assignedModules", courses.assignedModules(instructor));
        }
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
                        .filter(Lesson::isPublished)
                        .toList());
        model.addAttribute("completedLessonIds", studentProgress.completedLessonIds(student));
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
                        .filter(Lesson::isPublished)
                        .toList();
        model.addAttribute("user", student);
        model.addAttribute("course", course);
        model.addAttribute("lesson", lesson);
        model.addAttribute("lessonNumber", lessons.indexOf(lesson) + 1);
        model.addAttribute("lessonCount", lessons.size());
        model.addAttribute("completedLessonIds", studentProgress.completedLessonIds(student));
        return "student-lesson";
    }

    @PostMapping("/student/modules/{courseId}/lessons/{lessonId}/complete")
    String completeLesson(
            @PathVariable long courseId, @PathVariable long lessonId, Principal principal) {
        studentProgress.markComplete(requireStudent(principal), courseId, lessonId);
        return "redirect:/student/modules/" + courseId + "/lessons/" + lessonId;
    }

    @GetMapping("/student/modules/{courseId}/lessons/{lessonId}/notes")
    ResponseEntity<byte[]> downloadLessonNotes(
            @PathVariable long courseId, @PathVariable long lessonId, Principal principal) {
        Lesson lesson =
                studentCurriculum.requireStudentLesson(
                        requireStudent(principal), courseId, lessonId);
        if (lesson.getType() != tz.ac.atc.lms.course.LessonType.PDF_NOTE
                || lesson.getPdfData() == null)
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.NOT_FOUND);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename(lesson.getPdfFileName())
                                .build()
                                .toString())
                .body(lesson.getPdfData());
    }

    private Student requireStudent(Principal principal) {
        User user = users.findByEmail(principal.getName());
        if (!(user instanceof Student student))
            throw new org.springframework.security.access.AccessDeniedException(
                    "A student account is required");
        return student;
    }

    private void addOnboardingCatalogue(Model model) {
        model.addAttribute("departments", academicCatalogue.activeDepartments());
        model.addAttribute("departmentNames", academicCatalogue.activeDepartmentNames());
        model.addAttribute("lecturerTitles", catalogue.lecturerTitles());
        model.addAttribute("ntaLevels", catalogue.ntaLevels());
    }
}
