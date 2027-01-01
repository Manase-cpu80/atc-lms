package tz.ac.atc.lms.admin;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tz.ac.atc.lms.user.Admin;
import tz.ac.atc.lms.user.Instructor;
import tz.ac.atc.lms.user.PendingUser;
import tz.ac.atc.lms.user.Student;
import tz.ac.atc.lms.user.User;
import tz.ac.atc.lms.user.UserRepository;

@Service
public class AdminUserDirectoryService {
    private final UserRepository users;

    public AdminUserDirectoryService(UserRepository users) {
        this.users = users;
    }

    @Transactional(readOnly = true)
    public Page<UserRow> search(
            String search, String role, String status, int page, int size, long currentAdminId) {
        String normalizedSearch = blankToNull(search);
        String normalizedRole = allowed(role, "STUDENT", "INSTRUCTOR", "ADMIN", "PENDING");
        String normalizedStatus = allowed(status, "PENDING", "APPROVED", "ENABLED", "DISABLED");
        Page<User> result =
                users.findAll(
                        specification(normalizedSearch, normalizedRole, normalizedStatus),
                        PageRequest.of(
                                Math.max(page, 0),
                                Math.min(Math.max(size, 1), 50),
                                Sort.by(Sort.Direction.DESC, "id")));
        return result.map(user -> row(user, currentAdminId));
    }

    @Transactional(readOnly = true)
    public UserDetails details(long id, long currentAdminId) {
        User user = users.findById(id).orElseThrow();
        String registrationNumber =
                user instanceof Student student ? student.getRegistrationNumber() : null;
        String programme = user instanceof Student student ? student.getProgramme() : null;
        String ntaLevel = user instanceof Student student ? student.getNtaLevel() : null;
        Integer year = user instanceof Student student ? student.getYearOfStudy() : null;
        String staffNumber =
                user instanceof Instructor instructor ? instructor.getStaffNumber() : null;
        String department =
                user instanceof Instructor instructor
                        ? instructor.getDepartment()
                        : user instanceof Student student ? student.getDepartment() : null;
        String title = user instanceof Instructor instructor ? instructor.getTitle() : null;
        String phone =
                user instanceof Instructor instructor
                        ? instructor.getPhone()
                        : user instanceof Student student ? student.getPhone() : null;
        return new UserDetails(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.role(),
                status(user),
                user.isEnabled(),
                registrationNumber,
                staffNumber,
                department,
                programme,
                ntaLevel,
                year,
                title,
                phone,
                user.getId() == currentAdminId);
    }

    @Transactional
    public void setEnabled(long actorId, long userId, boolean enabled) {
        if (actorId == userId && !enabled)
            throw new org.springframework.security.access.AccessDeniedException(
                    "You cannot disable your own admin account");
        User user = users.findById(userId).orElseThrow();
        user.setEnabled(enabled);
    }

    private static Specification<User> specification(String search, String role, String status) {
        return (root, query, builder) -> {
            List<jakarta.persistence.criteria.Predicate> predicates = new ArrayList<>();
            if (search != null) {
                String pattern = "%" + search.toLowerCase(Locale.ROOT) + "%";
                predicates.add(
                        builder.or(
                                builder.like(builder.lower(root.get("name")), pattern),
                                builder.like(builder.lower(root.get("email")), pattern)));
            }
            if (role != null) predicates.add(rolePredicate(root, builder, role));
            if (status != null) predicates.add(statusPredicate(root, builder, status));
            return builder.and(predicates.toArray(jakarta.persistence.criteria.Predicate[]::new));
        };
    }

    private static jakarta.persistence.criteria.Predicate rolePredicate(
            jakarta.persistence.criteria.Root<User> root,
            jakarta.persistence.criteria.CriteriaBuilder builder,
            String role) {
        return builder.equal(
                root.type(),
                switch (role) {
                    case "STUDENT" -> Student.class;
                    case "INSTRUCTOR" -> Instructor.class;
                    case "ADMIN" -> Admin.class;
                    default -> PendingUser.class;
                });
    }

    private static jakarta.persistence.criteria.Predicate statusPredicate(
            jakarta.persistence.criteria.Root<User> root,
            jakarta.persistence.criteria.CriteriaBuilder builder,
            String status) {
        var enabled = root.<Boolean>get("enabled");
        return switch (status) {
            case "PENDING" ->
                    builder.or(
                            builder.equal(root.type(), PendingUser.class),
                            builder.and(
                                    builder.equal(root.type(), Instructor.class),
                                    builder.isFalse(
                                            builder.treat(root, Instructor.class)
                                                    .get("approved"))));
            case "APPROVED" ->
                    builder.and(
                            builder.equal(root.type(), Instructor.class),
                            builder.isTrue(builder.treat(root, Instructor.class).get("approved")));
            case "DISABLED" -> builder.isFalse(enabled);
            default -> builder.or(builder.isTrue(enabled), builder.isNull(enabled));
        };
    }

    private static UserRow row(User user, long currentAdminId) {
        return new UserRow(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.role(),
                status(user),
                user.isEnabled(),
                user.getId() == currentAdminId);
    }

    private static String status(User user) {
        if (!user.isEnabled()) return "Disabled";
        if (user instanceof PendingUser
                || (user instanceof Instructor instructor && !instructor.isApproved()))
            return "Pending";
        if (user instanceof Instructor) return "Approved";
        return user.isEnabled() ? "Enabled" : "Disabled";
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private static String allowed(String value, String... values) {
        String normalized = blankToNull(value);
        if (normalized == null) return null;
        String upper = normalized.toUpperCase(Locale.ROOT);
        return java.util.Arrays.asList(values).contains(upper) ? upper : null;
    }

    public record UserRow(
            Long id,
            String name,
            String email,
            String role,
            String status,
            boolean enabled,
            boolean currentAdmin) {}

    public record UserDetails(
            Long id,
            String name,
            String email,
            String role,
            String status,
            boolean enabled,
            String registrationNumber,
            String staffNumber,
            String department,
            String programme,
            String ntaLevel,
            Integer yearOfStudy,
            String title,
            String phone,
            boolean currentAdmin) {}
}
