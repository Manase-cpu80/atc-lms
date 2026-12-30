package tz.ac.atc.lms.web;

import java.security.Principal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import tz.ac.atc.lms.course.AdminModuleFilterService;
import tz.ac.atc.lms.course.CourseService;
import tz.ac.atc.lms.user.Admin;
import tz.ac.atc.lms.user.User;
import tz.ac.atc.lms.user.UserService;

@Controller
@RequestMapping("/admin/modules")
public class AdminModuleController {
    private final CourseService courses;
    private final AdminModuleFilterService moduleFilters;
    private final UserService users;

    public AdminModuleController(
            CourseService courses, AdminModuleFilterService moduleFilters, UserService users) {
        this.courses = courses;
        this.moduleFilters = moduleFilters;
        this.users = users;
    }

    @GetMapping
    String assignments(
            @RequestParam(required = false) String course,
            @RequestParam(required = false) Integer yearOfStudy,
            @RequestParam(required = false) Integer semester,
            Principal principal,
            Model model) {
        model.addAttribute("user", requireAdmin(principal));
        model.addAttribute("modules", moduleFilters.filter(course, yearOfStudy, semester));
        model.addAttribute("lecturers", users.approvedLecturers());
        model.addAttribute("pendingUserCount", users.pendingLecturers().size());
        model.addAttribute("availableCourses", moduleFilters.availableCourses());
        model.addAttribute("studyYears", java.util.List.of(1, 2, 3));
        model.addAttribute("semesters", java.util.List.of(1, 2, 3, 4));
        model.addAttribute("selectedCourse", course);
        model.addAttribute("selectedYearOfStudy", yearOfStudy);
        model.addAttribute("selectedSemester", semester);
        return "admin-module-assignments";
    }

    @PostMapping("/{courseId}/assign")
    String assign(@PathVariable long courseId, @RequestParam long lecturerId, Principal principal) {
        Admin admin = requireAdmin(principal);
        courses.assignModule(admin, courseId, users.approvedLecturer(lecturerId));
        return "redirect:/admin/modules";
    }

    private Admin requireAdmin(Principal principal) {
        User user = users.findByEmail(principal.getName());
        if (!(user instanceof Admin admin))
            throw new org.springframework.security.access.AccessDeniedException(
                    "Administrator access is required");
        return admin;
    }
}
