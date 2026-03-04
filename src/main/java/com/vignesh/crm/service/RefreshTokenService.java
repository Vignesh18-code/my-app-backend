package com.vignesh.crm.service;

import com.vignesh.crm.entity.Employee;
import com.vignesh.crm.entity.EmployeeRefreshToken;
import com.vignesh.crm.exception.OtpException;
import com.vignesh.crm.repository.EmployeeRefreshTokenRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;

@Service
@RequiredArgsConstructor
public class RefreshTokenService {

    private final EmployeeRefreshTokenRepository refreshTokenRepository;

    private final SecureRandom secureRandom = new SecureRandom();

    // 30 days (same as your property refresh-exp-ms)
    private static final long REFRESH_DAYS = 30;

    @Transactional
    public String createRefreshToken(Employee employee) {

        // ✅ Option A: only one refresh token per employee (simple)
        refreshTokenRepository.deleteAllByEmployee_Id(employee.getId());

        String token = generateSecureToken();

        EmployeeRefreshToken refreshToken = EmployeeRefreshToken.builder()
                .employee(employee)
                .token(token)
                .expiresAt(LocalDateTime.now().plusDays(REFRESH_DAYS))
                .revoked(false)
                .createdAt(LocalDateTime.now())
                .build();

        refreshTokenRepository.save(refreshToken);

        return token;
    }

    public EmployeeRefreshToken validateRefreshToken(String token) {

        EmployeeRefreshToken stored = refreshTokenRepository.findByToken(token)
                .orElseThrow(() -> new OtpException("Invalid refresh token"));

        if (stored.getRevoked()) {
            throw new OtpException("Refresh token revoked");
        }

        if (stored.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new OtpException("Refresh token expired");
        }

        return stored;
    }

    @Transactional
    public void revokeToken(String token) {
        refreshTokenRepository.findByToken(token).ifPresent(rt -> {
            rt.setRevoked(true);
            refreshTokenRepository.save(rt);
        });
    }

    private String generateSecureToken() {
        byte[] bytes = new byte[64]; // 512 bits
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}