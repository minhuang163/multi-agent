package com.huangmin.agentscope.agent;

import com.alibaba.nacos.api.PropertyKeyConst;
import com.alibaba.nacos.api.ai.AiFactory;
import com.alibaba.nacos.api.ai.AiService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import io.a2a.client.config.ClientConfig;
import io.a2a.spec.AgentCard;
import io.agentscope.core.a2a.agent.A2aAgent;
import io.agentscope.core.a2a.agent.A2aAgentConfig;
import io.agentscope.core.a2a.agent.card.WellKnownAgentCardResolver;
import io.agentscope.core.nacos.a2a.discovery.NacosAgentCardResolver;
import io.agentscope.core.tool.Toolkit;
import io.agentscope.core.tool.subagent.SubAgentConfig;
import io.agentscope.core.tool.subagent.SubAgentProvider;
import io.agentscope.core.tool.subagent.SubAgentTool;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 动态 SubAgent 注册工具类。
 *
 * <p>提供灵活的方式来注册远程 SubAgent，支持：
 * <ul>
 *     <li>单个 SubAgent 注册</li>
 *     <li>批量 SubAgent 注册</li>
 *     <li>配置化的 SubAgent 注册</li>
 *     <li>Nacos 服务发现注册</li>
 * </ul>
 *
 * <p>使用示例：
 * <pre>
 * DynamicSubAgentRegistrar registrar = new DynamicSubAgentRegistrar();
 * registrar.registerSubAgent(toolkit, "book_flight_agent", "http://127.0.0.1:18612", "订票助手...");
 * </pre>
 */
public class DynamicSubAgentRegistrar {

    private static final Logger log = LoggerFactory.getLogger(DynamicSubAgentRegistrar.class);

    private static final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 从端点批量注册 SubAgent。
     *
     * <p>调用远程 Agent 的 {@code /.well-known/subagent-tools.json} 端点获取工具列表，
     * 并自动注册到本地 Toolkit。
     *
     * @param toolkit Toolkit 实例
     * @param baseUrl 远程 Agent 基础 URL
     */
    public static void registerSubAgentFromEndpoint(Toolkit toolkit, String baseUrl) {
        String endpoint = baseUrl + "/.well-known/subagent-tools.json";
        log.info("尝试从端点动态注册 SubAgent: {}", endpoint);
        HttpResponse<String> response;
        try (HttpClient client = HttpClient.newHttpClient()) {
            HttpRequest request = HttpRequest.newBuilder().uri(URI.create(endpoint)).GET().build();

            response = client.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (Exception e) {
            log.warn("创建 HttpClient 或发送请求失败: {}", e.getMessage());
            return;
        }
        try {
            if (200 == response.statusCode()) {
                Map<String, Object> result =
                        objectMapper.readValue(
                                response.body(), new TypeReference<Map<String, Object>>() {});

                List<Map<String, Object>> tools = (List<Map<String, Object>>) result.get("tools");
                if (tools != null) {
                    for (Map<String, Object> tool : tools) {
                        String toolName = (String) tool.get("toolName");
                        String description = (String) tool.get("description");
                        String agentName = (String) tool.get("agentName");

                        if (toolName != null && description != null) {
                            SubAgentProvider<A2aAgent> provider =
                                    () ->
                                            A2aAgent.builder()
                                                    .name(
                                                            agentName != null
                                                                    ? agentName
                                                                    : "subagent")
                                                    .agentCardResolver(
                                                            WellKnownAgentCardResolver.builder()
                                                                    .baseUrl(baseUrl)
                                                                    .build())
                                                    .a2aAgentConfig(A2aAgentConfig.builder().clientConfig(ClientConfig.builder().setStreaming(false).build()).build())
                                                    .build();

                            SubAgentConfig config =
                                    SubAgentConfig.builder()
                                            .toolName(toolName)
                                            .description(description)
                                            .build();

                            toolkit.registerAgentTool(new SubAgentTool(provider, config));
                            log.info("成功注册动态 SubAgent: toolName={}, baseUrl={}", toolName, baseUrl);
                        }
                    }
                }
            } else {
                log.warn("获取 SubAgent 工具定义失败: status={}", response.statusCode());
            }
        } catch (Exception e) {
            log.warn("动态注册 SubAgent 失败: {}", e.getMessage());
        }
    }

    /**
     * 注册单个 SubAgent。
     *
     * @param toolkit Toolkit 实例
     * @param toolName 工具名称
     * @param agentUrl 远程 Agent URL
     * @param description 工具描述
     */
    public void registerSubAgent(
            Toolkit toolkit, String toolName, String agentUrl, String description) {
        registerSubAgent(toolkit, toolName, agentUrl, description, null);
    }

    /**
     * 注册单个 SubAgent（带额外配置）。
     *
     * @param toolkit Toolkit 实例
     * @param toolName 工具名称
     * @param agentUrl 远程 Agent URL
     * @param description 工具描述
     * @param enableMethods 启用的方法列表（null 表示全部启用）
     */
    public void registerSubAgent(
            Toolkit toolkit,
            String toolName,
            String agentUrl,
            String description,
            List<String> enableMethods) {
        validateParameters(toolkit, toolName, agentUrl);

        SubAgentProvider<A2aAgent> provider = createProvider(agentUrl);
        SubAgentConfig config = createConfig(toolName, description, enableMethods);

        toolkit.registerAgentTool(new SubAgentTool(provider, config));
        log.info(
                "SubAgent registered: toolName={}, agentUrl={}, enableMethods={}",
                toolName,
                agentUrl,
                enableMethods);
    }

    /**
     * 通过 Nacos 服务发现注册 SubAgent（完整参数）。
     *
     * <p>注册前会主动探测 Nacos 上是否存在目标 Agent 的 AgentCard：
     * 探测成功才注册 SubAgent 工具并返回 {@code true}；Agent 不存在或探测失败时不注册，
     * 返回 {@code false}，调用方可据此回退到本地实现，避免“注册成功但调用时失败”的假注册。
     *
     * @param toolkit Toolkit 实例
     * @param toolName 工具名称
     * @param serviceName Nacos 服务名称
     * @param nacosServerAddr Nacos 服务器地址
     * @param namespace Nacos 命名空间
     * @param description 工具描述
     * @param enableMethods 启用的方法列表
     * @return true - 探测到 AgentCard 且注册成功；false - Agent 不存在或注册失败
     */
    public static boolean registerSubAgentFromNacos(
            Toolkit toolkit,
            String toolName,
            String serviceName,
            String nacosServerAddr,
            String namespace,
            String description,
            List<String> enableMethods) {
        if (toolkit == null) {
            throw new IllegalArgumentException("Toolkit cannot be null");
        }
        if (toolName == null || toolName.isBlank()) {
            throw new IllegalArgumentException("Tool name cannot be blank");
        }
        if (serviceName == null || serviceName.isBlank()) {
            throw new IllegalArgumentException("Service name cannot be blank");
        }
        if (nacosServerAddr == null || nacosServerAddr.isBlank()) {
            throw new IllegalArgumentException("Nacos server address cannot be blank");
        }

        Properties properties = new Properties();
        properties.put(PropertyKeyConst.SERVER_ADDR, nacosServerAddr);
        properties.put(PropertyKeyConst.NAMESPACE, namespace);
        AiService a2aService = null;
        try {
            a2aService = AiFactory.createAiService(properties);
            NacosAgentCardResolver cardResolver = new NacosAgentCardResolver(a2aService);

            // 主动探测 AgentCard，不存在则回退，由调用方决定兜底策略
            if (probeAgentCard(cardResolver, serviceName) == null) {
                shutdownQuietly(a2aService);
                return false;
            }

            SubAgentProvider<A2aAgent> provider =
                    () ->
                            A2aAgent.builder()
                                    .name(serviceName)
                                    .agentCardResolver(cardResolver)
                                    .build();

            SubAgentConfig config = createConfig(toolName, description, enableMethods);

            toolkit.registerAgentTool(new SubAgentTool(provider, config));
            log.info(
                    "SubAgent registered via Nacos: toolName={}, serviceName={}, nacosServer={},"
                            + " namespace={}",
                    toolName,
                    serviceName,
                    nacosServerAddr,
                    namespace);
            return true;
        } catch (Exception e) {
            log.warn("Failed to register SubAgent via Nacos: {}", e.getMessage());
            shutdownQuietly(a2aService);
            return false;
        }
    }

    /**
     * 主动探测 Nacos 上目标 Agent 的 AgentCard。
     *
     * @param cardResolver Nacos AgentCard 解析器
     * @param serviceName Nacos 服务名称
     * @return AgentCard 实例；不存在或查询失败时返回 null
     */
    private static AgentCard probeAgentCard(NacosAgentCardResolver cardResolver, String serviceName) {
        try {
            AgentCard agentCard = cardResolver.getAgentCard(serviceName);
            if (agentCard == null) {
                log.warn("Nacos 上未找到 Agent 的 AgentCard: serviceName={}", serviceName);
            }
            return agentCard;
        } catch (Exception e) {
            log.warn("探测 AgentCard 失败: serviceName={}, error={}", serviceName, e.getMessage());
            return null;
        }
    }

    /**
     * 安静关闭 Nacos AiService，释放 gRPC 连接与后台线程。
     *
     * @param aiService Nacos AiService 实例，可为 null
     */
    private static void shutdownQuietly(AiService aiService) {
        if (aiService == null) {
            return;
        }
        try {
            aiService.shutdown();
        } catch (Exception e) {
            log.debug("关闭 Nacos AiService 失败: {}", e.getMessage());
        }
    }

    /**
     * 批量注册 SubAgent。
     *
     * @param toolkit Toolkit 实例
     * @param subAgents SubAgent 配置列表
     */
    public void registerSubAgents(Toolkit toolkit, List<SubAgentRegistration> subAgents) {
        if (subAgents == null || subAgents.isEmpty()) {
            log.debug("No SubAgents to register");
            return;
        }

        int registered = 0;
        for (SubAgentRegistration subAgent : subAgents) {
            if (subAgent.enabled()) {
                try {
                    registerSubAgent(
                            toolkit,
                            subAgent.toolName(),
                            subAgent.agentUrl(),
                            subAgent.description(),
                            subAgent.enableMethods());
                    registered++;
                } catch (Exception e) {
                    log.warn("Failed to register SubAgent: {}", subAgent.toolName(), e);
                }
            }
        }
        log.info(
                "Batch registered {} SubAgents (total: {}, enabled: {})",
                registered,
                subAgents.size(),
                registered);
    }

    /**
     * 从 Map 配置注册 SubAgent。
     *
     * @param toolkit Toolkit 实例
     * @param configMap 配置 Map，key 为工具名称，value 为配置信息
     */
    public void registerFromMap(Toolkit toolkit, Map<String, Object> configMap) {
        if (configMap == null || configMap.isEmpty()) {
            log.debug("No SubAgent config map provided");
            return;
        }

        for (Map.Entry<String, Object> entry : configMap.entrySet()) {
            String toolName = entry.getKey();
            Object value = entry.getValue();

            if (value instanceof Map) {
                @SuppressWarnings("unchecked")
                Map<String, Object> subConfig = (Map<String, Object>) value;
                boolean enabled = Boolean.TRUE.equals(subConfig.get("enabled"));
                if (!enabled) {
                    continue;
                }

                String agentUrl = (String) subConfig.get("url");
                String description = (String) subConfig.get("description");

                if (agentUrl != null && !agentUrl.isBlank()) {
                    registerSubAgent(toolkit, toolName, agentUrl, description);
                }
            }
        }
    }

    /**
     * 创建 SubAgentProvider。
     *
     * @param agentUrl 远程 Agent URL
     * @return SubAgentProvider
     */
    public SubAgentProvider<A2aAgent> createProvider(String agentUrl) {
        return () ->
                A2aAgent.builder()
                        .name(extractAgentName(agentUrl))
                        .agentCardResolver(
                                WellKnownAgentCardResolver.builder().baseUrl(agentUrl).build())
                        .build();
    }

    /**
     * 创建 SubAgentConfig。
     *
     * @param toolName 工具名称
     * @param description 工具描述
     * @param enableMethods 启用的方法列表（当前版本暂不支持，保留参数便于未来扩展）
     * @return SubAgentConfig
     */
    public static SubAgentConfig createConfig(
            String toolName, String description, List<String> enableMethods) {
        SubAgentConfig.Builder builder = SubAgentConfig.builder().toolName(toolName);

        if (description != null && !description.isBlank()) {
            builder.description(description);
        }

        if (enableMethods != null && !enableMethods.isEmpty()) {
            log.debug(
                    "SubAgentConfig: toolName={}, enableMethods={} (当前版本暂不支持方法过滤)",
                    toolName,
                    enableMethods);
        }

        return builder.build();
    }

    /**
     * 验证注册参数。
     *
     * @param toolkit Toolkit 实例
     * @param toolName 工具名称
     * @param agentUrl 远程 Agent URL
     * @throws IllegalArgumentException 参数验证失败时抛出
     */
    private void validateParameters(Toolkit toolkit, String toolName, String agentUrl) {
        if (toolkit == null) {
            throw new IllegalArgumentException("Toolkit cannot be null");
        }
        if (toolName == null || toolName.isBlank()) {
            throw new IllegalArgumentException("Tool name cannot be blank");
        }
        if (agentUrl == null || agentUrl.isBlank()) {
            throw new IllegalArgumentException("Agent URL cannot be blank");
        }
    }

    /**
     * 从 URL 提取 Agent 名称。
     *
     * @param url Agent URL
     * @return Agent 名称
     */
    private String extractAgentName(String url) {
        try {
            String host = url.replace("http://", "").replace("https://", "");
            int colonIndex = host.indexOf(':');
            int slashIndex = host.indexOf('/');
            int endIndex = colonIndex > 0 && colonIndex < slashIndex ? colonIndex : slashIndex;
            if (endIndex > 0) {
                return host.substring(0, endIndex);
            }
            return host;
        } catch (Exception e) {
            return "remote-agentscope";
        }
    }

    /**
     * SubAgent 注册配置记录。
     *
     * @param toolName 工具名称
     * @param agentUrl 远程 Agent URL
     * @param description 工具描述
     * @param enabled 是否启用
     * @param enableMethods 启用的方法列表
     */
    public record SubAgentRegistration(
            String toolName,
            String agentUrl,
            String description,
            boolean enabled,
            List<String> enableMethods) {

        /**
         * 创建 SubAgentRegistration 构建器。
         *
         * @param toolName 工具名称
         * @param agentUrl 远程 Agent URL
         * @return Builder
         */
        public static Builder builder(String toolName, String agentUrl) {
            return new Builder(toolName, agentUrl);
        }

        /**
         * 构建器类。
         */
        public static class Builder {
            private final String toolName;
            private final String agentUrl;
            private String description = "";
            private boolean enabled = true;
            private List<String> enableMethods = null;

            public Builder(String toolName, String agentUrl) {
                this.toolName = toolName;
                this.agentUrl = agentUrl;
            }

            public Builder description(String description) {
                this.description = description;
                return this;
            }

            public Builder enabled(boolean enabled) {
                this.enabled = enabled;
                return this;
            }

            public Builder enableMethods(List<String> enableMethods) {
                this.enableMethods = enableMethods;
                return this;
            }

            public SubAgentRegistration build() {
                return new SubAgentRegistration(
                        toolName, agentUrl, description, enabled, enableMethods);
            }
        }
    }
}
