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
