package com.example.tokendevicedemo.web;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class DemoStatusController {

    @GetMapping("/api/demo/status")
    public DemoStatus status() {
        return new DemoStatus(
                "Tokens e autenticacao por dispositivos",
                List.of(
                        "1. Vincular dispositivo",
                        "2. Escanear QR Code",
                        "3. Gerar codigo TOTP",
                        "4. Validar codigo no servidor",
                        "5. Emitir JWT",
                        "6. Usar JWT em rota protegida",
                        "7. Revogar dispositivo"
                ),
                List.of(
                        "OAuth 2.0",
                        "OpenID Connect",
                        "SSO",
                        "WebAuthn/FIDO2",
                        "Biometria",
                        "Certificados digitais"
                )
        );
    }

    public record DemoStatus(String topic, List<String> flow, List<String> notIncluded) {
    }
}
