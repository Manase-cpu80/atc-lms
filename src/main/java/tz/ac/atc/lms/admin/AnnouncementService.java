package tz.ac.atc.lms.admin;

import java.time.Instant;
import java.util.List;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tz.ac.atc.lms.course.Course;
import tz.ac.atc.lms.course.CourseRepository;
import tz.ac.atc.lms.user.Admin;
import tz.ac.atc.lms.user.Instructor;
import tz.ac.atc.lms.user.Student;
import tz.ac.atc.lms.user.User;
import tz.ac.atc.lms.user.UserRepository;

@Service
public class AnnouncementService {
    private final AnnouncementRepository announcements;
    private final CourseRepository courses;
    private final UserRepository users;

    public AnnouncementService(
            AnnouncementRepository announcements, CourseRepository courses, UserRepository users) {
        this.announcements = announcements;
        this.courses = courses;
        this.users = users;
    }

    @Transactional
    public Announcement create(long actorId, String title, String body, Long courseId) {
        User actor = users.findById(actorId).orElseThrow();
        if (!(actor instanceof Admin admin && admin.isEnabled())
                && !(actor instanceof Instructor instructor
                        && instructor.isApproved()
                        && actor.isEnabled()))
            throw new AccessDeniedException(
                    "Only an administrator or approved lecturer may post announcements");
        Course course = courseId == null ? null : courses.findById(courseId).orElseThrow();
        if (actor instanceof Instructor instructor
                && (course == null
                        || course.getInstructor() == null
                        || !course.getInstructor().getId().equals(instructor.getId())))
            throw new AccessDeniedException("Lecturers can post only to their assigned modules");
        return announcements.saveAndFlush(
                new Announcement(
                        required(title, 150, "Title"),
                        required(body, 4000, "Announcement"),
                        actor,
                        course,
                        Instant.now()));
    }

    @Transactional(readOnly = true)
    public List<Announcement> visibleTo(User user) {
        if (user instanceof Admin) return announcements.findAllByOrderByCreatedAtDesc();
        if (user instanceof Instructor instructor && instructor.isApproved()) {
            java.util.ArrayList<Announcement> visible =
                    new java.util.ArrayList<>(
                            announcements.findAllByCourseIsNullOrderByCreatedAtDesc());
            visible.addAll(announcements.findForInstructor(instructor.getId()));
            visible.sort(java.util.Comparator.comparing(Announcement::getCreatedAt).reversed());
            return List.copyOf(visible);
        }
        if (user instanceof Student)
            return announcements.findAllByCourseIsNullOrderByCreatedAtDesc();
        throw new AccessDeniedException(
                "A student, approved lecturer or administrator account is required");
    }

    private static String required(String value, int max, String label) {
        String clean = value == null ? "" : value.strip();
        if (clean.isBlank() || clean.length() > max)
            throw new IllegalArgumentException(label + " is required (max " + max + " characters)");
        return clean;
    }
}
