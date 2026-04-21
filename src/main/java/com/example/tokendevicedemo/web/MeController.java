package com.example.tokendevicedemo.web;

import com.example.tokendevicedemo.security.JwtAuthentication;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class MeController {

    @GetMapping("/api/me")
    public MeResponse me(Authentication authentication) {
        JwtAuthentication jwt = (JwtAuthentication) authentication.getPrincipal();
        return new MeResponse(
                jwt.username(),
                "totp",
                jwt.deviceId(),
                jwt.issuedAt().toString(),
                jwt.expiresAt().toString(),
                "Voce acessou uma rota protegida usando JWT."
        );
    }

    public record MeResponse(
            String username,
            String authenticatedBy,
            String deviceId,
            String jwtIssuedAt,
            String jwtExpiresAt,
            String message
    ) {
    }
}
