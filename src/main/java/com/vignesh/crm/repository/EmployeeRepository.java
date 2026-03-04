package com.vignesh.crm.repository;

import com.vignesh.crm.entity.Employee;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface EmployeeRepository extends JpaRepository<Employee, Long> {
    // Find by unique fields
    Optional<Employee> findByEmployeeId(String employeeId);
    Optional<Employee> findByEmail(String email);
    Optional<Employee> findByMobileNumber(String mobileNumber);

    // Check existence
    boolean existsByEmployeeId(String employeeId);
    boolean existsByEmail(String email);
    boolean existsByMobileNumber(String mobileNumber);

    // Find active employees
    List<Employee> findByIsActiveAndIsDeleted(Boolean isActive, Boolean isDeleted);

    // Find by branch
    List<Employee> findByBranchAndIsDeleted(String branch, Boolean isDeleted);

    // Find by department
    List<Employee> findByDepartmentAndIsDeleted(String department, Boolean isDeleted);

    // Find by role
    List<Employee> findByRoleAndIsDeleted(Employee.Role role, Boolean isDeleted);

    // Find by branch and department
    List<Employee> findByBranchAndDepartmentAndIsDeleted(
            String branch, String department, Boolean isDeleted
    );
    Optional<Employee> findByEmailIgnoreCase(String email);

    // Custom query for top performers
    @Query("SELECT e FROM Employee e WHERE e.isDeleted = false " +
            "ORDER BY e.totalPoints DESC")
    List<Employee> findTopPerformers();

}
