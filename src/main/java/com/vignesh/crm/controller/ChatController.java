package com.vignesh.crm.controller;

import com.vignesh.crm.dto.ChatRequest;
import com.vignesh.crm.dto.ChatResponse;
import com.vignesh.crm.service.ChatService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class ChatController {

    private final ChatService chatService;

    @PostMapping("/chat")
    public ResponseEntity<ChatResponse> chat(@RequestBody ChatRequest request) {
        try {
            return ResponseEntity.ok(chatService.chat(request));
        } catch (Exception e) {
            log.error("Error", e);
            return ResponseEntity.ok(ChatResponse.builder()
                    .reply("Error. Contact: +971-50-464-8174")
                    .sessionId(request.getSessionId())
                    .intent("ERROR")
                    .bookingComplete(false)
                    .sentiment("NEUTRAL")
                    .suggestedActions(List.of("Try Again"))
                    .build());
        }
    }
}