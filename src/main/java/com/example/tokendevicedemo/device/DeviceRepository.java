package com.example.tokendevicedemo.device;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Repository;

@Repository
public class DeviceRepository {

    private final ConcurrentHashMap<String, DeviceRecord> devices = new ConcurrentHashMap<>();

    public DeviceRecord save(DeviceRecord device) {
        devices.put(device.getDeviceId(), device);
        return device;
    }

    public Optional<DeviceRecord> findById(String deviceId) {
        return Optional.ofNullable(devices.get(deviceId));
    }

    public List<DeviceRecord> findAll() {
        return devices.values().stream()
                .sorted(Comparator.comparing(DeviceRecord::getCreatedAt))
                .toList();
    }
}
