package com.vignesh.crm.repository;

import com.vignesh.crm.entity.Appointment;
import com.vignesh.crm.enums.AppointmentStatus;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {

    long countByAppointmentDate(LocalDate date);

    List<Appointment> findByBookedByEmployeeId(Long employeeId);
    List<Appointment> findByAppointmentDateGreaterThanEqualAndStatusIn(
            LocalDate date,
            List<AppointmentStatus> statuses,
            Sort sort
    );

    boolean existsByAppointmentDateAndBranchAndStatusNotAndStartTimeLessThanAndEndTimeGreaterThan(
            LocalDate appointmentDate,
            String branch,
            AppointmentStatus cancelled, LocalTime endTime,
            LocalTime startTime
    );

    boolean existsByPatientMobile(String patientMobile);

    List<Appointment> findByPatientMobile(String patientMobile);

    @Query("""
    SELECT a FROM Appointment a
    WHERE a.appointmentDate >= :today
      AND (:branch IS NULL OR a.branch = :branch)
      AND (:status IS NULL OR a.status = :status)
      AND (
          :search IS NULL OR :search = '' OR
          LOWER(a.patientName) LIKE LOWER(CONCAT('%', :search, '%')) OR
          a.patientMobile LIKE CONCAT('%', :search, '%')
      )
    ORDER BY a.appointmentDate ASC, a.startTime ASC
""")
    List<Appointment> searchAppointmentsFromToday(
            @Param("today") LocalDate today,
            @Param("branch") String branch,
            @Param("status") AppointmentStatus status,
            @Param("search") String search
    );
}