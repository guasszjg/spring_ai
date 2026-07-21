package com.example.springai.service;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.DatagramSocket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.util.Comparator;
import java.util.Optional;

/**
 * 为手机扫码分享生成可从局域网访问的服务地址。
 */
@Service
public class ShareAddressService {

    private final String configuredBaseUrl;

    public ShareAddressService(@Value("${app.share.base-url:}") String configuredBaseUrl) {
        this.configuredBaseUrl = configuredBaseUrl == null ? "" : configuredBaseUrl.trim();
    }

    public String resolveBaseUrl(HttpServletRequest request) {
        if (!configuredBaseUrl.isBlank()) {
            return removeTrailingSlash(configuredBaseUrl);
        }

        String requestHost = request.getServerName();
        String host = isLoopbackHost(requestHost)
                ? findPrimaryLanAddress().orElse(requestHost)
                : requestHost;
        return buildBaseUrl(request.getScheme(), host, request.getServerPort());
    }

    private Optional<String> findPrimaryLanAddress() {
        Optional<String> routedAddress = findRoutedLocalAddress();
        if (routedAddress.isPresent() && isPrivateIpv4(routedAddress.get())) {
            return routedAddress;
        }

        try {
            return NetworkInterface.networkInterfaces()
                    .filter(this::isUsableInterface)
                    .flatMap(NetworkInterface::inetAddresses)
                    .filter(Inet4Address.class::isInstance)
                    .map(InetAddress::getHostAddress)
                    .filter(this::isPrivateIpv4)
                    .min(Comparator.comparingInt(this::addressPriority));
        } catch (Exception ignored) {
            return Optional.empty();
        }
    }

    /**
     * UDP connect 不发送数据，只让操作系统选择默认路由对应的本机地址。
     */
    private Optional<String> findRoutedLocalAddress() {
        try (DatagramSocket socket = new DatagramSocket()) {
            socket.connect(new InetSocketAddress("8.8.8.8", 53));
            InetAddress address = socket.getLocalAddress();
            if (address instanceof Inet4Address && !address.isLoopbackAddress()) {
                return Optional.of(address.getHostAddress());
            }
        } catch (Exception ignored) {
            // 继续使用网卡枚举兜底。
        }
        return Optional.empty();
    }

    private boolean isUsableInterface(NetworkInterface networkInterface) {
        try {
            return networkInterface.isUp() && !networkInterface.isLoopback();
        } catch (Exception ignored) {
            return false;
        }
    }

    private boolean isPrivateIpv4(String address) {
        if (address.startsWith("10.") || address.startsWith("192.168.")) {
            return true;
        }
        if (!address.startsWith("172.")) {
            return false;
        }
        String[] parts = address.split("\\.");
        if (parts.length != 4) {
            return false;
        }
        try {
            int second = Integer.parseInt(parts[1]);
            return second >= 16 && second <= 31;
        } catch (NumberFormatException ignored) {
            return false;
        }
    }

    private int addressPriority(String address) {
        if (address.startsWith("192.168.")) {
            return 0;
        }
        if (address.startsWith("10.")) {
            return 1;
        }
        return 2;
    }

    private boolean isLoopbackHost(String host) {
        return "localhost".equalsIgnoreCase(host)
                || "127.0.0.1".equals(host)
                || "0:0:0:0:0:0:0:1".equals(host)
                || "::1".equals(host);
    }

    private String buildBaseUrl(String scheme, String host, int port) {
        boolean defaultPort = ("http".equalsIgnoreCase(scheme) && port == 80)
                || ("https".equalsIgnoreCase(scheme) && port == 443);
        return scheme + "://" + host + (defaultPort ? "" : ":" + port);
    }

    private String removeTrailingSlash(String value) {
        return value.replaceFirst("/+$", "");
    }
}
