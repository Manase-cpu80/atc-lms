package tz.ac.atc.lms.admin;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tz.ac.atc.lms.user.Admin;
import tz.ac.atc.lms.user.Instructor;
import tz.ac.atc.lms.user.OnboardingCatalogue;
import tz.ac.atc.lms.user.Student;
import tz.ac.atc.lms.user.User;
import tz.ac.atc.lms.user.UserRepository;

@Service
public class AdminAccountService {
    public static final Duration RESET_LINK_LIFETIME = Duration.ofMinutes(30);
    private static final int MAX_PASSWORD_BYTES = 72;
    private final UserRepository users;
    private final PasswordResetTokenRepository resetTokens;
    private final PasswordEncoder passwordEncoder;
    private final OnboardingCatalogue catalogue;
    private final AcademicCatalogueService academicCatalogue;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    @Autowired
    public AdminAccountService(
            UserRepository users,
            PasswordResetTokenRepository resetTokens,
            PasswordEncoder passwordEncoder,
            OnboardingCatalogue catalogue,
            AcademicCatalogueService academicCatalogue) {
        this(users, resetTokens, passwordEncoder, catalogue, academicCatalogue, Clock.systemUTC());
    }

    AdminAccountService(
            UserRepository users,
            PasswordResetTokenRepository resetTokens,
            PasswordEncoder passwordEncoder,
            OnboardingCatalogue catalogue,
            AcademicCatalogueService academicCatalogue,
            Clock clock) {
        this.users = users;
        this.resetTokens = resetTokens;
        this.passwordEncoder = passwordEncoder;
        this.catalogue = catalogue;
        this.academicCatalogue = academicCatalogue;
        this.clock = clock;
    }

    @Transactional
    public void updateProfile(long actorId, long userId, AdminUserEditForm form) {
        requireAdmin(actorId);
        User target = users.findById(userId).orElseThrow();
        String name = required(form.name(), "Name", 100);
        target.updateName(name);
        if (target instanceof Student student) {
            String registrationNumber = optional(form.registrationNumber(), 100);
            if (registrationNumber != null
                    && users.existsStudentNumberForOtherUser(registrationNumber, userId))
                throw new IllegalArgumentException("Registration number already exists");
            String phone = optional(form.phone(), 50);
            student.updateAdminProfile(
                    registrationNumber == null
                            ? student.getRegistrationNumber()
                            : registrationNumber,
                    phone == null ? student.getPhone() : phone);
        } else if (target instanceof Instructor instructor) {
            String staffNumber = optional(form.staffNumber(), 100);
            if (staffNumber != null
                    && users.existsInstructorNumberForOtherUser(staffNumber, userId))
                throw new IllegalArgumentException("Staff number already exists");
            String department = optional(form.department(), 150);
            if (department != null && !academicCatalogue.hasActiveDepartment(department))
                throw new IllegalArgumentException("Choose a valid department");
            String title = optional(form.title(), 150);
            if (title != null && !catalogue.containsTitle(title))
                throw new IllegalArgumentException("Choose a valid lecturer title");
            String phone = optional(form.phone(), 50);
            instructor.updateAdminProfile(
                    staffNumber == null ? instructor.getStaffNumber() : staffNumber,
                    department == null ? instructor.getDepartment() : department,
                    title == null ? instructor.getTitle() : title,
                    phone == null ? instructor.getPhone() : phone);
        }
    }

    @Transactional
    public IssuedResetLink issueResetLink(long actorId, long userId) {
        requireAdmin(actorId);
        User target = users.findById(userId).orElseThrow();
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        Instant now = clock.instant();
        resetTokens.findUnusedByUserId(userId).forEach(existing -> existing.consumeAt(now));
        resetTokens.save(
                new PasswordResetToken(target, hashToken(token), now.plus(RESET_LINK_LIFETIME)));
        return new IssuedResetLink(token, now.plus(RESET_LINK_LIFETIME));
    }

    @Transactional(readOnly = true)
    public boolean isResetLinkUsable(String token) {
        if (token == null || token.isBlank()) return false;
        return resetTokens
                .findByTokenHash(hashToken(token))
                .filter(reset -> reset.isUsableAt(clock.instant()))
                .isPresent();
    }

    @Transactional
    public boolean completePasswordReset(String token, String password, String confirmation) {
        if (token == null || token.isBlank()) return false;
        if (password == null || password.getBytes(StandardCharsets.UTF_8).length < 8)
            throw new IllegalArgumentException("Use a password with at least 8 characters");
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES)
            throw new IllegalArgumentException("Password is too long");
        if (!password.equals(confirmation))
            throw new IllegalArgumentException("Passwords do not match");
        Instant now = clock.instant();
        PasswordResetToken reset = resetTokens.lockByTokenHash(hashToken(token)).orElse(null);
        if (reset == null || !reset.isUsableAt(now)) return false;
        User target = reset.getUser();
        target.replacePasswordHash(passwordEncoder.encode(password));
        reset.consumeAt(now);
        return true;
    }

    @Transactional
    public void setEnabled(long actorId, long userId, boolean enabled) {
        requireAdmin(actorId);
        User target = users.findById(userId).orElseThrow();
        if (target instanceof Admin && !enabled && target.isEnabled()) {
            if (actorId == userId)
                throw new AccessDeniedException("You cannot disable your own admin account");
            if (users.countEnabledAdmins() <= 1)
                throw new AccessDeniedException(
                        "The last enabled admin account cannot be disabled");
        }
        target.setEnabled(enabled);
    }

    private Admin requireAdmin(long actorId) {
        User actor = users.findById(actorId).orElseThrow();
        if (!(actor instanceof Admin admin) || !admin.isEnabled())
            throw new AccessDeniedException("Administrator access is required");
        return admin;
    }

    private static String required(String value, String label, int maxLength) {
        String result = optional(value, maxLength);
        if (result == null) throw new IllegalArgumentException(label + " is required");
        return result;
    }

    private static String optional(String value, int maxLength) {
        if (value == null || value.isBlank()) return null;
        String result = value.strip();
        if (result.length() > maxLength)
            throw new IllegalArgumentException(
                    "Value must be " + maxLength + " characters or fewer");
        return result;
    }

    private static String hashToken(String token) {
        try {
            byte[] hash =
                    MessageDigest.getInstance("SHA-256")
                            .digest(token.getBytes(StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    public record IssuedResetLink(String token, Instant expiresAt) {}
}
