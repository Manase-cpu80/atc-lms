package tz.ac.atc.lms.admin;

public record AdminUserEditForm(
        String name,
        String registrationNumber,
        String staffNumber,
        String department,
        String title,
        String phone) {}
