package com.vignesh.crm.security;

import com.vignesh.crm.config.JwtProperties;
import com.vignesh.crm.entity.Employee;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.util.Date;

@Service
@RequiredArgsConstructor
public class JwtService {

    private final JwtProperties jwtProperties;

    private SecretKey getSigningKey() {
        return Keys.hmacShaKeyFor(jwtProperties.getSecret().getBytes());
    }

    public String generateAccessToken(Employee employee) {

        Instant now = Instant.now();
        Instant expiry = now.plusMillis(jwtProperties.getAccessExpMs());

        return Jwts.builder()
                .subject(employee.getId().toString())
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiry))
                .claim("email", employee.getEmail())
                .claim("role", employee.getRole().name())
                .signWith(getSigningKey(), Jwts.SIG.HS256)
                .compact();
    }

    // ✅ NEW: parse all claims (also validates signature)
    public Claims extractAllClaims(String token) {
        return Jwts.parser()
                .verifyWith(getSigningKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    // ✅ NEW: subject = employeeId
    public Long extractEmployeeId(String token) {
        String sub = extractAllClaims(token).getSubject();
        return sub == null ? null : Long.valueOf(sub);
    }

    // ✅ NEW: expiry check
    public boolean isTokenValid(String token) {
        try {
            Date exp = extractAllClaims(token).getExpiration();
            return exp == null || exp.after(new Date());
        } catch (Exception e) {
            return false;
        }
    }
}