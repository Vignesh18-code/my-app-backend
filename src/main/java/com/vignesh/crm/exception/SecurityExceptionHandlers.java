package com.vignesh.crm.exception;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;

import java.io.IOException;
import java.util.Map;

@Configuration
public class SecurityExceptionHandlers {

    @Bean
    public AuthenticationEntryPoint authenticationEntryPoint(ObjectMapper mapper) {
        return (request, response, authException) -> write(response, mapper, 401,
                "Unauthorized: " + authException.getMessage(), request);
    }

    @Bean
    public AccessDeniedHandler accessDeniedHandler(ObjectMapper mapper) {
        return (request, response, accessDeniedException) -> write(response, mapper, 403,
                "Forbidden: " + accessDeniedException.getMessage(), request);
    }

    private void write(HttpServletResponse response, ObjectMapper mapper, int status, String msg, HttpServletRequest req)
            throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        mapper.writeValue(response.getOutputStream(), Map.of(
                "success", false,
                "message", msg,
                "path", req.getRequestURI(),
                "status", status
        ));
    }
}
