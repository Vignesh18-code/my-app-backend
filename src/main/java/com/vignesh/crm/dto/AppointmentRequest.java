package com.vignesh.crm.dto;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalTime;

@Data
public class AppointmentRequest {

    private String patientName;
    private String patientMobile;

    private LocalDate appointmentDate;
    private LocalTime startTime;

    private String branch;
    private String department;
    private Boolean isReferral;
}