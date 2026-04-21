package com.example.tokendevicedemo.device;

import java.time.Instant;

public record DeviceView(
        String deviceId,
        String username,
        String deviceName,
        Instant createdAt,
        boolean revoked,
        Long lastUsedTimeStep
) {
    static DeviceView from(DeviceRecord device) {
        return new DeviceView(
                device.getDeviceId(),
                device.getUsername(),
                device.getDeviceName(),
                device.getCreatedAt(),
                device.isRevoked(),
                device.getLastUsedTimeStep()
        );
    }
}
