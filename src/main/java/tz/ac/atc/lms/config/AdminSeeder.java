package tz.ac.atc.lms.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import tz.ac.atc.lms.user.*;

/** Creates the first administrator from ADMIN_EMAIL and ADMIN_PASSWORD, if both are set. */
@Component
class AdminSeeder implements CommandLineRunner {
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final String email;
    private final String password;

    AdminSeeder(
            UserRepository users,
            PasswordEncoder encoder,
            @Value("${ADMIN_EMAIL:}") String email,
            @Value("${ADMIN_PASSWORD:}") String password) {
        this.users = users;
        this.encoder = encoder;
        this.email = email.strip().toLowerCase(java.util.Locale.ROOT);
        this.password = password;
    }

    @Override
    public void run(String... args) {
        if (email.isEmpty() || password.isBlank() || users.existsByEmail(email)) return;
        users.save(new Admin("Administrator", email, encoder.encode(password)));
    }
}
