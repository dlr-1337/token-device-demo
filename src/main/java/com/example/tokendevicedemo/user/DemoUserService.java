package com.example.tokendevicedemo.user;

import org.springframework.stereotype.Service;

@Service
public class DemoUserService {

    public static final String DEMO_USERNAME = "otavio";

    public void requireDemoUser(String username) {
        if (!DEMO_USERNAME.equals(username)) {
            throw new IllegalArgumentException("Conta didatica invalida. Use o usuario fixo: otavio.");
        }
    }
}
