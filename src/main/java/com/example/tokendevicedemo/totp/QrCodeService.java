package com.example.tokendevicedemo.totp;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import java.io.ByteArrayOutputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class QrCodeService {

    private final String issuer;

    public QrCodeService(@Value("${token-demo.issuer}") String issuer) {
        this.issuer = issuer;
    }

    public String buildOtpAuthUri(String username, String secretBase32) {
        // O segredo TOTP precisa ser compartilhado entre servidor e app autenticador.
        String label = urlEncode(issuer + ":" + username);
        return "otpauth://totp/" + label
                + "?secret=" + urlEncode(secretBase32)
                + "&issuer=" + urlEncode(issuer)
                + "&algorithm=SHA1"
                + "&digits=6"
                + "&period=30";
    }

    public String toQrCodeDataUri(String text) {
        try {
            // Data URI permite o frontend exibir o PNG diretamente, sem criar arquivo temporario.
            QRCodeWriter qrCodeWriter = new QRCodeWriter();
            BitMatrix matrix = qrCodeWriter.encode(text, BarcodeFormat.QR_CODE, 260, 260);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(matrix, "PNG", out);
            return "data:image/png;base64," + Base64.getEncoder().encodeToString(out.toByteArray());
        } catch (Exception ex) {
            throw new IllegalStateException("Falha ao gerar QR Code.", ex);
        }
    }

    private String urlEncode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }
}
