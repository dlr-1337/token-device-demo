package com.example.tokendevicedemo.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class TotpPageController {

    @GetMapping("/totp")
    public String totpPage() {
        return "forward:/totp.html";
    }
}
