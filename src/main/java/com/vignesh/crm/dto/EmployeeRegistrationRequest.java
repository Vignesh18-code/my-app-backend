package com.vignesh.crm.dto;

import com.vignesh.crm.entity.Employee;
import jakarta.validation.constraints.*;
import lombok.Data;
import java.time.LocalDate;

@Data
public class EmployeeRegistrationRequest {

    @NotBlank(message = "Full name is required")
    @Size(min = 2, max = 100, message = "Full name must be 2-100 characters")
    private String fullName;

    @NotBlank(message = "Mobile number is required")
    @Pattern(
            regexp = "^(9715[0-9]{8}|05[0-9]{8})$",
            message = "Invalid UAE mobile number"
    )
    private String mobileNumber;

    @NotBlank(message = "Email is required")
    @Email(message = "Invalid email format")
    private String email;

    @NotBlank(message = "Password is required")
    @Size(min = 6, message = "Password must be at least 6 characters")
    private String password;

    @NotBlank(message = "Branch is required")
    private String branch;

    @NotBlank(message = "Department is required")
    private String department;

    private String jobTitle;

    @NotNull(message = "Role is required")
    private Employee.Role role;

    private LocalDate joiningDate;
    private LocalDate dateOfBirth;
}