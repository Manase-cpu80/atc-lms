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
            @RequestParam(required = false) String search,
            @RequestParam(name = "programme", required = false) String programme,
            @RequestParam(name = "course", required = false) String legacyCourse,
            @RequestParam(required = false) Integer ntaLevel,
            @RequestParam(required = false) Integer yearOfStudy,
            @RequestParam(required = false) Integer semester,
            @RequestParam(required = false) String assignment,
            @RequestParam(defaultValue = "0") int page,
            Principal principal,
            Model model) {
        model.addAttribute("user", requireAdmin(principal));
        String selectedProgramme = programme == null ? legacyCourse : programme;
        var modules =
                moduleFilters.page(
                        search,
                        selectedProgramme,
                        ntaLevel,
                        yearOfStudy,
                        semester,
                        assignment,
                        page,
                        20);
        model.addAttribute("modulesPage", modules);
        model.addAttribute("lecturers", users.approvedLecturers());
        model.addAttribute("pendingUserCount", users.pendingLecturerCount());
        model.addAttribute("availableCourses", moduleFilters.availableCourses());
        model.addAttribute("ntaLevels", moduleFilters.availableNtaLevels());
        model.addAttribute("semesters", moduleFilters.availableSemesters());
        model.addAttribute("selectedCourse", selectedProgramme);
        model.addAttribute("selectedNtaLevel", ntaLevel);
        model.addAttribute("selectedAssignment", assignment);
        model.addAttribute("selectedSemester", semester);
        model.addAttribute("search", search == null ? "" : search);
        return "admin-module-assignments";
    }

    @PostMapping("/{courseId}/assign")
    String assign(@PathVariable long courseId, @RequestParam long lecturerId, Principal principal) {
        Admin admin = requireAdmin(principal);
        courses.assignModule(admin, courseId, users.approvedLecturer(lecturerId));
        return "redirect:/admin/modules";
    }

    @PostMapping("/{courseId}/unassign")
    String unassign(@PathVariable long courseId, Principal principal) {
        courses.unassignModule(requireAdmin(principal), courseId);
        return "redirect:/admin/modules?assignment=UNASSIGNED";
    }

    private Admin requireAdmin(Principal principal) {
        User user = users.findByEmail(principal.getName());
        if (!(user instanceof Admin admin))
            throw new org.springframework.security.access.AccessDeniedException(
                    "Administrator access is required");
        return admin;
    }
}
