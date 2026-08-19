package com.huangmin.agentscope.config.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.context.annotation.Configuration;

/**
 * LLM 模型配置属性类。
 *
 * <p>集中管理 LLM 模型相关配置，支持通过 Nacos 配置中心动态切换模型。
 * 使用 {@code @RefreshScope} 注解，当 Nacos 上的 llm 配置变更时，
 * Spring Cloud 会自动销毁并重新创建此 Bean，从而加载最新的配置值。
 */
@ConfigurationProperties(prefix = "llm")
@RefreshScope
public class LlmProperties {

    /** 模型提供商：openai-compatible 或 dashscope */
    private String provider = "openai-compatible";

    /** API Key */
    private String apiKey;

    /** 模型名称 */
    private String modelName = "glm-4.5-air";

    /** 基础 URL */
    private String baseUrl = "https://open.bigmodel.cn/api/paas/v4";

    /** 是否流式输出 */
    private boolean stream = true;

    /** 端点路径 */
    private String endpointPath = "/v1/chat/completions";

    /** 最大 Token 数 */
    private int maxTokens = 512;

    /** 温度参数 */
    private double temperature = 0.7;

    public String getProvider() {
        return provider;
    }

    public void setProvider(String provider) {
        this.provider = provider;
    }

    public String getApiKey() {
        return apiKey;
    }

    public void setApiKey(String apiKey) {
        this.apiKey = apiKey;
    }

    public String getModelName() {
        return modelName;
    }

    public void setModelName(String modelName) {
        this.modelName = modelName;
    }

    public String getBaseUrl() {
        return baseUrl;
    }

    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    public boolean isStream() {
        return stream;
    }

    public void setStream(boolean stream) {
        this.stream = stream;
    }

    public String getEndpointPath() {
        return endpointPath;
    }

    public void setEndpointPath(String endpointPath) {
        this.endpointPath = endpointPath;
    }

    public int getMaxTokens() {
        return maxTokens;
    }

    public void setMaxTokens(int maxTokens) {
        this.maxTokens = maxTokens;
    }

    public double getTemperature() {
        return temperature;
    }

    public void setTemperature(double temperature) {
        this.temperature = temperature;
    }
}
