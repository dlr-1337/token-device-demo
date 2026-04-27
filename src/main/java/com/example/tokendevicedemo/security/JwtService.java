package com.example.tokendevicedemo.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class JwtService {

    private final String issuer;
    private final long expirationSeconds;
    private final SecretKey key;

    public JwtService(
            @Value("${token-demo.issuer}") String issuer,
            @Value("${token-demo.jwt-expiration-seconds}") long expirationSeconds,
            @Value("${token-demo.jwt-secret-base64}") String secretBase64
    ) {
        this.issuer = issuer;
        this.expirationSeconds = expirationSeconds;
        this.key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(secretBase64));
    }

    public String generateToken(String username, String deviceId) {
        Instant now = Instant.now();
        Instant expiresAt = now.plusSeconds(expirationSeconds);

        // O JWT representa a sessao autenticada depois que a posse do dispositivo foi comprovada.
        // As claims guardam quem autenticou, por qual dispositivo e por quanto tempo.
        return Jwts.builder()
                .issuer(issuer)
                .subject(username)
                .claim("device_id", deviceId)
                .claim("amr", List.of("totp"))
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiresAt))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }

    public boolean validateToken(String token) {
        claims(token);
        return true;
    }

    public String getUsername(String token) {
        return claims(token).getSubject();
    }

    public String getDeviceId(String token) {
        return claims(token).get("device_id", String.class);
    }

    public Instant getIssuedAt(String token) {
        return claims(token).getIssuedAt().toInstant();
    }

    public Instant getExpiration(String token) {
        return claims(token).getExpiration().toInstant();
    }

    public long getExpirationSeconds() {
        return expirationSeconds;
    }

    private Claims claims(String token) {
        // Se assinatura, issuer ou expiracao falharem, a biblioteca lanca excecao.
        return Jwts.parser()
                .verifyWith(key)
                .requireIssuer(issuer)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}
