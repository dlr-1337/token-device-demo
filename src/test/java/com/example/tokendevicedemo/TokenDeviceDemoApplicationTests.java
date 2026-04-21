package com.example.tokendevicedemo;

import com.example.tokendevicedemo.security.JwtService;
import com.example.tokendevicedemo.totp.TotpService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import javax.crypto.SecretKey;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class TokenDeviceDemoApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private TotpService totpService;

    @Autowired
    private JwtService jwtService;

    @Value("${token-demo.jwt-secret-base64}")
    private String jwtSecretBase64;

    @Value("${token-demo.issuer}")
    private String issuer;

    @Test
    void enrollmentReturnsSecretOtpAuthUriAndQrCode() throws Exception {
        JsonNode enrollment = enrollDevice();

        assertThat(enrollment.get("username").asText()).isEqualTo("otavio");
        assertThat(enrollment.get("deviceId").asText()).isNotBlank();
        assertThat(enrollment.get("secretBase32").asText()).isNotBlank();
        assertThat(enrollment.get("otpauthUri").asText())
                .startsWith("otpauth://totp/TokenDemo%3Aotavio")
                .contains("algorithm=SHA1")
                .contains("digits=6")
                .contains("period=30");
        assertThat(enrollment.get("qrCodeDataUri").asText()).startsWith("data:image/png;base64,");
    }

    @Test
    void validTotpGeneratesJwtAndCanAccessMe() throws Exception {
        JsonNode enrollment = enrollDevice();
        JsonNode auth = verifyTotp(enrollment);

        String token = auth.get("accessToken").asText();
        assertThat(token).isNotBlank();

        mockMvc.perform(get("/api/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("otavio"))
                .andExpect(jsonPath("$.authenticatedBy").value("totp"))
                .andExpect(jsonPath("$.deviceId").value(enrollment.get("deviceId").asText()));
    }

    @Test
    void wrongTotpIsRejected() throws Exception {
        JsonNode enrollment = enrollDevice();

        mockMvc.perform(post("/api/auth/verify-totp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "otavio",
                                  "deviceId": "%s",
                                  "code": "000000",
                                  "trustDevice": true
                                }
                                """.formatted(enrollment.get("deviceId").asText())))
                .andExpect(status().isBadRequest());
    }

    @Test
    void reusedTotpTimeStepIsRejected() throws Exception {
        JsonNode enrollment = enrollDevice();
        String code = totpService.generateCurrentCodeForTests(enrollment.get("secretBase32").asText());

        mockMvc.perform(post("/api/auth/verify-totp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(verifyBody(enrollment.get("deviceId").asText(), code)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/auth/verify-totp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(verifyBody(enrollment.get("deviceId").asText(), code)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Este codigo TOTP ja foi usado nesta janela de 30 segundos."));
    }

    @Test
    void revokedDeviceCannotAuthenticateAgain() throws Exception {
        JsonNode enrollment = enrollDevice();
        String token = jwtService.generateToken("otavio", enrollment.get("deviceId").asText());

        mockMvc.perform(post("/api/devices/{deviceId}/revoke", enrollment.get("deviceId").asText())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.revoked").value(true));

        String code = totpService.generateCurrentCodeForTests(enrollment.get("secretBase32").asText());
        mockMvc.perform(post("/api/auth/verify-totp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(verifyBody(enrollment.get("deviceId").asText(), code)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Dispositivo revogado. Codigos futuros desse autenticador serao rejeitados."));
    }

    @Test
    void protectedDeviceRoutesRequireJwt() throws Exception {
        mockMvc.perform(get("/api/devices"))
                .andExpect(status().isUnauthorized());

        JsonNode enrollment = enrollDevice();
        String token = jwtService.generateToken("otavio", enrollment.get("deviceId").asText());

        mockMvc.perform(get("/api/devices")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].deviceId").exists());
    }

    @Test
    void invalidOrExpiredJwtReceivesUnauthorized() throws Exception {
        mockMvc.perform(get("/api/me"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/me")
                        .header("Authorization", "Bearer invalid-token"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/me")
                        .header("Authorization", "Bearer " + expiredToken()))
                .andExpect(status().isUnauthorized());
    }

    private JsonNode enrollDevice() throws Exception {
        String response = mockMvc.perform(post("/api/devices/enroll")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "otavio",
                                  "deviceName": "Celular do Otavio"
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        return objectMapper.readTree(response);
    }

    private JsonNode verifyTotp(JsonNode enrollment) throws Exception {
        String code = totpService.generateCurrentCodeForTests(enrollment.get("secretBase32").asText());
        String response = mockMvc.perform(post("/api/auth/verify-totp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(verifyBody(enrollment.get("deviceId").asText(), code)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresInSeconds").value(600))
                .andReturn()
                .getResponse()
                .getContentAsString();

        return objectMapper.readTree(response);
    }

    private String verifyBody(String deviceId, String code) {
        return """
                {
                  "username": "otavio",
                  "deviceId": "%s",
                  "code": "%s",
                  "trustDevice": true
                }
                """.formatted(deviceId, code);
    }

    private String expiredToken() {
        SecretKey key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(jwtSecretBase64));
        Instant now = Instant.now();
        return Jwts.builder()
                .issuer(issuer)
                .subject("otavio")
                .claim("device_id", "expired-device")
                .claim("amr", List.of("totp"))
                .issuedAt(Date.from(now.minusSeconds(900)))
                .expiration(Date.from(now.minusSeconds(30)))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }
}
