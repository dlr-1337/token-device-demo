package com.example.tokendevicedemo.security;

import java.time.Instant;

public record JwtAuthentication(
        String username,
        String deviceId,
        Instant issuedAt,
        Instant expiresAt
) {
}
