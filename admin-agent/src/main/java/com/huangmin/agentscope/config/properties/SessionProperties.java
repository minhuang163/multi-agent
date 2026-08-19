package com.huangmin.agentscope.config.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 会话管理配置属性类。
 *
 * <p>集中管理会话相关配置，包括会话超时时间、历史消息保留数量等。
 */
@ConfigurationProperties(prefix = "session")
public class SessionProperties {

    /** 会话超时时间（分钟） */
    private int timeoutMinutes = 30;

    /** 最大保留历史消息数 */
    private int maxHistorySize = 20;

    /** 是否启用会话持久化 */
    private boolean persistenceEnabled = true;

    public int getTimeoutMinutes() {
        return timeoutMinutes;
    }

    public void setTimeoutMinutes(int timeoutMinutes) {
        this.timeoutMinutes = timeoutMinutes;
    }

    public int getMaxHistorySize() {
        return maxHistorySize;
    }

    public void setMaxHistorySize(int maxHistorySize) {
        this.maxHistorySize = maxHistorySize;
    }

    public boolean isPersistenceEnabled() {
        return persistenceEnabled;
    }

    public void setPersistenceEnabled(boolean persistenceEnabled) {
        this.persistenceEnabled = persistenceEnabled;
    }
}
