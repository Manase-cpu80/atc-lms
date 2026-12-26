package tz.ac.atc.lms.user;

import java.util.Locale;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService implements UserDetailsService {
    private final UserRepository users;
    private final PasswordEncoder encoder;

    public UserService(UserRepository users, PasswordEncoder encoder) {
        this.users = users;
        this.encoder = encoder;
    }

    /** Public registration only ever creates students. Returns false if the email is taken. */
    @Transactional
    public boolean registerStudent(RegistrationForm form) {
        String email = normalise(form.email());
        if (users.existsByEmail(email)) return false;
        users.save(new Student(form.name().strip(), email, encoder.encode(form.password())));
        return true;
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

    public User findByEmail(String email) {
        return users.findByEmail(normalise(email))
                .orElseThrow(() -> new UsernameNotFoundException("Unknown account"));
    }

    @Override
    public UserDetails loadUserByUsername(String email) {
        User user = findByEmail(email);
        return org.springframework.security.core.userdetails.User.withUsername(user.getEmail())
                .password(user.getPasswordHash())
                .roles(user.role())
                .build();
    }

    private static String normalise(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }
}
