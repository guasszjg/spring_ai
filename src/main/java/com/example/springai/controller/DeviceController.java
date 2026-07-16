package com.example.springai.controller;

import com.example.springai.service.DeviceService;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 设备控制器
 *
 * 提供设备管理相关的 REST API 接口
 */
@RestController
@RequestMapping("/device")
@CrossOrigin(origins = "*")
public class DeviceController {

    private final DeviceService deviceService;

    public DeviceController(DeviceService deviceService) {
        this.deviceService = deviceService;
    }

    /**
     * 设置设备音量
     *
     * @param request 包含 MAC 地址和音量值的请求体
     * @return 设置结果
     */
    @PostMapping("/volume")
    public Map<String, Object> setVolume(@RequestBody VolumeRequest request) {
        boolean success = deviceService.setVolume(request.mac(), request.volume());
        if (success) {
            return Map.of(
                    "success", true,
                    "message", "音量设置成功",
                    "mac", request.mac(),
                    "volume", request.volume()
            );
        } else {
            String message = deviceService.exists(request.mac())
                    ? "音量设置失败，请检查音量值是否在 0-100 范围内"
                    : "未找到设备 " + request.mac();
            return Map.of(
                    "success", false,
                    "message", message,
                    "mac", request.mac()
            );
        }
    }

    /**
     * 获取设备当前音量
     *
     * @param mac 设备 MAC 地址
     * @return 当前音量值
     */
    @GetMapping("/volume")
    public Map<String, Object> getVolume(@RequestParam String mac) {
        Integer volume = deviceService.getVolume(mac);
        if (volume != null) {
            return Map.of(
                    "success", true,
                    "mac", mac,
                    "volume", volume
            );
        } else {
            return Map.of(
                    "success", false,
                    "message", "设备未找到",
                    "mac", mac
            );
        }
    }

    /**
     * 获取所有在线设备
     *
     * @return 设备列表
     */
    @GetMapping("/list")
    public Map<String, Object> listDevices() {
        return Map.of(
                "success", true,
                "devices", deviceService.getAllDevices()
        );
    }

    /**
     * 音量设置请求记录
     */
    public record VolumeRequest(
            String mac,
            Integer volume
    ) {}
}
