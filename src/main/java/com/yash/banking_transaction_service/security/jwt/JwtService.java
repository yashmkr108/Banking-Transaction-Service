package com.yash.banking_transaction_service.security.jwt;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.util.Date;

@Service
public class JwtService {
    private final SecretKey signingKey;

    public JwtService(@Value("${jwt.secret}") String secret) {
        byte[] keyByte = Decoders.BASE64.decode(secret);
        this.signingKey = Keys.hmacShaKeyFor(keyByte);
    }

    public String generateToken(String email) {
        Instant now = Instant.now();
        Instant expiration = now.plusSeconds(15 * 60);
        return Jwts.builder()
                .subject(email)
                .expiration(Date.from(expiration))
                .issuedAt(Date.from(now))
                .signWith(signingKey,Jwts.SIG.HS256)
                .compact();
    }

    public Claims extractClaims(String token){
        return Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public String extractEmail(String token){
        return extractClaims(token)
                .getSubject();
    }
}
