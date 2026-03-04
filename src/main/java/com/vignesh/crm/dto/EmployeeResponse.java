package com.vignesh.crm.dto;

import com.vignesh.crm.entity.Employee;
import lombok.Data;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class EmployeeResponse {

    private Long id;
    private String employeeId;
    private String fullName;
    private String mobileNumber;
    private String email;
    private String branch;
    private String department;
    private String jobTitle;
    private Employee.Role role;
    private Boolean isActive;
    private LocalDate joiningDate;
    private LocalDate dateOfBirth;
    private String photoUrl;

    // Points
    private Integer dailyPoints;
    private Integer monthlyPoints;
    private Integer yearlyPoints;
    private Integer totalPoints;

    // Leave
    private Integer annualLeaveBalance;
    private Integer sickLeaveBalance;

    // Performance
    private Double performanceRating;

    // Audit
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}