package com.hrmanagement.feature.attendance.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/** Body for check-in and check-out. The employee is identified by email. */
public record AttendanceCheckRequest(
        @NotBlank(message = "Email must not be blank")
        @Email(message = "Invalid email format")
        String email
) {
}
