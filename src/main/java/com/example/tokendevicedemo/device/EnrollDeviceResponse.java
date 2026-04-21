package com.example.tokendevicedemo.device;

public record EnrollDeviceResponse(
        String username,
        String deviceId,
        String deviceName,
        String secretBase32,
        String otpauthUri,
        String qrCodeDataUri,
        String message
) {
}
