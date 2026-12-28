package com.buildingcare.security;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Arrays;
import java.util.List;

@Component
public class ClientIpResolver {

    private final List<String> trustedProxies;

    public ClientIpResolver(
            @Value("${app.security.trusted-proxies:127.0.0.1,::1,0:0:0:0:0:0:0:1,10.0.0.0/8,172.16.0.0/12,192.168.0.0/16}")
            String trustedProxiesRaw) {
        this.trustedProxies = Arrays.stream(trustedProxiesRaw.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }

    public String resolve(HttpServletRequest request) {
        if (request == null) {
            return "unknown";
        }
        String remoteAddr = normalizeIp(request.getRemoteAddr());
        if (!isTrustedProxy(remoteAddr)) {
            return remoteAddr;
        }
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded == null || forwarded.isBlank()) {
            return remoteAddr;
        }
        String[] hops = forwarded.split(",");
        for (int i = hops.length - 1; i >= 0; i--) {
            String candidate = normalizeIp(hops[i]);
            if (!candidate.isEmpty() && !isTrustedProxy(candidate)) {
                return candidate;
            }
        }
        return remoteAddr;
    }

    private boolean isTrustedProxy(String ip) {
        if (ip == null || ip.isEmpty()) {
            return false;
        }
        for (String rule : trustedProxies) {
            if (matchesRule(ip, rule)) {
                return true;
            }
        }
        return false;
    }

    private static boolean matchesRule(String ip, String rule) {
        if (ip.equalsIgnoreCase(rule)) {
            return true;
        }
        int slash = rule.indexOf('/');
        if (slash <= 0) {
            return false;
        }
        try {
            InetAddress target = InetAddress.getByName(ip);
            InetAddress network = InetAddress.getByName(rule.substring(0, slash));
            int prefixLen = Integer.parseInt(rule.substring(slash + 1));
            byte[] targetBytes = target.getAddress();
            byte[] netBytes = network.getAddress();
            if (targetBytes.length != netBytes.length) {
                return false;
            }
            int fullBytes = prefixLen / 8;
            int remBits = prefixLen % 8;
            for (int i = 0; i < fullBytes; i++) {
                if (targetBytes[i] != netBytes[i]) {
                    return false;
                }
            }
            if (remBits > 0) {
                int mask = (0xFF << (8 - remBits)) & 0xFF;
                return (targetBytes[fullBytes] & mask) == (netBytes[fullBytes] & mask);
            }
            return true;
        } catch (UnknownHostException | NumberFormatException ex) {
            return false;
        }
    }

    private static String normalizeIp(String raw) {
        return raw == null ? "" : raw.trim();
    }
}
