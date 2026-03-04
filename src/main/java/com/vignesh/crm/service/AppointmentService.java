package com.vignesh.crm.service;

import com.vignesh.crm.dto.AppointmentRequest;
import com.vignesh.crm.dto.AppointmentTodayItem;
import com.vignesh.crm.dto.UpdateAppointmentRequest;
import com.vignesh.crm.entity.Appointment;
import com.vignesh.crm.entity.Employee;
import com.vignesh.crm.enums.AppointmentStatus;
import com.vignesh.crm.repository.AppointmentRepository;
import com.vignesh.crm.repository.EmployeeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AppointmentService {

    private final AppointmentRepository appointmentRepository;
    private final EmployeeRepository employeeRepository;

    @Transactional
    public Appointment createAppointment(AppointmentRequest request, Long employeeId) {

        LocalTime newStart = request.getStartTime();
        LocalTime newEnd = newStart.plusMinutes(30);

        boolean exists = appointmentRepository
                .existsByAppointmentDateAndBranchAndStatusNotAndStartTimeLessThanAndEndTimeGreaterThan(
                        request.getAppointmentDate(),
                        request.getBranch(),
                        AppointmentStatus.CANCELLED,
                        newEnd,
                        newStart
                );

        if (exists) {
            throw new RuntimeException("Time slot already booked for this branch");
        }

        boolean alreadyBooked=appointmentRepository.existsByPatientMobile(request.getPatientMobile());
        if(alreadyBooked){
            throw new RuntimeException("Patient with this mobile number already has an appointment");
        }


        Employee employee = employeeRepository.findById(employeeId)
                .orElseThrow(() -> new RuntimeException("Employee not found"));

        Appointment appointment = Appointment.builder()
                .patientName(request.getPatientName())
                .patientMobile(request.getPatientMobile())
                .appointmentDate(request.getAppointmentDate())
                .startTime(newStart)
                .endTime(newEnd)
                .branch(request.getBranch())
                .department(request.getDepartment())
                .isReferral(request.getIsReferral() != null ? request.getIsReferral() : false)
                .status(AppointmentStatus.BOOKED)
                .bookedByEmployee(employee)
                .build();

        Appointment saved = appointmentRepository.save(appointment);

        saved.setAppointmentNo("APT" + String.format("%05d", saved.getId()));
        saved.setPatientId("PAT" + String.format("%05d", saved.getId()));

        appointmentRepository.save(saved);


        int currentDaily = employee.getDailyPoints() == null ? 0 : employee.getDailyPoints();
        int currentTotal = employee.getTotalPoints() == null ? 0 : employee.getTotalPoints();

        int pointsToAdd = appointment.getIsReferral() ? 30 : 20;

        employee.setDailyPoints(currentDaily + pointsToAdd);
        employee.setTotalPoints(currentTotal + pointsToAdd);

        employeeRepository.save(employee);

        return saved;
    }

    public long countTodayAppointments() {
        return appointmentRepository.countByAppointmentDate(LocalDate.now());
    }

    public List<AppointmentTodayItem> getAppointmentsByDate(
            LocalDate date,
            String branch,
            AppointmentStatus status,
            String search
    ) {
        if (branch != null) {
            branch = branch.trim();
            if (branch.isEmpty()) branch = null;
        }

        if (search != null) {
            search = search.trim();
            if (search.isEmpty()) search = null;
        }

        List<Appointment> list =
                appointmentRepository.searchAppointmentsFromToday(
                        date,
                        branch,
                        status,
                        search
                );

        return list.stream()
                .map(a -> AppointmentTodayItem.builder()
                        .id(a.getId())
                        .patientName(a.getPatientName())
                        .patientMobile(a.getPatientMobile())
                        .appointmentDate(a.getAppointmentDate())
                        .startTime(a.getStartTime())
                        .endTime(a.getEndTime())
                        .branch(a.getBranch())
                        .department(a.getDepartment())
                        .status(a.getStatus())
                        .isReferral(a.getIsReferral())
                        .build()
                )
                .toList();
    }
    public AppointmentTodayItem updateAppointment(Long id, UpdateAppointmentRequest req) {
        Appointment a = appointmentRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Appointment not found: " + id));

        if (req.getStatus() == null) {
            throw new RuntimeException("Status is required");
        }

        if (req.getStatus() == AppointmentStatus.RESCHEDULED) {
            if (req.getAppointmentDate() == null || req.getStartTime() == null) {
                throw new RuntimeException("appointmentDate and startTime are required for RESCHEDULED");
            }

            a.setAppointmentDate(req.getAppointmentDate());
            a.setStartTime(req.getStartTime());

            // If you want fixed 30 mins like createAppointment, do this:
            a.setEndTime(req.getStartTime().plusMinutes(30));

            // If you want client to send endTime, then remove the line above and keep:
            // if (req.getEndTime() != null) a.setEndTime(req.getEndTime());
        }

        a.setStatus(req.getStatus());
        Appointment saved = appointmentRepository.save(a);

        return AppointmentTodayItem.builder()
                .id(saved.getId())
                .patientName(saved.getPatientName())
                .patientMobile(saved.getPatientMobile())
                .appointmentDate(saved.getAppointmentDate())
                .startTime(saved.getStartTime())
                .endTime(saved.getEndTime())
                .branch(saved.getBranch())
                .department(saved.getDepartment())
                .status(saved.getStatus())
                .isReferral(saved.getIsReferral())
                .build();
    }

    /**
     * Create appointment from chatbot (no employee required)
     */
    @Transactional
    public Appointment createAppointmentFromChatbot(
            String patientName,
            String patientMobile,
            LocalDate appointmentDate,
            LocalTime startTime,
            String branch,
            String department
    ) {
        LocalTime newEnd = startTime.plusMinutes(30);

        // Check time slot conflict
        boolean exists = appointmentRepository
                .existsByAppointmentDateAndBranchAndStatusNotAndStartTimeLessThanAndEndTimeGreaterThan(
                        appointmentDate,
                        branch,
                        AppointmentStatus.CANCELLED,
                        newEnd,
                        startTime
                );

        if (exists) {
            throw new RuntimeException("Time slot already booked for this branch");
        }

        // Check if patient already has appointment
        boolean alreadyBooked = appointmentRepository.existsByPatientMobile(patientMobile);
        if (alreadyBooked) {
            throw new RuntimeException("Patient with this mobile number already has an appointment");
        }

        // Create appointment without employee (chatbot booking)
        Appointment appointment = Appointment.builder()
                .patientName(patientName)
                .patientMobile(patientMobile)
                .appointmentDate(appointmentDate)
                .startTime(startTime)
                .endTime(newEnd)
                .branch(branch)
                .department(department)
                .isReferral(false)
                .status(AppointmentStatus.BOOKED)
                .bookedByEmployee(null)
                .build();

        Appointment saved = appointmentRepository.save(appointment);

        // Generate appointment number and patient ID
        saved.setAppointmentNo("APT" + String.format("%05d", saved.getId()));
        saved.setPatientId("PAT" + String.format("%05d", saved.getId()));

        return appointmentRepository.save(saved);
    }
    public List<Appointment> findAppointmentsByMobile(String mobile) {
        List<Appointment> appointments = appointmentRepository.findByPatientMobile(mobile);

        // Sort by date descending (most recent first)
        appointments.sort((a1, a2) -> {
            if (a1.getAppointmentDate() == null) return 1;
            if (a2.getAppointmentDate() == null) return -1;
            return a2.getAppointmentDate().compareTo(a1.getAppointmentDate());
        });

        return appointments;
    }
}