package com.example.tokendevicedemo.device;

import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/devices")
public class DeviceController {

    private final DeviceService deviceService;

    public DeviceController(DeviceService deviceService) {
        this.deviceService = deviceService;
    }

    @PostMapping("/enroll")
    public EnrollDeviceResponse enroll(@Valid @RequestBody EnrollDeviceRequest request) {
        return deviceService.enroll(request.username(), request.deviceName());
    }

    @GetMapping
    public List<DeviceView> listDevices() {
        return deviceService.listDevices();
    }

    @PostMapping("/{deviceId}/revoke")
    public RevokeDeviceResponse revoke(@PathVariable String deviceId) {
        return deviceService.revoke(deviceId);
    }
}
