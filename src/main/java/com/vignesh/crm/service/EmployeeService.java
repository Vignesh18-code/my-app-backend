package com.vignesh.crm.service;

import com.vignesh.crm.dto.*;
import com.vignesh.crm.entity.Employee;
import com.vignesh.crm.exception.DuplicateResourceException;
import com.vignesh.crm.exception.OtpException;
import com.vignesh.crm.repository.EmployeeRepository;
import com.vignesh.crm.security.JwtUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class EmployeeService {

    private final EmployeeRepository employeeRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmployeeOtpService employeeOtpService;
    private final JwtUtil jwtUtil;

    // ================= REGISTER =================
    @Transactional
    public EmployeeResponse registerEmployee(EmployeeRegistrationRequest request) {

        log.info("Registering new employee: {}", request.getFullName());

        if (employeeRepository.findByEmail(request.getEmail()).isPresent()) {
            throw new DuplicateResourceException("Email already exists");
        }

        if (employeeRepository.findByMobileNumber(request.getMobileNumber()).isPresent()) {
            throw new DuplicateResourceException("Mobile number already exists");
        }

        Employee employee = new Employee();
        employee.setFullName(request.getFullName());
        employee.setMobileNumber(request.getMobileNumber());
        employee.setEmail(request.getEmail());
        employee.setPassword(passwordEncoder.encode(request.getPassword()));
        employee.setBranch(request.getBranch());
        employee.setDepartment(request.getDepartment());
        employee.setJobTitle(request.getJobTitle());
        employee.setRole(request.getRole());
        employee.setJoiningDate(request.getJoiningDate());
        employee.setDateOfBirth(request.getDateOfBirth());
        employee.setIsActive(false);

        Employee savedEmployee = employeeRepository.save(employee);

        // ✅ AUTO SEND OTP
        employeeOtpService.sendOtp(new OtpSendRequest(savedEmployee.getEmail()));

        return mapToResponse(savedEmployee);
    }

    // ================= LOGIN =================
    @Transactional
    public LoginResponse login(LoginRequest request) {

        Employee employee = employeeRepository
                .findByEmailIgnoreCase(request.getEmail().trim())
                .orElseThrow(() ->
                        new RuntimeException("Invalid email or password")
                );

        if (!passwordEncoder.matches(request.getPassword(), employee.getPassword())) {
            throw new RuntimeException("Invalid email or password");
        }

        if (!employee.getIsActive()) {
            employeeOtpService.sendOtp(
                    new OtpSendRequest(employee.getEmail())
            );
            throw new RuntimeException("Account not verified. OTP sent.");
        }

        String accessToken = jwtUtil.generateAccessToken(employee);
        String refreshToken = jwtUtil.generateRefreshToken(employee);

        return new LoginResponse(accessToken, refreshToken, 900);
    }

    // ================= MAPPER =================
    private EmployeeResponse mapToResponse(Employee employee) {
        EmployeeResponse response = new EmployeeResponse();
        response.setId(employee.getId());
        response.setEmployeeId(employee.getEmployeeId());
        response.setFullName(employee.getFullName());
        response.setMobileNumber(employee.getMobileNumber());
        response.setEmail(employee.getEmail());
        response.setBranch(employee.getBranch());
        response.setDepartment(employee.getDepartment());
        response.setJobTitle(employee.getJobTitle());
        response.setRole(employee.getRole());
        response.setIsActive(employee.getIsActive());
        response.setJoiningDate(employee.getJoiningDate());
        response.setCreatedAt(employee.getCreatedAt());
        return response;
    }

    @Transactional(readOnly = true)
    public Employee getById(Long employeeId) {
        return employeeRepository.findById(employeeId)
                .orElseThrow(() ->
                        new RuntimeException("Employee not found with id: " + employeeId)
                );
    }
}