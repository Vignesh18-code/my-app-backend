package com.vignesh.crm.security;

import com.vignesh.crm.entity.Employee;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.util.Date;

@Component
public class JwtUtil {

    @Value("${app.jwt.secret}")
    private String jwtSecret;

    @Value("${app.jwt.access-exp-ms}")
    private long accessTokenExpiryMs;

    @Value("${app.jwt.refresh-exp-ms}")
    private long refreshTokenExpiryMs;

    // ================= ACCESS TOKEN =================
    public String generateAccessToken(Employee employee) {
        return generateToken(
                employee,
                accessTokenExpiryMs,
                "ACCESS"
        );
    }

    // ================= REFRESH TOKEN =================
    public String generateRefreshToken(Employee employee) {
        return generateToken(
                employee,
                refreshTokenExpiryMs,
                "REFRESH"
        );
    }

    // ================= COMMON TOKEN BUILDER =================
    private String generateToken(Employee employee, long expiryMs, String type) {

        Instant now = Instant.now();
        Instant expiry = now.plusMillis(expiryMs);

        SecretKey key = Keys.hmacShaKeyFor(jwtSecret.getBytes());

        return Jwts.builder()
                .subject(employee.getId().toString())
                .claim("email", employee.getEmail())
                .claim("role", employee.getRole().name())
                .claim("type", type)
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiry))
                .signWith(key)
                .compact();
    }

    // ================= EXTRACT USER ID =================
    public Long extractUserId(String token) {
        return Long.parseLong(
                Jwts.parser()
                        .verifyWith(getSigningKey())
                        .build()
                        .parseSignedClaims(token)
                        .getPayload()
                        .getSubject()
        );
    }

    private SecretKey getSigningKey() {
        return Keys.hmacShaKeyFor(jwtSecret.getBytes());
    }
}