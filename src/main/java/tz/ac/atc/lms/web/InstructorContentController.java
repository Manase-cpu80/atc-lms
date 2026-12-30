package tz.ac.atc.lms.web;

import java.security.Principal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import tz.ac.atc.lms.course.Course;
import tz.ac.atc.lms.course.CourseService;
import tz.ac.atc.lms.course.LessonType;
import tz.ac.atc.lms.user.Instructor;
import tz.ac.atc.lms.user.User;
import tz.ac.atc.lms.user.UserService;

@Controller
@RequestMapping("/instructor/modules")
public class InstructorContentController {
    private final CourseService courses;
    private final UserService users;

    public InstructorContentController(CourseService courses, UserService users) {
        this.courses = courses;
        this.users = users;
    }

    @GetMapping
    String assignedModules(Principal principal, Model model) {
        Instructor instructor = requireInstructor(principal);
        model.addAttribute("user", instructor);
        model.addAttribute("modules", courses.assignedModules(instructor));
        return "instructor-modules";
    }

    @GetMapping("/{courseId}")
    String editModule(@PathVariable long courseId, Principal principal, Model model) {
        Instructor instructor = requireInstructor(principal);
        Course course = courses.requireOwnedCourse(courseId, instructor);
        model.addAttribute("user", instructor);
        model.addAttribute("course", course);
        model.addAttribute("lessonTypes", LessonType.values());
        return "instructor-module";
    }

    @PostMapping("/{courseId}/sections")
    String addSection(
            @PathVariable long courseId, @RequestParam String title, Principal principal) {
        Instructor instructor = requireInstructor(principal);
        courses.addModule(courseId, instructor, title);
        return redirectToModule(courseId);
    }

    @PostMapping("/{courseId}/sections/{sectionId}/edit")
    String editSection(
            @PathVariable long courseId,
            @PathVariable long sectionId,
            @RequestParam String title,
            Principal principal) {
        courses.renameModule(courseId, sectionId, requireInstructor(principal), title);
        return redirectToModule(courseId);
    }

    @PostMapping("/{courseId}/sections/{sectionId}/delete")
    String deleteSection(
            @PathVariable long courseId, @PathVariable long sectionId, Principal principal) {
        courses.deleteModule(courseId, sectionId, requireInstructor(principal));
        return redirectToModule(courseId);
    }

    @PostMapping("/{courseId}/publish")
    String publishModule(@PathVariable long courseId, Principal principal) {
        courses.setModulePublished(courseId, requireInstructor(principal), true);
        return redirectToModule(courseId);
    }

    @PostMapping("/{courseId}/unpublish")
    String unpublishModule(@PathVariable long courseId, Principal principal) {
        courses.setModulePublished(courseId, requireInstructor(principal), false);
        return redirectToModule(courseId);
    }

    @PostMapping("/{courseId}/sections/{sectionId}/lessons")
    String addLesson(
            @PathVariable long courseId,
            @PathVariable long sectionId,
            @RequestParam LessonType type,
            @RequestParam String title,
            @RequestParam(required = false) String content,
            @RequestParam(required = false) String videoUrl,
            @RequestParam(required = false) MultipartFile file,
            Principal principal) {
        Instructor instructor = requireInstructor(principal);
        switch (type) {
            case READING ->
                    courses.addReadingLesson(
                            courseId, sectionId, instructor, title, content == null ? "" : content);
            case VIDEO -> courses.addVideoLesson(courseId, sectionId, instructor, title, videoUrl);
            case PDF_NOTE -> courses.addPdfLesson(courseId, sectionId, instructor, title, file);
        }
        return redirectToModule(courseId);
    }

    @PostMapping("/{courseId}/sections/{sectionId}/lessons/{lessonId}/edit")
    String editLesson(
            @PathVariable long courseId,
            @PathVariable long sectionId,
            @PathVariable long lessonId,
            @RequestParam LessonType type,
            @RequestParam String title,
            @RequestParam(required = false) String content,
            @RequestParam(required = false) String videoUrl,
            @RequestParam(required = false) MultipartFile file,
            Principal principal) {
        courses.editLesson(
                courseId,
                sectionId,
                lessonId,
                requireInstructor(principal),
                type,
                title,
                content,
                videoUrl,
                file);
        return redirectToModule(courseId);
    }

    @PostMapping("/{courseId}/sections/{sectionId}/lessons/{lessonId}/delete")
    String deleteLesson(
            @PathVariable long courseId,
            @PathVariable long sectionId,
            @PathVariable long lessonId,
            Principal principal) {
        courses.deleteLesson(courseId, sectionId, lessonId, requireInstructor(principal));
        return redirectToModule(courseId);
    }

    @PostMapping("/{courseId}/sections/{sectionId}/lessons/{lessonId}/publish")
    String publishLesson(
            @PathVariable long courseId,
            @PathVariable long sectionId,
            @PathVariable long lessonId,
            Principal principal) {
        courses.setLessonPublished(
                courseId, sectionId, lessonId, requireInstructor(principal), true);
        return redirectToModule(courseId);
    }

    @PostMapping("/{courseId}/sections/{sectionId}/lessons/{lessonId}/unpublish")
    String unpublishLesson(
            @PathVariable long courseId,
            @PathVariable long sectionId,
            @PathVariable long lessonId,
            Principal principal) {
        courses.setLessonPublished(
                courseId, sectionId, lessonId, requireInstructor(principal), false);
        return redirectToModule(courseId);
    }

    private Instructor requireInstructor(Principal principal) {
        User user = users.findByEmail(principal.getName());
        if (!(user instanceof Instructor instructor) || !instructor.isApproved())
            throw new org.springframework.security.access.AccessDeniedException(
                    "An approved instructor account is required");
        return instructor;
    }

    private static String redirectToModule(long courseId) {
        return "redirect:/instructor/modules/" + courseId;
    }
}
