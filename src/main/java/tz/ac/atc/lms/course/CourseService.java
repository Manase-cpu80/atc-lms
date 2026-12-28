package tz.ac.atc.lms.course;

import java.util.List;
import java.util.Optional;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tz.ac.atc.lms.user.Instructor;

/** Manages courses, modules, lessons, and publishing with instructor ownership enforcement. */
@Service
public class CourseService {
    private final CourseRepository courses;

    public CourseService(CourseRepository courses) {
        this.courses = courses;
    }

    /** Creates a new unpublished course owned by the given instructor. */
    @Transactional
    public Course createCourse(Instructor instructor, String title, String description) {
        return courses.save(new Course(title, description, instructor));
    }

    /** Appends a module to an existing course owned by the actor. */
    @Transactional
    public CourseModule addModule(Long courseId, Instructor actor, String moduleTitle) {
        Course course = requireOwnedCourse(courseId, actor);
        CourseModule module = course.addModule(moduleTitle);
        courses.flush();
        return module;
    }

    /** Appends a reading lesson (with empty video URL) to a module in an owned course. */
    @Transactional
    public Lesson addReadingLesson(
            Long courseId, Long moduleId, Instructor actor, String lessonTitle, String content) {
        Course course = requireOwnedCourse(courseId, actor);
        CourseModule module = findModule(course, moduleId);
        Lesson lesson = module.addReadingLesson(lessonTitle, content);
        courses.flush();
        return lesson;
    }

    /** Appends a video lesson (with empty reading content) to a module in an owned course. */
    @Transactional
    public Lesson addVideoLesson(
            Long courseId, Long moduleId, Instructor actor, String lessonTitle, String videoUrl) {
        Course course = requireOwnedCourse(courseId, actor);
        CourseModule module = findModule(course, moduleId);
        Lesson lesson = module.addVideoLesson(lessonTitle, videoUrl);
        courses.flush();
        return lesson;
    }

    /** Publishes an existing course owned by the actor. */
    @Transactional
    public Course publishCourse(Long courseId, Instructor actor) {
        Course course = requireOwnedCourse(courseId, actor);
        course.publish();
        return courses.save(course);
    }

    @Transactional(readOnly = true)
    public Optional<Course> findByTitle(String title) {
        return courses.findByTitle(title);
    }

    @Transactional(readOnly = true)
    public List<Course> findPublished() {
        return courses.findByPublishedTrue();
    }

    private Course requireOwnedCourse(Long courseId, Instructor actor) {
        Course course =
                courses.findById(courseId)
                        .orElseThrow(
                                () ->
                                        new IllegalArgumentException(
                                                "Course not found: " + courseId));
        if (actor == null
                || actor.getId() == null
                || !course.getInstructor().getId().equals(actor.getId())) {
            throw new AccessDeniedException("Only the course owner can modify this course");
        }
        return course;
    }

    private static CourseModule findModule(Course course, Long moduleId) {
        return course.getModules().stream()
                .filter(m -> m.getId().equals(moduleId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Module not found: " + moduleId));
    }
}
