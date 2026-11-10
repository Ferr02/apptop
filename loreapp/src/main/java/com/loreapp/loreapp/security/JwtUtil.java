package com.loreapp.loreapp.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

@Component
public class JwtUtil {

    @Value("${jwt.secret}")
    private String secret;

    @Value("${jwt.expiration}")
    private long expiration;

    private SecretKey getKey() {
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    public String generateToken(String email) {
        return Jwts.builder()
                .subject(email)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + expiration))
                .signWith(getKey())
                .compact();
    }

    public String extractEmail(String token) {
        return Jwts.parser()
                .verifyWith(getKey())
                .build()
                .parseSignedClaims(token)
                .getPayload()
                .getSubject();
    }

    /**
     * True when less than half of the token's own lifetime is left. The filter then hands out a new token, so
     * a session that is used keeps going and only one left alone for the whole period ends.
     */
    public boolean needsRenewal(String token) {
        try {
            var claims = Jwts.parser().verifyWith(getKey()).build().parseSignedClaims(token).getPayload();
            long issued = claims.getIssuedAt().getTime();
            long expires = claims.getExpiration().getTime();
            long remaining = expires - System.currentTimeMillis();
            return remaining < (expires - issued) / 2;
        } catch (Exception e) {
            return false;
        }
    }

    public boolean isValid(String token) {
        try {
            Jwts.parser().verifyWith(getKey()).build().parseSignedClaims(token);
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
