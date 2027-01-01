package tz.ac.atc.lms.user;

import java.util.Locale;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tz.ac.atc.lms.admin.AcademicCatalogueService;

@Service
public class UserService implements UserDetailsService {
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final OnboardingCatalogue catalogue;
    private final AcademicCatalogueService academicCatalogue;

    public UserService(
            UserRepository users,
            PasswordEncoder encoder,
            OnboardingCatalogue catalogue,
            AcademicCatalogueService academicCatalogue) {
        this.users = users;
        this.encoder = encoder;
        this.catalogue = catalogue;
        this.academicCatalogue = academicCatalogue;
    }

    /** Public registration creates an account without granting an application role. */
    @Transactional
    public boolean registerStudent(RegistrationForm form) {
        String email = normalise(form.email());
        if (users.existsByEmail(email)) return false;
        users.save(new PendingUser(form.name().strip(), email, encoder.encode(form.password())));
        return true;
    }

    @Transactional
    public void completeOnboarding(String email, OnboardingForm form) {
        User user = findByEmail(email);
        if (!(user instanceof PendingUser))
            throw new IllegalStateException("Onboarding is unavailable");
        String role = form.role().strip().toUpperCase(Locale.ROOT);
        User replacement;
        if (role.equals("STUDENT")) {
            if (form.registrationNumber() == null
                    || form.registrationNumber().isBlank()
                    || form.programme() == null
                    || form.programme().isBlank()
                    || form.ntaLevel() == null
                    || form.ntaLevel().isBlank())
                throw new IllegalArgumentException("Complete all student fields");
            OnboardingCatalogue.Programme programme =
                    academicCatalogue.findActiveProgramme(form.department(), form.programme());
            if (programme == null)
                throw new IllegalArgumentException("Choose a programme in the selected department");
            if (!catalogue.containsNtaLevel(programme.award(), form.ntaLevel()))
                throw new IllegalArgumentException("Choose an NTA level for the programme award");
            String number = form.registrationNumber().strip();
            if (users.existsStudentNumber(number))
                throw new IllegalArgumentException("Registration number already exists");
            replacement =
                    new Student(
                            user.getName(),
                            user.getEmail(),
                            user.getPasswordHash(),
                            number,
                            form.department(),
                            programme.name(),
                            form.ntaLevel(),
                            catalogue.yearOfStudy(form.ntaLevel()),
                            form.phone().strip());
        } else if (role.equals("LECTURER")) {
            if (form.staffNumber() == null
                    || form.staffNumber().isBlank()
                    || form.title() == null
                    || form.title().isBlank())
                throw new IllegalArgumentException("Complete all lecturer fields");
            if (!academicCatalogue.hasActiveDepartment(form.department()))
                throw new IllegalArgumentException("Choose a valid department");
            if (!catalogue.containsTitle(form.title()))
                throw new IllegalArgumentException("Choose a valid lecturer title");
            String number = form.staffNumber().strip();
            if (users.existsInstructorNumber(number))
                throw new IllegalArgumentException("Staff number already exists");
            replacement =
                    new Instructor(
                            user.getName(),
                            user.getEmail(),
                            user.getPasswordHash(),
                            number,
                            form.department(),
                            form.title(),
                            form.phone().strip(),
                            false);
        } else {
            throw new IllegalArgumentException("Choose Student or Lecturer");
        }
        replacement.setEnabled(user.isEnabled());
        users.delete(user);
        users.flush();
        users.save(replacement);
    }

    @Transactional
    public void approveLecturer(long id, boolean approve) {
        Instructor instructor =
                users.findById(id)
                        .filter(Instructor.class::isInstance)
                        .map(Instructor.class::cast)
                        .orElseThrow();
        if (instructor.isApproved())
            throw new org.springframework.security.access.AccessDeniedException(
                    "Only pending lecturer applications can be reviewed");
        if (approve) instructor.approve();
        else users.delete(instructor);
    }

    @Transactional(readOnly = true)
    public java.util.List<Instructor> pendingLecturers() {
        return users.findAllByApprovedFalse();
    }

    @Transactional(readOnly = true)
    public long pendingLecturerCount() {
        return users.countPendingLecturers();
    }

    @Transactional(readOnly = true)
    public java.util.List<Instructor> approvedLecturers() {
        return users.findAllByApprovedTrueOrderByNameAsc();
    }

    @Transactional(readOnly = true)
    public Instructor approvedLecturer(long id) {
        return users.findApprovedInstructorById(id)
                .orElseThrow(() -> new IllegalArgumentException("Approved lecturer not found"));
    }

    /**
     * Finds an existing instructor by email or creates one with the given credentials.
     *
     * @throws IllegalStateException if the email belongs to a non-instructor account
     */
    @Transactional
    public Instructor ensureInstructor(String name, String email, String rawPassword) {
        String normalised = normalise(email);
        return users.findByEmail(normalised)
                .map(
                        existing -> {
                            if (existing instanceof Instructor instructor) {
                                return instructor;
                            }
                            throw new IllegalStateException(
                                    "Account " + normalised + " is not an instructor");
                        })
                .orElseGet(
                        () ->
                                users.save(
                                        new Instructor(
                                                name.strip(),
                                                normalised,
                                                encoder.encode(rawPassword))));
    }

    /** Creates a marked demo lecturer, refusing to repurpose any existing account. */
    @Transactional
    public Instructor ensureDemoInstructor(
            String name,
            String email,
            String rawPassword,
            String staffNumber,
            String department,
            String title) {
        String normalised = normalise(email);
        return users.findByEmail(normalised)
                .map(
                        existing -> {
                            if (existing instanceof Instructor instructor
                                    && instructor.isDemoAccount()) return instructor;
                            throw new IllegalStateException(
                                    "Refusing to replace an existing non-demo account");
                        })
                .orElseGet(
                        () ->
                                users.save(
                                        new Instructor(
                                                name.strip(),
                                                normalised,
                                                encoder.encode(rawPassword),
                                                staffNumber,
                                                department,
                                                title,
                                                null,
                                                true,
                                                true)));
    }

    public User findByEmail(String email) {
        return users.findByEmail(normalise(email))
                .orElseThrow(() -> new UsernameNotFoundException("Unknown account"));
    }

    @Override
    public UserDetails loadUserByUsername(String email) {
        User user = findByEmail(email);
        String securityRole =
                user instanceof Instructor instructor && !instructor.isApproved()
                        ? "PENDING"
                        : user.role();
        return org.springframework.security.core.userdetails.User.withUsername(user.getEmail())
                .password(user.getPasswordHash())
                .roles(securityRole)
                .disabled(!user.isEnabled())
                .build();
    }

    private static String normalise(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }
}
