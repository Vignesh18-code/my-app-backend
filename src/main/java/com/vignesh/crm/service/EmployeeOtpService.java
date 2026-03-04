package com.vignesh.crm.service;

import com.vignesh.crm.dto.LoginResponse;
import com.vignesh.crm.dto.OtpResponse;
import com.vignesh.crm.dto.OtpSendRequest;
import com.vignesh.crm.dto.OtpVerifyRequest;
import com.vignesh.crm.entity.Employee;
import com.vignesh.crm.entity.EmployeeOtp;
import com.vignesh.crm.exception.OtpException;
import com.vignesh.crm.repository.EmployeeOtpRepository;
import com.vignesh.crm.repository.EmployeeRepository;
import com.vignesh.crm.security.JwtUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Slf4j
public class EmployeeOtpService {

    private final EmployeeRepository employeeRepository;
    private final EmployeeOtpRepository employeeOtpRepository;
    private final EmailService emailService;
    private final JwtUtil jwtUtil;
    private static final int OTP_LENGTH = 6;
    private static final int OTP_EXPIRY_MINUTES = 5;
    private static final int MAX_ATTEMPTS = 5;
    private static final int RESEND_COOLDOWN_SECONDS = 30;

    private final SecureRandom secureRandom = new SecureRandom();

    // ================= SEND / RESEND OTP =================
    @Transactional
    public OtpResponse sendOtp(OtpSendRequest request) {

        Employee employee = employeeRepository.findByEmail(request.getEmail())
                .orElseThrow(() -> new OtpException("Employee not found"));

        // ✅ Block verified users
        if (employee.getIsActive()) {
            throw new OtpException("Account already verified");
        }

        // 🔁 Cooldown check (optional)
        employeeOtpRepository.findLatestUnverifiedOtp(employee.getId())
                .ifPresent(otp -> {
                    if (otp.getCreatedAt()
                            .isAfter(LocalDateTime.now().minusSeconds(30))) {
                        throw new OtpException("Please wait before requesting another OTP");
                    }
                });

        // 🧹 Delete old OTPs
        employeeOtpRepository.deleteAllByEmployeeDbId(employee.getId());

        // 🔐 Generate OTP
        String otp = generateOtp();

        EmployeeOtp otpEntity = EmployeeOtp.builder()
                .employee(employee)
                .otpCode(otp)
                .expiresAt(LocalDateTime.now().plusMinutes(5))
                .verified(false)
                .attemptCount(0)
                .createdAt(LocalDateTime.now())
                .build();

        employeeOtpRepository.save(otpEntity);

        emailService.sendOtpEmail(employee.getEmail(), otp);

        return new OtpResponse("OTP sent successfully");
    }

    // ================= VERIFY OTP =================
    @Transactional
    public LoginResponse verifyOtp(OtpVerifyRequest request) {

        Employee employee = employeeRepository.findByEmail(request.getEmail())
                .orElseThrow(() -> new RuntimeException("User not found"));

        EmployeeOtp otp = employeeOtpRepository.findLatestUnverifiedOtp(employee.getId())
                .orElseThrow(() -> new RuntimeException("OTP not found"));

        if (otp.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new RuntimeException("OTP expired");
        }

        if (!otp.getOtpCode().equals(request.getOtp())) {
            throw new RuntimeException("Invalid OTP");
        }

        // ✅ Mark verified
        otp.setVerified(true);
        employeeOtpRepository.save(otp);

        // ✅ Activate account
        employee.setIsActive(true);
        employeeRepository.save(employee);

        // 🔐 Generate tokens
        String accessToken = jwtUtil.generateAccessToken(employee);
        String refreshToken = jwtUtil.generateRefreshToken(employee);

        return new LoginResponse(
                accessToken,
                refreshToken,
                900
        );
    }

    // ================= OTP GENERATOR =================
    private String generateOtp() {
        int min = (int) Math.pow(10, OTP_LENGTH - 1);   // 100000
        int max = (int) Math.pow(10, OTP_LENGTH) - 1;   // 999999
        return String.valueOf(secureRandom.nextInt(max - min + 1) + min);
    }
}