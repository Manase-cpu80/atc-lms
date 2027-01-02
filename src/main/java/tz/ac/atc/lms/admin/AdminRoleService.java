package tz.ac.atc.lms.admin;

import java.security.SecureRandom;
import java.util.Base64;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tz.ac.atc.lms.user.Admin;
import tz.ac.atc.lms.user.HeadOfDepartment;
import tz.ac.atc.lms.user.User;
import tz.ac.atc.lms.user.UserRepository;

@Service
public class AdminRoleService {
    private final UserRepository users;
    private final AcademicCatalogueService catalogue;
    private final AdminAccountService accounts;
    private final PasswordEncoder passwordEncoder;
    private final SecureRandom random = new SecureRandom();

    public AdminRoleService(
            UserRepository users,
            AcademicCatalogueService catalogue,
            AdminAccountService accounts,
            PasswordEncoder passwordEncoder) {
        this.users = users;
        this.catalogue = catalogue;
        this.accounts = accounts;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public AdminAccountService.IssuedResetLink createHeadOfDepartment(
            long actorId, String name, String email, String department) {
        requireAdmin(actorId);
        String cleanName = required(name, "Name");
        String cleanEmail = required(email, "Email").toLowerCase(java.util.Locale.ROOT);
        String cleanDepartment = required(department, "Department");
        if (!catalogue.hasActiveDepartment(cleanDepartment))
            throw new IllegalArgumentException("Choose an active department");
        if (users.existsByEmail(cleanEmail))
            throw new IllegalArgumentException("An account with that email already exists");
        byte[] randomPassword = new byte[48];
        random.nextBytes(randomPassword);
        String initialPassword =
                Base64.getUrlEncoder().withoutPadding().encodeToString(randomPassword);
        HeadOfDepartment head =
                users.save(
                        new HeadOfDepartment(
                                cleanName,
                                cleanEmail,
                                passwordEncoder.encode(initialPassword),
                                cleanDepartment));
        return accounts.issueResetLink(actorId, head.getId());
    }

    private void requireAdmin(long actorId) {
        User actor = users.findById(actorId).orElseThrow();
        if (!(actor instanceof Admin) || !actor.isEnabled())
            throw new AccessDeniedException("Administrator access is required");
    }

    private static String required(String value, String label) {
        if (value == null || value.isBlank())
            throw new IllegalArgumentException(label + " is required");
        String clean = value.strip();
        if (clean.length() > 150) throw new IllegalArgumentException(label + " is too long");
        return clean;
    }
}
