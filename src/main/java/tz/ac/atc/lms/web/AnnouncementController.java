package tz.ac.atc.lms.web;

import java.security.Principal;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import tz.ac.atc.lms.admin.AnnouncementService;
import tz.ac.atc.lms.course.CourseService;
import tz.ac.atc.lms.user.Admin;
import tz.ac.atc.lms.user.Instructor;
import tz.ac.atc.lms.user.User;
import tz.ac.atc.lms.user.UserService;

@Controller
public class AnnouncementController {
    private final AnnouncementService announcements;
    private final CourseService courses;
    private final UserService users;

    public AnnouncementController(
            AnnouncementService announcements, CourseService courses, UserService users) {
        this.announcements = announcements;
        this.courses = courses;
        this.users = users;
    }

    @GetMapping("/announcements")
    String list(Principal principal, Model model) {
        User user = users.findByEmail(principal.getName());
        model.addAttribute("user", user);
        model.addAttribute("announcements", announcements.visibleTo(user));
        if (user instanceof Admin) model.addAttribute("authorModules", courses.allModules());
        else if (user instanceof Instructor instructor)
            model.addAttribute("authorModules", courses.assignedModules(instructor));
        else model.addAttribute("authorModules", java.util.List.of());
        return "announcements";
    }

    @PostMapping("/announcements")
    String create(
            @RequestParam String title,
            @RequestParam String body,
            @RequestParam(defaultValue = "EVERYONE") String audience,
            @RequestParam(required = false) Long courseId,
            Principal principal,
            RedirectAttributes redirect) {
        User actor = users.findByEmail(principal.getName());
        if (!(actor instanceof Admin || actor instanceof Instructor))
            throw new AccessDeniedException(
                    "Only administrators and lecturers may post announcements");
        try {
            if (!"EVERYONE".equals(audience) && !"MODULE".equals(audience))
                throw new IllegalArgumentException("Choose everyone or a module");
            Long targetCourse = "MODULE".equals(audience) ? courseId : null;
            if (actor instanceof Instructor && targetCourse == null)
                throw new AccessDeniedException(
                        "Lecturers can post only to their assigned modules");
            announcements.create(actor.getId(), title, body, targetCourse);
            redirect.addFlashAttribute("notice", "Announcement posted.");
        } catch (IllegalArgumentException exception) {
            redirect.addFlashAttribute("error", exception.getMessage());
        }
        return "redirect:/announcements";
    }
}
