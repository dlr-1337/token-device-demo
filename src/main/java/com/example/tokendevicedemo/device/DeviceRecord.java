package com.example.tokendevicedemo.device;

import java.time.Instant;

public class DeviceRecord {

    private final String deviceId;
    private final String username;
    private final String deviceName;
    private final String secretBase32;
    private final Instant createdAt;
    private boolean revoked;
    private Long lastUsedTimeStep;

    public DeviceRecord(String deviceId, String username, String deviceName, String secretBase32, Instant createdAt) {
        this.deviceId = deviceId;
        this.username = username;
        this.deviceName = deviceName;
        this.secretBase32 = secretBase32;
        this.createdAt = createdAt;
        this.revoked = false;
    }

    public String getDeviceId() {
        return deviceId;
    }

    public String getUsername() {
        return username;
    }

    public String getDeviceName() {
        return deviceName;
    }

    public String getSecretBase32() {
        return secretBase32;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public boolean isRevoked() {
        return revoked;
    }

    public Long getLastUsedTimeStep() {
        return lastUsedTimeStep;
    }

    public void revoke() {
        // Revogar dispositivo e importante quando o autenticador foi perdido ou nao deve mais autenticar.
        this.revoked = true;
    }

    public void markTimeStepUsed(long timeStep) {
        // Impede replay: o mesmo TOTP nao deve abrir mais de uma sessao na mesma janela.
        this.lastUsedTimeStep = timeStep;
    }
}
