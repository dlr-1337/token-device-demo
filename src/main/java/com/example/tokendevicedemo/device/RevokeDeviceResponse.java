package com.example.tokendevicedemo.device;

public record RevokeDeviceResponse(
        String deviceId,
        boolean revoked,
        String message
) {
}
