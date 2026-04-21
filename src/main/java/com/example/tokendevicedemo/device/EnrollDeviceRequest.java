package com.example.tokendevicedemo.device;

import jakarta.validation.constraints.NotBlank;

public record EnrollDeviceRequest(
        @NotBlank String username,
        @NotBlank String deviceName
) {
}
