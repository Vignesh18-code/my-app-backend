package com.vignesh.crm.repository;

import com.vignesh.crm.entity.EmployeeRefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface EmployeeRefreshTokenRepository extends JpaRepository<EmployeeRefreshToken, Long> {

    Optional<EmployeeRefreshToken> findByToken(String token);
    void deleteAllByEmployee_Id(Long employeeId);
}