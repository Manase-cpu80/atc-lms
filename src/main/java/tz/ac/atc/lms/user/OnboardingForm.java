package tz.ac.atc.lms.user;

import jakarta.validation.constraints.*;

public record OnboardingForm(
        @NotBlank String role,
        @NotBlank @Size(max = 80) String department,
        @NotBlank @Size(max = 40) String phone,
        @Size(max = 40) String registrationNumber,
        @Size(max = 100) String programme,
        String ntaLevel,
        @Size(max = 40) String staffNumber,
        @Size(max = 80) String title) {
    @AssertTrue(message = "Choose an NTA level for student onboarding")
    public boolean isNtaLevelRequiredForStudent() {
        return role == null
                || !role.strip().equalsIgnoreCase("STUDENT")
                || (ntaLevel != null && !ntaLevel.isBlank());
    }
}
