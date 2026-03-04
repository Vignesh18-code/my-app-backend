package com.vignesh.crm.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatResponse {

    private String reply;
    private String sessionId;
    private String intent;
    private Boolean bookingComplete;
    private Long appointmentId;
    private String appointmentNo;
    private String sentiment;
    private List<String> suggestedActions;
    private Integer confidence;
}