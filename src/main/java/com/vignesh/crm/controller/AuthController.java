package com.vignesh.crm.controller;

import com.vignesh.crm.dto.*;
import com.vignesh.crm.service.EmployeeOtpService;
import com.vignesh.crm.service.EmployeeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Slf4j
public class AuthController {

    private final EmployeeService employeeService;
    private final EmployeeOtpService employeeOtpService;
    // REGISTER
    @PostMapping("/register")
    public ResponseEntity<EmployeeResponse> registerEmployee(
            @Valid @RequestBody EmployeeRegistrationRequest request) {

        EmployeeResponse response = employeeService.registerEmployee(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/otp/resend")
    public ResponseEntity<OtpResponse> resendOtp(
            @Valid @RequestBody OtpSendRequest request) {

        log.info("OTP resend request for email: {}", request.getEmail());
        return ResponseEntity.ok(employeeOtpService.sendOtp(request));
    }

    @PostMapping("/otp/verify")
    public ResponseEntity<LoginResponse> verifyOtp(
            @Valid @RequestBody OtpVerifyRequest request) {

        return ResponseEntity.ok(employeeOtpService.verifyOtp(request));
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(
            @RequestBody LoginRequest request) {

        return ResponseEntity.ok(
                employeeService.login(request)
        );
    }

}