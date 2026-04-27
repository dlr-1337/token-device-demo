package com.example.tokendevicedemo.totp;

import java.nio.ByteBuffer;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Service;

@Service
public class TotpService {

    static final int TIME_STEP_SECONDS = 30;
    static final int DIGITS = 6;
    private static final int[] POWERS_OF_TEN = {1, 10, 100, 1_000, 10_000, 100_000, 1_000_000};

    private final Base32Service base32Service;

    public TotpService(Base32Service base32Service) {
        this.base32Service = base32Service;
    }

    public long currentTimeStep() {
        // TOTP troca o contador do HOTP por uma janela de tempo de 30 segundos.
        return System.currentTimeMillis() / 1000 / TIME_STEP_SECONDS;
    }

    public VerificationResult verify(String secretBase32, String code) {
        if (code == null || !code.matches("\\d{6}")) {
            return new VerificationResult(false, null);
        }

        long currentStep = currentTimeStep();
        // A tolerancia de +/-1 janela reduz falhas por pequena diferenca de relogio.
        for (long step = currentStep - 1; step <= currentStep + 1; step++) {
            String expected = generateCode(secretBase32, step);
            if (constantTimeEquals(expected, code)) {
                return new VerificationResult(true, step);
            }
        }

        return new VerificationResult(false, null);
    }

    public String generateCurrentCodeForTests(String secretBase32) {
        return generateCode(secretBase32, currentTimeStep());
    }

    private String generateCode(String secretBase32, long timeStep) {
        try {
            byte[] key = base32Service.decode(secretBase32);
            byte[] counter = ByteBuffer.allocate(Long.BYTES).putLong(timeStep).array();

            // TOTP expira porque o HOTP e calculado sobre uma janela de tempo curta.
            Mac mac = Mac.getInstance("HmacSHA1");
            mac.init(new SecretKeySpec(key, "HmacSHA1"));
            byte[] hash = mac.doFinal(counter);

            // Truncamento dinamico da RFC 4226: escolhe 4 bytes dentro do HMAC.
            int offset = hash[hash.length - 1] & 0x0F;
            int binary = ((hash[offset] & 0x7F) << 24)
                    | ((hash[offset + 1] & 0xFF) << 16)
                    | ((hash[offset + 2] & 0xFF) << 8)
                    | (hash[offset + 3] & 0xFF);

            int otp = binary % POWERS_OF_TEN[DIGITS];
            return String.format("%0" + DIGITS + "d", otp);
        } catch (NoSuchAlgorithmException | InvalidKeyException ex) {
            throw new IllegalStateException("Falha ao calcular TOTP.", ex);
        }
    }

    private boolean constantTimeEquals(String expected, String actual) {
        // Evita que o tempo de comparacao entregue qual prefixo do codigo estava correto.
        if (actual == null || expected.length() != actual.length()) {
            return false;
        }

        int diff = 0;
        for (int i = 0; i < expected.length(); i++) {
            diff |= expected.charAt(i) ^ actual.charAt(i);
        }
        return diff == 0;
    }

    public record VerificationResult(boolean valid, Long timeStep) {
    }
}
