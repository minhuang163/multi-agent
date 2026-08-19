package com.huangmin.agentscope.config.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 航班 Agent 配置属性类。
 *
 * <p>集中管理远端订机票 Agent 相关配置，支持 URL 和 Nacos 两种发现方式。
 */
@ConfigurationProperties(prefix = "flight-agentscope")
public class FlightAgentProperties {

    /** Agent URL（直接连接方式） */
    private String url = "http://127.0.0.1:18612";

    /** 是否启用 */
    private boolean enabled = true;

    /** Nacos 服务名称 */
    private String serviceName = "flight-booking-agentscope";

    /** 发现类型：url 或 nacos */
    private String discoveryType = "nacos";

    public String getUrl() {
        return url;
    }

    public void setUrl(String url) {
        this.url = url;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getServiceName() {
        return serviceName;
    }

    public void setServiceName(String serviceName) {
        this.serviceName = serviceName;
    }

    public String getDiscoveryType() {
        return discoveryType;
    }

    public void setDiscoveryType(String discoveryType) {
        this.discoveryType = discoveryType;
    }

    /**
     * 判断是否使用 Nacos 服务发现。
     *
     * @return true - 使用 Nacos，false - 使用 URL
     */
    public boolean isNacosDiscovery() {
        return "nacos".equalsIgnoreCase(discoveryType);
    }
}
