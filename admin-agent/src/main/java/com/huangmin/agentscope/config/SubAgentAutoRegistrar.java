package com.huangmin.agentscope.config;

import com.huangmin.agentscope.agent.DynamicSubAgentRegistrar;
import com.huangmin.agentscope.nacos.a2a.config.properties.AgentNacosProperties;
import com.huangmin.agentscope.config.properties.SubAgentProperties;
import com.huangmin.agentscope.config.properties.SubAgentProperties.SubAgentConfig;
import io.agentscope.core.tool.Toolkit;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * SubAgent 自动注册器。
 *
 * <p>根据 {@link SubAgentProperties} 配置列表，自动从 Nacos 或 URL 发现并注册远端 Agent。
 * 消除逐个硬编码注册的耦合问题，新增 SubAgent 只需修改 YAML 配置。
 *
 * <p>同时提供工具列表生成方法，用于动态构建 LLM system prompt。
 */
@Component
public class SubAgentAutoRegistrar {

    private static final Logger log = LoggerFactory.getLogger(SubAgentAutoRegistrar.class);

    private final SubAgentProperties subAgentProperties;
    private final AgentNacosProperties nacosProperties;

    /** 注册成功的工具信息（用于生成 system prompt） */
    private final List<ToolInfo> registeredTools = new ArrayList<>();

    public SubAgentAutoRegistrar(
            SubAgentProperties subAgentProperties, AgentNacosProperties nacosProperties) {
        this.subAgentProperties = subAgentProperties;
        this.nacosProperties = nacosProperties;
    }

    /**
     * 根据配置自动注册所有启用的 SubAgent。
     *
     * @param toolkit 目标 Toolkit
     * @return 注册成功的工具信息列表
     */
    public List<ToolInfo> registerAll(Toolkit toolkit) {
        registeredTools.clear();

        for (SubAgentConfig config : subAgentProperties.getAgents()) {
            if (!config.isEnabled()) {
                log.info("SubAgent 已禁用，跳过: {}", config.getName());
                continue;
            }

            boolean success = registerOne(toolkit, config);
            if (success) {
                registeredTools.add(
                        new ToolInfo(
                                config.getToolName(),
                                config.getDescription(),
                                config.getName()));
            }
        }

        log.info(
                "SubAgent 自动注册完成: 配置总数={}, 注册成功={}",
                subAgentProperties.getAgents().size(),
                registeredTools.size());
        return registeredTools;
    }

    private boolean registerOne(Toolkit toolkit, SubAgentConfig config) {
        try {
            if (config.isNacosDiscovery()) {
                return DynamicSubAgentRegistrar.registerSubAgentFromNacos(
                        toolkit,
                        config.getToolName(),
                        config.getServiceName(),
                        nacosProperties.getServerAddr(),
                        nacosProperties.getNamespace(),
                        config.getDescription(),
                        null);
            } else {
                DynamicSubAgentRegistrar.registerSubAgentFromEndpoint(
                        toolkit, config.getUrl());
                log.info(
                        "通过 URL 注册 SubAgent: name={}, toolName={}, url={}",
                        config.getName(),
                        config.getToolName(),
                        config.getUrl());
                return true;
            }
        } catch (Exception e) {
            log.warn(
                    "注册 SubAgent 失败: name={}, toolName={}, error={}",
                    config.getName(),
                    config.getToolName(),
                    e.getMessage());
            return false;
        }
    }

    /**
     * 根据已注册的工具列表生成 LLM system prompt 中的工具描述部分。
     *
     * @param registeredTools 注册成功的工具列表
     * @return 工具描述文本
     */
    public String generateToolPrompt(List<ToolInfo> registeredTools) {
        if (registeredTools.isEmpty()) {
            return "";
        }

        StringBuilder sb = new StringBuilder();
        sb.append("## 可用工具（必须使用工具获取数据，不能凭空猜测）\n");

        int index = 1;
        for (ToolInfo tool : registeredTools) {
            sb.append(index++)
                    .append(". ")
                    .append(tool.toolName())
                    .append(" - ")
                    .append(tool.description())
                    .append("\n");
        }
        return sb.toString();
    }

    /**
     * 获取当前注册成功的工具列表。
     */
    public List<ToolInfo> getRegisteredTools() {
        return List.copyOf(registeredTools);
    }

    /**
     * 工具信息记录。
     */
    public record ToolInfo(String toolName, String description, String agentName) {}
}