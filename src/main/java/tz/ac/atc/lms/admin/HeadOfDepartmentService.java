package tz.ac.atc.lms.admin;

import java.util.List;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tz.ac.atc.lms.course.CourseRepository;
import tz.ac.atc.lms.user.HeadOfDepartment;
import tz.ac.atc.lms.user.User;
import tz.ac.atc.lms.user.UserRepository;

@Service
public class HeadOfDepartmentService {
    private final UserRepository users;
    private final CourseRepository courses;

    public HeadOfDepartmentService(UserRepository users, CourseRepository courses) {
        this.users = users;
        this.courses = courses;
    }

    @Transactional(readOnly = true)
    public List<DepartmentModule> modules(long actorId) {
        HeadOfDepartment head = requireHead(actorId);
        return courses.findAllByProgrammeDepartment(head.getDepartment()).stream()
                .map(
                        course ->
                                new DepartmentModule(
                                        course.getId(),
                                        course.getTitle(),
                                        course.getProgramme(),
                                        course.getNtaLevel(),
                                        course.getSemester(),
                                        course.getInstructor() == null
                                                ? null
                                                : course.getInstructor().getName(),
                                        course.isPublished()))
                .toList();
    }

    @Transactional(readOnly = true)
    public HeadOfDepartment requireHead(long actorId) {
        User user = users.findById(actorId).orElseThrow();
        if (!(user instanceof HeadOfDepartment head) || !head.isEnabled())
            throw new AccessDeniedException("Head of department access is required");
        return head;
    }

    public record DepartmentModule(
            Long id,
            String title,
            String programme,
            Integer ntaLevel,
            Integer semester,
            String lecturer,
            boolean published) {}
}
