package com.huangmin.agentscope.config.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Token 优化配置属性类。
 *
 * <p>集中管理 Token 使用相关的优化配置，确保 Token 少而精地发送给大模型。
 */
@ConfigurationProperties(prefix = "token")
public class TokenProperties {

    /** 是否启用 Token 优化 */
    private boolean optimizationEnabled = true;

    /** 最大历史消息数（保留最近的 N 条） */
    private int maxHistoryMessages = 10;

    /** 单条消息最大长度（字符数），超过则截断 */
    private int maxMessageLength = 500;

    /** 预估的总 Token 限制（历史消息 + 系统提示词） */
    private int estimatedTotalTokens = 1500;

    /** 是否启用请求缓存 */
    private boolean cacheEnabled = true;

    /** 缓存 TTL（分钟） */
    private int cacheTtlMinutes = 5;

    /** 是否启用消息摘要（对长对话进行摘要） */
    private boolean summarizationEnabled = false;

    /** 触发摘要的消息数量阈值 */
    private int summarizationThreshold = 20;

    public boolean isOptimizationEnabled() {
        return optimizationEnabled;
    }

    public void setOptimizationEnabled(boolean optimizationEnabled) {
        this.optimizationEnabled = optimizationEnabled;
    }

    public int getMaxHistoryMessages() {
        return maxHistoryMessages;
    }

    public void setMaxHistoryMessages(int maxHistoryMessages) {
        this.maxHistoryMessages = maxHistoryMessages;
    }

    public int getMaxMessageLength() {
        return maxMessageLength;
    }

    public void setMaxMessageLength(int maxMessageLength) {
        this.maxMessageLength = maxMessageLength;
    }

    public int getEstimatedTotalTokens() {
        return estimatedTotalTokens;
    }

    public void setEstimatedTotalTokens(int estimatedTotalTokens) {
        this.estimatedTotalTokens = estimatedTotalTokens;
    }

    public boolean isCacheEnabled() {
        return cacheEnabled;
    }

    public void setCacheEnabled(boolean cacheEnabled) {
        this.cacheEnabled = cacheEnabled;
    }

    public int getCacheTtlMinutes() {
        return cacheTtlMinutes;
    }

    public void setCacheTtlMinutes(int cacheTtlMinutes) {
        this.cacheTtlMinutes = cacheTtlMinutes;
    }

    public boolean isSummarizationEnabled() {
        return summarizationEnabled;
    }

    public void setSummarizationEnabled(boolean summarizationEnabled) {
        this.summarizationEnabled = summarizationEnabled;
    }

    public int getSummarizationThreshold() {
        return summarizationThreshold;
    }

    public void setSummarizationThreshold(int summarizationThreshold) {
        this.summarizationThreshold = summarizationThreshold;
    }
}
