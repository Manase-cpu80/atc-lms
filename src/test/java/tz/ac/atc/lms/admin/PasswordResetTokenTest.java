package tz.ac.atc.lms.admin;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import tz.ac.atc.lms.user.Student;

class PasswordResetTokenTest {
    @Test
    void tokenIsUsableOnlyBeforeExpiryAndBeforeConsumption() {
        Instant now = Instant.parse("2027-01-01T12:00:00Z");
        PasswordResetToken token =
                new PasswordResetToken(
                        new Student("Student", "student@example.com", "hash"),
                        "hashed-token",
                        now.plusSeconds(60));

        assertTrue(token.isUsableAt(now));
        assertFalse(token.isUsableAt(now.plusSeconds(60)));
        token.consumeAt(now);
        assertFalse(token.isUsableAt(now));
    }
}
