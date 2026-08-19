package com.huangmin.agentscope.nacos.a2a.a2a;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;

@Component
public class ClientIpExtractor {

    public String extract(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (isValidIp(ip)) {
            return extractFirstIp(ip);
        }

        ip = request.getHeader("Proxy-Client-IP");
        if (isValidIp(ip)) {
            return ip.trim();
        }

        ip = request.getHeader("WL-Proxy-Client-IP");
        if (isValidIp(ip)) {
            return ip.trim();
        }

        ip = request.getHeader("X-Real-IP");
        if (isValidIp(ip)) {
            return ip.trim();
        }

        return request.getRemoteAddr();
    }

    private boolean isValidIp(String ip) {
        return ip != null && !ip.isEmpty() && !"unknown".equalsIgnoreCase(ip);
    }

    private String extractFirstIp(String ipStr) {
        if (ipStr.contains(",")) {
            String[] parts = ipStr.split(",");
            for (String part : parts) {
                String trimmed = part.trim();
                if (isValidIp(trimmed)) {
                    return trimmed;
                }
            }
        }
        return ipStr.trim();
    }
}