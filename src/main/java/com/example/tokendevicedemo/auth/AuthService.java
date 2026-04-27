package com.example.tokendevicedemo.auth;

import com.example.tokendevicedemo.device.DeviceRecord;
import com.example.tokendevicedemo.device.DeviceService;
import com.example.tokendevicedemo.security.JwtService;
import com.example.tokendevicedemo.totp.TotpService;
import com.example.tokendevicedemo.user.DemoUserService;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private final DemoUserService demoUserService;
    private final DeviceService deviceService;
    private final TotpService totpService;
    private final JwtService jwtService;

    public AuthService(
            DemoUserService demoUserService,
            DeviceService deviceService,
            TotpService totpService,
            JwtService jwtService
    ) {
        this.demoUserService = demoUserService;
        this.deviceService = deviceService;
        this.totpService = totpService;
        this.jwtService = jwtService;
    }

    public VerifyTotpResponse verifyTotp(VerifyTotpRequest request) {
        // A ordem das validacoes deixa claro onde a autenticacao pode falhar.
        demoUserService.requireDemoUser(request.username());

        DeviceRecord device = deviceService.requireDevice(request.deviceId());
        if (!device.getUsername().equals(request.username())) {
            throw new IllegalArgumentException("Dispositivo nao pertence ao usuario informado.");
        }
        if (device.isRevoked()) {
            throw new IllegalArgumentException("Dispositivo revogado. Codigos futuros desse autenticador serao rejeitados.");
        }

        // O servidor recalcula o TOTP esperado a partir do segredo salvo no dispositivo.
        TotpService.VerificationResult result = totpService.verify(device.getSecretBase32(), request.code());
        if (!result.valid()) {
            throw new IllegalArgumentException("Codigo invalido, expirado, reutilizado ou dispositivo revogado.");
        }

        // Evita replay: um codigo ja aceito nao deve abrir outra sessao na mesma janela.
        if (result.timeStep().equals(device.getLastUsedTimeStep())) {
            throw new IllegalArgumentException("Este codigo TOTP ja foi usado nesta janela de 30 segundos.");
        }

        device.markTimeStepUsed(result.timeStep());
        // Depois da prova de posse do dispositivo, o JWT representa a sessao autenticada.
        String jwt = jwtService.generateToken(request.username(), request.deviceId());
        return new VerifyTotpResponse(
                jwt,
                "Bearer",
                jwtService.getExpirationSeconds(),
                "TOTP validado. JWT emitido com sucesso."
        );
    }
}
