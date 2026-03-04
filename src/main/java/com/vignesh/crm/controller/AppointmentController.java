package com.vignesh.crm.controller;

import com.vignesh.crm.dto.ApiResponse;
import com.vignesh.crm.dto.AppointmentRequest;
import com.vignesh.crm.dto.AppointmentTodayItem;
import com.vignesh.crm.dto.UpdateAppointmentRequest;
import com.vignesh.crm.entity.Appointment;
import com.vignesh.crm.enums.AppointmentStatus;
import com.vignesh.crm.security.JwtUtil;
import com.vignesh.crm.service.AppointmentService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/appointments")
@RequiredArgsConstructor
public class AppointmentController {

    private final AppointmentService appointmentService;
    private final JwtUtil jwtUtil;

    @PostMapping
    public ResponseEntity<ApiResponse<Appointment>> createAppointment(
            @RequestHeader("Authorization") String authHeader,
            @RequestBody AppointmentRequest request
    ) {


        String token = authHeader.replace("Bearer ", "");

        Long employeeId = jwtUtil.extractUserId(token);


        Appointment appointment =
                appointmentService.createAppointment(request, employeeId);

        return ResponseEntity.ok(
                ApiResponse.<Appointment>builder()
                        .success(true)
                        .message("Appointment created successfully")
                        .data(appointment)
                        .build()
        );
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<AppointmentTodayItem>>> getAppointments(
            @RequestParam String date,
            @RequestParam(required = false) String branch,
            @RequestParam(required = false) AppointmentStatus status,
            @RequestParam(required = false) String search
    ) {

        List<AppointmentTodayItem> list =
                appointmentService.getAppointmentsByDate(
                        LocalDate.parse(date),
                        branch,
                        status,
                        search
                );

        return ResponseEntity.ok(
                ApiResponse.<List<AppointmentTodayItem>>builder()
                        .success(true)
                        .message("Appointments fetched successfully")
                        .data(list)
                        .build()
        );
    }

    @PatchMapping("{id}")
    public ResponseEntity<ApiResponse<AppointmentTodayItem>> updateAppointment(
            @PathVariable Long id,
            @RequestBody UpdateAppointmentRequest req
    ) {
        AppointmentTodayItem updated = appointmentService.updateAppointment(id, req);

        return ResponseEntity.ok(
                ApiResponse.<AppointmentTodayItem>builder()
                        .success(true)
                        .message("Appointment updated successfully")
                        .data(updated)
                        .build()
        );
    }
}