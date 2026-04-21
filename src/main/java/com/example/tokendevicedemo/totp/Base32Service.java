package com.example.tokendevicedemo.totp;

import java.security.SecureRandom;
import org.apache.commons.codec.binary.Base32;
import org.springframework.stereotype.Service;

@Service
public class Base32Service {

    private final SecureRandom secureRandom = new SecureRandom();
    private final Base32 base32 = new Base32();

    public String generateSecret() {
        byte[] secret = new byte[20];
        secureRandom.nextBytes(secret);
        return base32.encodeToString(secret).replace("=", "");
    }

    public byte[] decode(String secretBase32) {
        return base32.decode(secretBase32);
    }
}
