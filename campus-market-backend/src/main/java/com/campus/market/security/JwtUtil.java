package com.campus.market.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.SecurityException;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.Map;

@Component
public class JwtUtil {

    @Value("${app.jwt-secret}")
    private String secret;

    @Value("${app.jwt-expire-hours:24}")
    private int expireHours;

    public String generateToken(Long userId, String role) {
        Instant now = Instant.now();
        Instant exp = now.plus(expireHours, ChronoUnit.HOURS);
        return Jwts.builder()
                .subject(String.valueOf(userId))
                .claim("role", role)
                .issuedAt(Date.from(now))
                .expiration(Date.from(exp))
                .signWith(secretKey())
                .compact();
    }

    public Long parseUserId(String token) {
        Map<String, Object> claims = parseClaims(token);
        String subject = (String) claims.get("sub");
        return Long.valueOf(subject);
    }

    public String parseRole(String token) {
        Map<String, Object> claims = parseClaims(token);
        Object role = claims.get("role");
        return role == null ? null : role.toString();
    }

    private Map<String, Object> parseClaims(String token) {
        try {
            return Jwts.parser()
                    .verifyWith(secretKey())
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
        } catch (Exception ex) {
            throw new SecurityException("invalid token");
        }
    }

    private SecretKey secretKey() {
        String padded = (secret + "0123456789abcdef0123456789abcdef").substring(0, 32);
        return Keys.hmacShaKeyFor(padded.getBytes(StandardCharsets.UTF_8));
    }
}
