package com.huangmin.agentscope.config.properties;

import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.stereotype.Component;

/**
 * SubAgent 列表配置属性类。
 *
 * <p>通过 YAML 列表统一管理所有远端 SubAgent，消除硬编码耦合。
 * 新增 SubAgent 只需在配置文件中添加一条记录，无需修改 Java 代码。
 *
 * <p>配置示例：
 * <pre>
 * sub-agents:
 *   - name: flight-booking-agentscope
 *     tool-name: book_flight
 *     description: 搜索航班、预订机票
 *     discovery-type: nacos
 *     service-name: flight-booking-agentscope
 *   - name: qa-agentscope
 *     tool-name: query_knowledge
 *     description: 查询知识库文档
 *     discovery-type: url
 *     url: http://127.0.0.1:18610
 * </pre>
 */
@Component
@RefreshScope
@ConfigurationProperties(prefix = "sub-agents")
public class SubAgentProperties {

    private List<SubAgentConfig> agents = new ArrayList<>();

    public List<SubAgentConfig> getAgents() {
        return agents;
    }

    public void setAgents(List<SubAgentConfig> agents) {
        this.agents = agents;
    }

    /**
     * 单个 SubAgent 配置。
     */
    public static class SubAgentConfig {

        /** Agent 名称（用于日志和标识） */
        private String name;

        /** 注册到 Toolkit 的工具名称（LLM 调用时使用） */
        private String toolName;

        /** 工具描述（会出现在 LLM 的 system prompt 中） */
        private String description;

        /** 是否启用 */
        private boolean enabled = true;

        /** 发现类型：nacos 或 url */
        private String discoveryType = "nacos";

        /** Nacos 上的服务名称（discovery-type=nacos 时使用） */
        private String serviceName;

        /** Agent URL（discovery-type=url 时使用） */
        private String url;

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public String getToolName() {
            return toolName;
        }

        public void setToolName(String toolName) {
            this.toolName = toolName;
        }

        public String getDescription() {
            return description;
        }

        public void setDescription(String description) {
            this.description = description;
        }

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public String getDiscoveryType() {
            return discoveryType;
        }

        public void setDiscoveryType(String discoveryType) {
            this.discoveryType = discoveryType;
        }

        public String getServiceName() {
            return serviceName;
        }

        public void setServiceName(String serviceName) {
            this.serviceName = serviceName;
        }

        public String getUrl() {
            return url;
        }

        public void setUrl(String url) {
            this.url = url;
        }

        public boolean isNacosDiscovery() {
            return "nacos".equalsIgnoreCase(discoveryType);
        }
    }
}