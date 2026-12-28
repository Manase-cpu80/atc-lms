package tz.ac.atc.lms.user;

import jakarta.validation.constraints.*;

public record OnboardingForm(
        @NotBlank String role,
        @NotBlank @Size(max = 80) String department,
        @NotBlank @Size(max = 40) String phone,
        @Size(max = 40) String registrationNumber,
        @Size(max = 100) String programme,
        @Min(1) @Max(8) Integer ntaLevel,
        @Min(1) @Max(8) Integer yearOfStudy,
        @Size(max = 40) String staffNumber,
        @Size(max = 80) String title) {}
