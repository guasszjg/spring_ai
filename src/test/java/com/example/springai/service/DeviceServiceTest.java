package com.example.springai.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DeviceServiceTest {

    @Test
    void shouldRejectUnknownDeviceWithoutCreatingIt() {
        DeviceService service = new DeviceService();

        assertFalse(service.setVolume("2343333", 90));
        assertFalse(service.exists("2343333"));
        assertNull(service.getVolume("2343333"));
    }

    @Test
    void shouldStillSetVolumeForKnownDevice() {
        DeviceService service = new DeviceService();

        assertTrue(service.setVolume("123456", 30));
        assertTrue(service.exists("123456"));
    }
}
