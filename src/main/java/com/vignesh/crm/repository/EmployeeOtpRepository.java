package com.vignesh.crm.repository;

import com.vignesh.crm.entity.EmployeeOtp;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Repository
public interface EmployeeOtpRepository extends JpaRepository<EmployeeOtp, Long> {

    // ✅ Get latest unverified OTP
    @Query(value = """
        SELECT *
        FROM employee_otps
        WHERE employee_db_id = :employeeDbId
          AND verified = false
        ORDER BY created_at DESC
        LIMIT 1
    """, nativeQuery = true)
    Optional<EmployeeOtp> findLatestUnverifiedOtp(
            @Param("employeeDbId") Long employeeDbId
    );

    // ✅ Invalidate all active OTPs (UPDATE)
    @Modifying
    @Transactional
    @Query(value = """
        UPDATE employee_otps
        SET verified = true
        WHERE employee_db_id = :employeeDbId
          AND verified = false
    """, nativeQuery = true)
    int invalidateAllActiveOtps(
            @Param("employeeDbId") Long employeeDbId
    );

    // ✅ Delete all OTPs for employee (CLEANUP)
    @Modifying
    @Transactional
    @Query(value = """
        DELETE FROM employee_otps
        WHERE employee_db_id = :employeeDbId
    """, nativeQuery = true)
    int deleteAllByEmployeeDbId(
            @Param("employeeDbId") Long employeeDbId
    );

}