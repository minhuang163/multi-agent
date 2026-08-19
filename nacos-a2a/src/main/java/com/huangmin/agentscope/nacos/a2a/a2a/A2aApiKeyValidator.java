package com.huangmin.agentscope.nacos.a2a.a2a;

import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class A2aApiKeyValidator {

    private static final Logger log = LoggerFactory.getLogger(A2aApiKeyValidator.class);

    private static final String API_KEY_HEADER = "X-Api-Key";

    @Value("${a2a.api-key:}")
    private String configuredApiKey;

    public boolean validate(Map<String, String> headers, String requestId) {
        if (configuredApiKey == null || configuredApiKey.isBlank()) {
            return true;
        }

        String providedKey = headers.get(API_KEY_HEADER);
        if (configuredApiKey.equals(providedKey)) {
            return true;
        }

        log.warn("[A2A] requestId={}, API key validation failed", requestId);
        return false;
    }

    public boolean isEnabled() {
        return configuredApiKey != null && !configuredApiKey.isBlank();
    }
}