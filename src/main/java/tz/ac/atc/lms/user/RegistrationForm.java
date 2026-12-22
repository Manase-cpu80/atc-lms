package tz.ac.atc.lms.user;

import jakarta.validation.constraints.*;
import java.nio.charset.StandardCharsets;

public record RegistrationForm(
        @NotBlank(message = "Enter your name") @Size(max = 100) String name,
        @NotBlank(message = "Enter your email") @Email @Size(max = 150) String email,
        @NotNull @Size(min = 8, message = "Use at least 8 characters") String password) {

    @AssertTrue(message = "Password is too long")
    public boolean isPasswordWithinLimit() {
        return password == null || password.getBytes(StandardCharsets.UTF_8).length <= 72;
    }
}
