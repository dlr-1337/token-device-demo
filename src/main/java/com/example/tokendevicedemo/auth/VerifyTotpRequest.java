package com.example.tokendevicedemo.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record VerifyTotpRequest(
        @NotBlank String username,
        @NotBlank String deviceId,
        @NotBlank @Pattern(regexp = "\\d{6}", message = "O codigo TOTP deve ter 6 digitos.") String code,
        boolean trustDevice
) {
}
