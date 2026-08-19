package com.huangmin.agentscope.config.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;


/**
 * Redis 配置属性类。
 *
 * <p>集中管理 Redis 相关配置，替代分散的 @Value 注解。
 */
@ConfigurationProperties(prefix = "redis")
public class RedisProperties {

    /** Redis 服务器地址 */
    private String host = "127.0.0.1";

    /** Redis 服务器端口 */
    private int port = 6379;

    /** Redis 密码 */
    private String password;

    /** Redis 数据库索引 */
    private int database = 0;

    /** 连接超时时间（毫秒） */
    private int timeoutMs = 3000;

    /** 最大连接数 */
    private int maxTotal = 8;

    /** 最大空闲连接数 */
    private int maxIdle = 4;

    /** 最小空闲连接数 */
    private int minIdle = 0;

    public String getHost() {
        return host;
    }

    public void setHost(String host) {
        this.host = host;
    }

    public int getPort() {
        return port;
    }

    public void setPort(int port) {
        this.port = port;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public int getDatabase() {
        return database;
    }

    public void setDatabase(int database) {
        this.database = database;
    }

    public int getTimeoutMs() {
        return timeoutMs;
    }

    public void setTimeoutMs(int timeoutMs) {
        this.timeoutMs = timeoutMs;
    }

    public int getMaxTotal() {
        return maxTotal;
    }

    public void setMaxTotal(int maxTotal) {
        this.maxTotal = maxTotal;
    }

    public int getMaxIdle() {
        return maxIdle;
    }

    public void setMaxIdle(int maxIdle) {
        this.maxIdle = maxIdle;
    }

    public int getMinIdle() {
        return minIdle;
    }

    public void setMinIdle(int minIdle) {
        this.minIdle = minIdle;
    }
}
