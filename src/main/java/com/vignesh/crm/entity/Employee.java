package com.vignesh.crm.entity;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.GenerationTime;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;
import org.hibernate.annotations.Generated;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "employees")
@EntityListeners(AuditingEntityListener.class)
public class Employee {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(
            name = "employee_id",
            nullable = false,
            unique = true,
            insertable = false,
            updatable = false
    )
    @Generated(GenerationTime.INSERT)
    private String employeeId;

    @Column(nullable = false, length = 100)
    private String fullName;

    @Column(unique = true, length = 15)
    private String mobileNumber;

    @Column(unique = true, length = 100)
    private String email;

    @Column(nullable = false)
    private String password;


    @Column(length = 50)
    private String branch;

    @Column(length = 50)
    private String department;
    @Column(length = 50)
    private String jobTitle;


    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role;


    @Column(nullable = false)
    private Boolean isActive = false;

    @Column(nullable = false)
    private Boolean isDeleted = false;



    private LocalDate joiningDate;
    private LocalDate dateOfBirth;


    private String photoUrl;


    private Integer dailyPoints = 0;
    private Integer monthlyPoints = 0;
    private Integer yearlyPoints = 0;
    private Integer totalPoints = 0;

    private Integer annualLeaveBalance = 30;
    private Integer sickLeaveBalance = 15;


    private Double performanceRating;


    @CreatedDate
    @Column(updatable = false)
    private LocalDateTime createdAt;

    @LastModifiedDate
    private LocalDateTime updatedAt;

    public enum Role {
        STAFF,
        TEAM_LEADER,
        MANAGER,
        ADMIN,
        HR
    }
}
