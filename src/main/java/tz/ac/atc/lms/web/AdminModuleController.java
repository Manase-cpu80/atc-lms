package tz.ac.atc.lms.web;

import java.security.Principal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import tz.ac.atc.lms.admin.AcademicCatalogueService;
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
    private final AcademicCatalogueService academicCatalogue;

    public AdminModuleController(
            CourseService courses,
            AdminModuleFilterService moduleFilters,
            UserService users,
            AcademicCatalogueService academicCatalogue) {
        this.courses = courses;
        this.moduleFilters = moduleFilters;
        this.users = users;
        this.academicCatalogue = academicCatalogue;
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
        model.addAttribute("academicYears", moduleFilters.availableAcademicYears());
        model.addAttribute("ntaLevels", java.util.List.of(4, 5, 6, 7, 8));
        model.addAttribute("semesters", moduleFilters.availableSemesters());
        model.addAttribute("selectedCourse", selectedProgramme);
        model.addAttribute("selectedNtaLevel", ntaLevel);
        model.addAttribute("selectedAssignment", assignment);
        model.addAttribute("selectedSemester", semester);
        model.addAttribute("search", search == null ? "" : search);
        return "admin-module-assignments";
    }

    @GetMapping("/{courseId}")
    String editModule(@PathVariable long courseId, Principal principal, Model model) {
        Admin admin = requireAdmin(principal);
        model.addAttribute("user", admin);
        model.addAttribute("pendingUserCount", users.pendingLecturerCount());
        model.addAttribute("module", courses.adminCourse(admin, courseId));
        model.addAttribute("programmes", moduleFilters.availableCourses());
        model.addAttribute("levels", java.util.List.of(4, 5, 6, 7, 8));
        model.addAttribute("academicYears", moduleFilters.availableAcademicYears());
        return "admin-module-edit";
    }

    @PostMapping
    String createModule(
            @RequestParam String title,
            @RequestParam String description,
            @RequestParam String programme,
            @RequestParam Integer ntaLevel,
            @RequestParam Integer semester,
            @RequestParam(required = false) String academicYear,
            @RequestParam(required = false) String moduleCode,
            @RequestParam(required = false) Integer credits,
            @RequestParam(required = false) Integer prospectusPage,
            Principal principal,
            RedirectAttributes redirect) {
        Admin admin = requireAdmin(principal);
        try {
            validateModuleCatalogue(programme, semester, academicYear);
            courses.createCurriculumModule(
                    admin,
                    title,
                    description,
                    programme,
                    ntaLevel,
                    semester,
                    academicYear,
                    moduleCode,
                    credits,
                    prospectusPage);
            redirect.addFlashAttribute("adminNotice", "Module created.");
        } catch (IllegalArgumentException exception) {
            redirect.addFlashAttribute("adminError", exception.getMessage());
        }
        return "redirect:/admin/modules";
    }

    @PostMapping("/{courseId}/edit")
    String saveModule(
            @PathVariable long courseId,
            @RequestParam String title,
            @RequestParam String description,
            @RequestParam String programme,
            @RequestParam Integer ntaLevel,
            @RequestParam Integer semester,
            @RequestParam(required = false) String academicYear,
            @RequestParam(required = false) String moduleCode,
            @RequestParam(required = false) Integer credits,
            @RequestParam(required = false) Integer prospectusPage,
            Principal principal,
            RedirectAttributes redirect) {
        Admin admin = requireAdmin(principal);
        try {
            validateModuleCatalogue(programme, semester, academicYear);
            courses.updateCurriculumModule(
                    admin,
                    courseId,
                    title,
                    description,
                    programme,
                    ntaLevel,
                    semester,
                    academicYear,
                    moduleCode,
                    credits,
                    prospectusPage);
            redirect.addFlashAttribute("adminNotice", "Module details saved.");
        } catch (IllegalArgumentException exception) {
            redirect.addFlashAttribute("adminError", exception.getMessage());
        }
        return "redirect:/admin/modules/" + courseId;
    }

    @PostMapping("/{courseId}/archive")
    String archiveModule(@PathVariable long courseId, Principal principal) {
        courses.setCourseArchived(requireAdmin(principal), courseId, true);
        return "redirect:/admin/modules";
    }

    @PostMapping("/{courseId}/restore")
    String restoreModule(@PathVariable long courseId, Principal principal) {
        courses.setCourseArchived(requireAdmin(principal), courseId, false);
        return "redirect:/admin/modules";
    }

    private void validateModuleCatalogue(String programme, int semester, String academicYear) {
        if (!academicCatalogue.hasActiveProgramme(programme))
            throw new IllegalArgumentException("Choose an active programme");
        if (academicYear != null && !academicYear.isBlank()) {
            if (!academicCatalogue.hasActiveAcademicYear(academicYear))
                throw new IllegalArgumentException("Choose an active academic year");
            if (!academicCatalogue.hasActiveSemester(academicYear, semester))
                throw new IllegalArgumentException(
                        "Choose a semester available in this academic year");
        }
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
