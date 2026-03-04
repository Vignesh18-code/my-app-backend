package com.vignesh.crm.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;

@Data
@Builder
public class HomeDashboardResponse {

    private String fullName;
    private Integer points;
    private Integer taskProgress;

    private UpcomingSchedule upcomingSchedule;
    private DashboardCounts counts;

    @Data
    @Builder
    public static class UpcomingSchedule {
        private String name;
        private String branch;
        private LocalDate date;
        private String time;
        private String phone;
    }

    @Data
    @Builder
    public static class DashboardCounts {
        private Long totalPatients;
        private Long todayAppointments;
        private Long newLeadsToday;
        private Long pendingFollowups;
    }
}
