package com.example.tokendevicedemo.device;

import com.example.tokendevicedemo.totp.Base32Service;
import com.example.tokendevicedemo.totp.QrCodeService;
import com.example.tokendevicedemo.user.DemoUserService;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class DeviceService {

    private final DeviceRepository deviceRepository;
    private final DemoUserService demoUserService;
    private final Base32Service base32Service;
    private final QrCodeService qrCodeService;

    public DeviceService(
            DeviceRepository deviceRepository,
            DemoUserService demoUserService,
            Base32Service base32Service,
            QrCodeService qrCodeService
    ) {
        this.deviceRepository = deviceRepository;
        this.demoUserService = demoUserService;
        this.base32Service = base32Service;
        this.qrCodeService = qrCodeService;
    }

    public EnrollDeviceResponse enroll(String username, String deviceName) {
        // A demo aceita apenas a conta fixa para manter o foco em posse do dispositivo.
        demoUserService.requireDemoUser(username);

        // O segredo e compartilhado com o app autenticador via QR Code e tambem salvo no servidor.
        String secret = base32Service.generateSecret();
        String deviceId = UUID.randomUUID().toString();
        DeviceRecord device = new DeviceRecord(deviceId, username, deviceName, secret, Instant.now());
        deviceRepository.save(device);

        // A URI otpauth e o formato entendido por Google Authenticator, 2FAS, Authy etc.
        String otpauthUri = qrCodeService.buildOtpAuthUri(username, secret);
        String qrCodeDataUri = qrCodeService.toQrCodeDataUri(otpauthUri);

        return new EnrollDeviceResponse(
                username,
                deviceId,
                deviceName,
                secret,
                otpauthUri,
                qrCodeDataUri,
                "Escaneie o QR Code no app autenticador"
        );
    }

    public List<DeviceView> listDevices() {
        return deviceRepository.findAll().stream()
                .map(DeviceView::from)
                .toList();
    }

    public RevokeDeviceResponse revoke(String deviceId) {
        DeviceRecord device = requireDevice(deviceId);
        // Revogar bloqueia novos logins TOTP, mesmo que o app ainda gere codigos.
        device.revoke();
        return new RevokeDeviceResponse(
                device.getDeviceId(),
                device.isRevoked(),
                "Dispositivo revogado. Ele nao podera mais gerar login valido."
        );
    }

    public DeviceRecord requireDevice(String deviceId) {
        return deviceRepository.findById(deviceId)
                .orElseThrow(() -> new IllegalArgumentException("Dispositivo nao encontrado."));
    }
}
