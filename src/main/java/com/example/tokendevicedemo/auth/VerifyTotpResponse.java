package com.example.tokendevicedemo.auth;

public record VerifyTotpResponse(
        String accessToken,
        String tokenType,
        long expiresInSeconds,
        String message
) {
}
