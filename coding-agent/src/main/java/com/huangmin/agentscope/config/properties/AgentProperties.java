package com.huangmin.agentscope.config.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;


/**
 * Agent 配置属性类。
 *
 * <p>集中管理 Agent 相关配置，替代分散的 @Value 注解。
 */
@ConfigurationProperties(prefix = "agent")
public class AgentProperties {

    /** 工作区根路径 */
    private String workspace = ".agentscope/workspace";

    /** Agent 名称 */
    private String name = "coding-agent";

    /** Agent 描述 */
    private String description = "编码助手";

    /** 系统提示 */
    private String systemPrompt;

    /** 最大迭代次数 */
    private int maxIters = 3;

    /** 工具执行超时时间（秒） */
    private int toolTimeoutSeconds = 30;

    public String getWorkspace() {
        return workspace;
    }
    public String getName() {
        return name;
    }

    public void setWorkspace(String workspace) {
        this.workspace = workspace;
    }
    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getSystemPrompt() {
        return systemPrompt;
    }
    public void setSystemPrompt(String systemPrompt) {
        this.systemPrompt = systemPrompt;
    }
    public int getMaxIters() {
        return maxIters;
    }

    public void setMaxIters(int maxIters) {
        this.maxIters = maxIters;
    }

    public int getToolTimeoutSeconds() {
        return toolTimeoutSeconds;
    }

    public void setToolTimeoutSeconds(int toolTimeoutSeconds) {
        this.toolTimeoutSeconds = toolTimeoutSeconds;
    }
}
