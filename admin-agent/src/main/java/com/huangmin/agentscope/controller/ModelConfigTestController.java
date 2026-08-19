package com.huangmin.agentscope.controller;

import com.huangmin.agentscope.config.properties.LlmProperties;
import io.agentscope.harness.agent.HarnessAgent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.cloud.context.refresh.ContextRefresher;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * 模型配置测试 Controller。
 *
 * <p>用于本地测试 @RefreshScope 动态刷新机制，支持：
 * <ul>
 *   <li>查看当前模型配置</li>
 *   <li>手动触发配置刷新</li>
 *   <li>模拟配置变更（写入本地配置文件后刷新）</li>
 * </ul>
 *
 * <p>测试步骤：
 * <pre>
 * 1. 启动应用
 * 2. GET /admin/model/config 查看当前配置
 * 3. 修改 application.yml 中的 llm.* 配置
 * 4. POST /admin/model/refresh 触发刷新（或 POST /actuator/refresh）
 * 5. GET /admin/model/config 确认配置已更新
 * </pre>
 */
@RestController
@RequestMapping("/admin/model")
public class ModelConfigTestController {

    private static final Logger log = LoggerFactory.getLogger(ModelConfigTestController.class);

    private final ObjectProvider<LlmProperties> llmPropertiesProvider;
    private final ObjectProvider<HarnessAgent> agentProvider;
    private final ContextRefresher contextRefresher;

    public ModelConfigTestController(
            ObjectProvider<LlmProperties> llmPropertiesProvider,
            ObjectProvider<HarnessAgent> agentProvider,
            ContextRefresher contextRefresher) {
        this.llmPropertiesProvider = llmPropertiesProvider;
        this.agentProvider = agentProvider;
        this.contextRefresher = contextRefresher;
    }

    /**
     * 查看当前模型配置。
     *
     * @return 当前模型配置信息
     */
    @GetMapping("/config")
    public ResponseEntity<Map<String, Object>> getCurrentConfig() {
        LlmProperties props = llmPropertiesProvider.getIfAvailable();
        HarnessAgent agent = agentProvider.getIfAvailable();

        Map<String, Object> result = new HashMap<>();
        result.put("timestamp", LocalDateTime.now().toString());

        if (props != null) {
            Map<String, Object> llmConfig = new HashMap<>();
            llmConfig.put("provider", props.getProvider());
            llmConfig.put("modelName", props.getModelName());
            llmConfig.put("baseUrl", props.getBaseUrl());
            llmConfig.put("apiKey", maskApiKey(props.getApiKey()));
            llmConfig.put("stream", props.isStream());
            llmConfig.put("endpointPath", props.getEndpointPath());
            llmConfig.put("maxTokens", props.getMaxTokens());
            llmConfig.put("temperature", props.getTemperature());
            result.put("llm", llmConfig);
        } else {
            result.put("llm", "LlmProperties not available");
        }

        if (agent != null) {
            Map<String, Object> agentInfo = new HashMap<>();
            agentInfo.put("name", agent.getName());
            agentInfo.put("description", agent.getDescription());
            result.put("agent", agentInfo);
        } else {
            result.put("agent", "HarnessAgent not available");
        }

        return ResponseEntity.ok(result);
    }

    /**
     * 手动触发配置刷新（模拟 Nacos 配置变更）。
     *
     * <p>此方法会销毁所有 @RefreshScope Bean 并使用最新配置重新创建。
     * 如果要测试 Nacos 动态刷新，请先在 Nacos 控制台修改配置，
     * 或者修改本地 application.yml 后调用此接口。
     *
     * @return 刷新结果
     */
    @PostMapping("/refresh")
    public ResponseEntity<Map<String, Object>> refreshConfig() {
        log.info("[ModelRefresh] 手动触发配置刷新...");

        Map<String, Object> result = new HashMap<>();
        result.put("timestamp", LocalDateTime.now().toString());

        try {
            // 记录刷新前的配置
            LlmProperties beforeRefresh = llmPropertiesProvider.getIfAvailable();
            String beforeModel = beforeRefresh != null ? beforeRefresh.getModelName() : "N/A";

            // 触发刷新
            contextRefresher.refresh();

            // 获取刷新后的配置
            LlmProperties afterRefresh = llmPropertiesProvider.getIfAvailable();
            String afterModel = afterRefresh != null ? afterRefresh.getModelName() : "N/A";

            result.put("success", true);
            result.put("message", "配置刷新成功");
            result.put("beforeModel", beforeModel);
            result.put("afterModel", afterModel);

            if (!beforeModel.equals(afterModel)) {
                result.put("modelChanged", true);
                log.info("[ModelRefresh] 模型已切换: {} -> {}", beforeModel, afterModel);
            } else {
                result.put("modelChanged", false);
                log.info("[ModelRefresh] 模型未变更（可能配置未修改）");
            }

        } catch (Exception e) {
            log.error("[ModelRefresh] 配置刷新失败", e);
            result.put("success", false);
            result.put("message", "配置刷新失败: " + e.getMessage());
        }

        return ResponseEntity.ok(result);
    }

    /**
     * 快速切换模型（仅用于本地测试，直接修改内存中的配置）。
     *
     * <p>注意：此方法修改的是临时配置，重启应用后会恢复。
     * 正式环境请通过 Nacos 配置中心修改。
     *
     * @param request 模型切换请求
     * @return 切换结果
     */
    @PostMapping("/switch")
    public ResponseEntity<Map<String, Object>> switchModel(
            @RequestBody SwitchModelRequest request) {
        log.info("[ModelSwitch] 切换模型请求: {}", request);

        Map<String, Object> result = new HashMap<>();
        result.put("timestamp", LocalDateTime.now().toString());

        try {
            // 通过 System.setProperty 模拟配置变更
            // 这样可以在不修改文件的情况下触发刷新
            if (request.getModelName() != null) {
                System.setProperty("llm.model-name", request.getModelName());
            }
            if (request.getApiKey() != null) {
                System.setProperty("llm.api-key", request.getApiKey());
            }
            if (request.getBaseUrl() != null) {
                System.setProperty("llm.base-url", request.getBaseUrl());
            }
            if (request.getProvider() != null) {
                System.setProperty("llm.provider", request.getProvider());
            }
            if (request.getMaxTokens() != null) {
                System.setProperty("llm.max-tokens", String.valueOf(request.getMaxTokens()));
            }
            if (request.getTemperature() != null) {
                System.setProperty("llm.temperature", String.valueOf(request.getTemperature()));
            }
            if (request.getStream() != null) {
                System.setProperty("llm.stream", String.valueOf(request.getStream()));
            }

            // 触发刷新
            contextRefresher.refresh();

            LlmProperties afterRefresh = llmPropertiesProvider.getIfAvailable();
            result.put("success", true);
            result.put("message", "模型切换成功（临时，重启后恢复）");

            if (afterRefresh != null) {
                Map<String, Object> currentConfig = new HashMap<>();
                currentConfig.put("provider", afterRefresh.getProvider());
                currentConfig.put("modelName", afterRefresh.getModelName());
                currentConfig.put("baseUrl", afterRefresh.getBaseUrl());
                currentConfig.put("maxTokens", afterRefresh.getMaxTokens());
                currentConfig.put("temperature", afterRefresh.getTemperature());
                currentConfig.put("stream", afterRefresh.isStream());
                result.put("currentConfig", currentConfig);
            }

        } catch (Exception e) {
            log.error("[ModelSwitch] 模型切换失败", e);
            result.put("success", false);
            result.put("message", "模型切换失败: " + e.getMessage());
        }

        return ResponseEntity.ok(result);
    }

    /**
     * 掩码 API Key，只显示前8位和后4位。
     */
    private String maskApiKey(String apiKey) {
        if (apiKey == null || apiKey.isEmpty()) {
            return "N/A";
        }
        if (apiKey.length() <= 12) {
            return apiKey.substring(0, 4) + "****";
        }
        return apiKey.substring(0, 8) + "****" + apiKey.substring(apiKey.length() - 4);
    }

    /**
     * 模型切换请求 DTO。
     */
    public static class SwitchModelRequest {
        private String modelName;
        private String apiKey;
        private String baseUrl;
        private String provider;
        private Integer maxTokens;
        private Double temperature;
        private Boolean stream;

        public String getModelName() {
            return modelName;
        }

        public void setModelName(String modelName) {
            this.modelName = modelName;
        }

        public String getApiKey() {
            return apiKey;
        }

        public void setApiKey(String apiKey) {
            this.apiKey = apiKey;
        }

        public String getBaseUrl() {
            return baseUrl;
        }

        public void setBaseUrl(String baseUrl) {
            this.baseUrl = baseUrl;
        }

        public String getProvider() {
            return provider;
        }

        public void setProvider(String provider) {
            this.provider = provider;
        }

        public Integer getMaxTokens() {
            return maxTokens;
        }

        public void setMaxTokens(Integer maxTokens) {
            this.maxTokens = maxTokens;
        }

        public Double getTemperature() {
            return temperature;
        }

        public void setTemperature(Double temperature) {
            this.temperature = temperature;
        }

        public Boolean getStream() {
            return stream;
        }

        public void setStream(Boolean stream) {
            this.stream = stream;
        }
    }
}
