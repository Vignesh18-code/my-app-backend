package com.vignesh.crm.dto;

import com.vignesh.crm.enums.AppointmentStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AppointmentTodayItem {
    private Long id;
    private String patientName;
    private String patientMobile;

    private LocalDate appointmentDate;
    private LocalTime startTime;
    private LocalTime endTime;

    private String branch;
    private String department;

    private AppointmentStatus status;
    private Boolean isReferral;
}
