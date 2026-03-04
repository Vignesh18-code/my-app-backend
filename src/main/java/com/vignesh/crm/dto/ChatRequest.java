package com.vignesh.crm.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ChatRequest {

    private String message;
    private String sessionId;
    private String platform;
    private String language;
    private String userId;
}