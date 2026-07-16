package com.example.springai.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 设备服务
 *
 * 模拟设备管理，使用内存存储设备状态
 */
@Service
public class DeviceService {

    private static final Logger log = LoggerFactory.getLogger(DeviceService.class);

    // 模拟设备存储：MAC -> 设备信息
    private final Map<String, DeviceInfo> devices = new ConcurrentHashMap<>();

    public DeviceService() {
        // 初始化一些模拟设备
        devices.put("123456", new DeviceInfo("123456", "智能音箱 A", 50));
        devices.put("789012", new DeviceInfo("789012", "智能音箱 B", 30));
        devices.put("345678", new DeviceInfo("345678", "智能电视 C", 70));
    }

    /**
     * 设置设备音量
     *
     * @param mac    设备 MAC 地址
     * @param volume 音量值 (0-100)
     * @return 是否设置成功
     */
    public boolean setVolume(String mac, Integer volume) {
        log.info("[链路-4 DeviceService] 准备修改内存中的设备状态，mac={}，目标音量={}", mac, volume);

        if (mac == null || volume == null) {
            log.warn("[链路-4 DeviceService] 设置失败：mac 或 volume 为空");
            return false;
        }

        // 音量范围校验
        if (volume < 0 || volume > 100) {
            log.warn("[链路-4 DeviceService] 设置失败：音量 {} 超出 0-100 范围", volume);
            return false;
        }

        DeviceInfo device = devices.get(mac);
        if (device == null) {
            log.warn("[链路-4 DeviceService] 设置失败：未找到设备，mac={}", mac);
            return false;
        }

        Integer oldVolume = device.getVolume();
        device.setVolume(volume);
        log.info("[链路-4 DeviceService] 状态修改成功，mac={}，原音量={}，新音量={}",
                mac, oldVolume, volume);
        return true;
    }

    /**
     * 判断设备是否存在。
     *
     * @param mac 设备 MAC 地址
     * @return 设备是否存在
     */
    public boolean exists(String mac) {
        return mac != null && devices.containsKey(mac);
    }

    /**
     * 获取设备当前音量
     *
     * @param mac 设备 MAC 地址
     * @return 音量值，设备不存在返回 null
     */
    public Integer getVolume(String mac) {
        DeviceInfo device = devices.get(mac);
        return device != null ? device.getVolume() : null;
    }

    /**
     * 获取所有设备信息
     *
     * @return 设备信息列表
     */
    public List<Map<String, Object>> getAllDevices() {
        List<Map<String, Object>> result = new ArrayList<>();
        for (DeviceInfo device : devices.values()) {
            Map<String, Object> info = new HashMap<>();
            info.put("mac", device.getMac());
            info.put("name", device.getName());
            info.put("volume", device.getVolume());
            info.put("online", true);
            result.add(info);
        }
        return result;
    }

    /**
     * 设备信息内部类
     */
    private static class DeviceInfo {
        private final String mac;
        private final String name;
        private Integer volume;

        public DeviceInfo(String mac, String name, Integer volume) {
            this.mac = mac;
            this.name = name;
            this.volume = volume;
        }

        public String getMac() {
            return mac;
        }

        public String getName() {
            return name;
        }

        public Integer getVolume() {
            return volume;
        }

        public void setVolume(Integer volume) {
            this.volume = volume;
        }
    }
}
