package com.example.springai.function;

import com.example.springai.service.DeviceService;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.function.FunctionToolCallback;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 设备控制工具配置。
 *
 * 将设备操作封装为 Spring AI ToolCallback，供模型调用。
 */
@Configuration
public class DeviceFunction {

    private static final Logger log = LoggerFactory.getLogger(DeviceFunction.class);

    /**
     * 设置设备音量。
     */
    @Bean("setDeviceVolume")
    public ToolCallback setDeviceVolume(DeviceService deviceService) {
        return FunctionToolCallback.builder("setDeviceVolume", (VolumeRequest request) -> {
            // 运行到这里，说明大模型第一次回复的不是普通文本，
            // 而是选择了 setDeviceVolume 工具，并生成了下面两个参数。
            log.info("[链路-3 ToolCallback] 大模型选择 setDeviceVolume 工具，mac={}，volume={}",
                    request.mac(), request.volume());

            boolean success = deviceService.setVolume(request.mac(), request.volume());

            VolumeResponse response;
            if (success) {
                response = new VolumeResponse(
                        true,
                        "已成功将设备 " + request.mac() + " 的音量设置为 " + request.volume() + "%",
                        request.mac(),
                        request.volume()
                );
            } else {
                String message = deviceService.exists(request.mac())
                        ? "设置失败，请检查音量值是否在 0-100 范围内"
                        : "未找到设备 " + request.mac();
                response = new VolumeResponse(
                        false,
                        message,
                        request.mac(),
                        null
                );
            }

            // 这个对象会被序列化后交回大模型，让模型生成最终回复。
            log.info("[链路-5 ToolCallback] 工具执行完成，返回给大模型的结果={}", response);
            return response;
        })
                .description("设置智能设备的音量，需要设备 MAC 地址和 0-100 的目标音量。")
                .inputType(VolumeRequest.class)
                .build();
    }

    /**
     * 查询设备音量。
     */
    @Bean("getDeviceVolume")
    public ToolCallback getDeviceVolume(DeviceService deviceService) {
        return FunctionToolCallback.builder("getDeviceVolume", (QueryRequest request) -> {
            log.info("[链路-3 ToolCallback] 大模型选择 getDeviceVolume 工具，mac={}", request.mac());

            Integer volume = deviceService.getVolume(request.mac());

            QueryResponse response;
            if (volume != null) {
                response = new QueryResponse(
                        true,
                        "设备 " + request.mac() + " 的当前音量为 " + volume + "%",
                        request.mac(),
                        volume
                );
            } else {
                response = new QueryResponse(
                        false,
                        "未找到设备 " + request.mac() + "，请检查 MAC 地址是否正确",
                        request.mac(),
                        null
                );
            }

            log.info("[链路-5 ToolCallback] 工具执行完成，返回给大模型的结果={}", response);
            return response;
        })
                .description("查询智能设备的当前音量，需要设备 MAC 地址。")
                .inputType(QueryRequest.class)
                .build();
    }

    public record VolumeRequest(String mac, Integer volume) {}

    public record VolumeResponse(boolean success, String message, String mac, Integer volume) {}

    public record QueryRequest(String mac) {}

    public record QueryResponse(boolean success, String message, String mac, Integer volume) {}
}
