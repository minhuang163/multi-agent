package com.huangmin.agentscope.config;

import com.huangmin.agentscope.config.formatter.SafeGLMFormatter;
import com.huangmin.agentscope.config.properties.AgentProperties;
import com.huangmin.agentscope.config.properties.LlmProperties;
import com.huangmin.agentscope.config.properties.RedisProperties;
import com.huangmin.agentscope.middleware.AgentReasoningLoggingMiddleware;
import com.huangmin.agentscope.middleware.ApprovalStore;
import com.huangmin.agentscope.middleware.PermissionAuditMiddleware;
import com.huangmin.agentscope.middleware.PermissionEnforcementMiddleware;
import com.huangmin.agentscope.permission.DynamicPermissionProvider;
import com.huangmin.agentscope.permission.PathPermissionChecker;
import com.huangmin.agentscope.tool.AsyncFileReader;
import com.huangmin.agentscope.tool.FileOperationTool;
import com.huangmin.agentscope.tool.LuceneSearchTool;
import com.huangmin.agentscope.tool.PDFReaderTool;
import com.huangmin.agentscope.tool.ToolGroupConfig;
import com.huangmin.agentscope.tool.VectorStoreTool;
import io.agentscope.core.model.GenerateOptions;
import io.agentscope.core.model.Model;
import io.agentscope.core.model.ModelRegistry;
import io.agentscope.core.tool.ToolGroup;
import io.agentscope.core.tool.Toolkit;
import io.agentscope.extensions.model.openai.OpenAIChatModel;
import io.agentscope.extensions.model.openai.formatter.OpenAIMultiAgentFormatter;
import io.agentscope.extensions.redis.RedisDistributedStore;
import io.agentscope.harness.agent.DistributedStore;
import io.agentscope.harness.agent.HarnessAgent;
import io.agentscope.harness.agent.IsolationScope;
import io.agentscope.harness.agent.memory.compaction.CompactionConfig;
import io.agentscope.harness.agent.memory.compaction.ToolResultEvictionConfig;
import io.agentscope.harness.agent.sandbox.impl.docker.DockerFilesystemSpec;
import io.agentscope.harness.agent.subagent.SubagentDeclaration;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.ScopedProxyMode;
import redis.clients.jedis.JedisPooled;

@Configuration
public class AgentConfig {

    private static final Logger logger = LoggerFactory.getLogger(AgentConfig.class);

    private final VectorStoreTool vectorStoreTool;
    private final LuceneSearchTool searchTool;
    private final PathPermissionChecker pathPermissionChecker;
    private final LlmProperties llmProperties;
    private final RedisProperties redisProperties;
    private final AgentProperties agentConfig;
    private final DynamicPermissionProvider dynamicPermissionProvider;
    private final ApprovalStore approvalStore;

    public AgentConfig(VectorStoreTool vectorStoreTool, LuceneSearchTool searchTool,
                       PathPermissionChecker pathPermissionChecker, LlmProperties llmProperties,
                       RedisProperties redisProperties, AgentProperties agentConfig,
                       DynamicPermissionProvider dynamicPermissionProvider,
                       ApprovalStore approvalStore) {
        this.vectorStoreTool = vectorStoreTool;
        this.searchTool = searchTool;
        this.pathPermissionChecker = pathPermissionChecker;
        this.llmProperties = llmProperties;
        this.redisProperties = redisProperties;
        this.agentConfig = agentConfig;
        this.dynamicPermissionProvider = dynamicPermissionProvider;
        this.approvalStore = approvalStore;
    }

    @Bean
    public Toolkit toolkit() {
        Toolkit toolkit = new Toolkit();
        toolkit.registerTool(searchTool);
        toolkit.registerTool(new AsyncFileReader());
        toolkit.registerTool(new PDFReaderTool());
        toolkit.registerTool(new FileOperationTool());
        toolkit.registerTool(vectorStoreTool);
        toolkit.registerTool(new FileOperationTool(pathPermissionChecker));

        for (var entry : ToolGroupConfig.getAllGroupTools().entrySet()) {
            String groupName = entry.getKey();
            Set<String> tools = entry.getValue();
            toolkit.createToolGroup(groupName, groupName + " group", true);
            ToolGroup group = toolkit.getToolGroup(groupName);
            for (String tool : tools) {
                group.addTool(tool);
            }
            logger.info("Created tool group '{}' with tools: {}", groupName, tools);
        }

        logger.info("Registered tools: searchTool, readerTool, pdfReaderTool, vectorStoreTool, fileOperationTool");
        return toolkit;
    }

    @Bean
    public DistributedStore distributedStore() {
        JedisPooled jedisPooled = new JedisPooled("redis://" + redisProperties.getHost() + ":" + redisProperties.getPort());
        return RedisDistributedStore.fromJedis(jedisPooled);
    }

    @Bean
    @Primary
    public HarnessAgent harnessAgent(Model model, Toolkit toolkit, DistributedStore stateStore) {
        registerModelFactory();

        Path workspace = Paths.get(agentConfig.getWorkspace());

        SubagentDeclaration docReader =
                SubagentDeclaration.builder()
                        .name("doc_reader")
                        .description("文档检索。当需要查找文档内容时调用。")
                        .inlineAgentsBody(
                                """
                                你是一个高效的文档助手。请先使用 searchFiles 定位文件：
                                - 如果是PDF文件（.pdf扩展名），使用 readPdf 工具读取内容
                                - 如果是其他文本文件，使用 readFilesParallel 并行获取内容
                                """)
                        .build();

        HarnessAgent.Builder agentBuilder =
                HarnessAgent.builder()
                        .name(agentConfig.getName())
                        .sysPrompt(agentConfig.getSystemPrompt())
                        .toolkit(toolkit)
                        .subagent(docReader)
                        .workspace(workspace)
                        .distributedStore(stateStore);

        boolean dockerAvailable = isDockerAvailable();
        if (dockerAvailable) {
            agentBuilder.filesystem(
                    new DockerFilesystemSpec()
                            .image("python:3.12-slim")
                            .isolationScope(IsolationScope.USER));
        } else {
            logger.info("Using local filesystem instead of Docker sandbox");
        }

        HarnessAgent agent =
                agentBuilder
                        .model(model)
                        .compaction(
                                CompactionConfig.builder()
                                        .triggerMessages(50)
                                        .keepMessages(20)
                                        .build())
                        .toolResultEviction(ToolResultEvictionConfig.defaults())
                        .middlewares(List.of(
                                new AgentReasoningLoggingMiddleware(),
                                new PermissionAuditMiddleware(),
                                new PermissionEnforcementMiddleware(dynamicPermissionProvider, approvalStore)))
                        .permissionContext(dynamicPermissionProvider.getAllowAllContext())
                        .maxIters(5)
                        .build();

        logger.info("HarnessAgent singleton initialized successfully with {} model", llmProperties.getModelName());
        return agent;
    }

    private void registerModelFactory() {
        ModelRegistry.registerFactory(
                "openai:.+",
                modelId -> {
                    logger.info("ModelRegistry factory: resolving model with llmProperties (modelName={}, baseUrl={})",
                            llmProperties.getModelName(), llmProperties.getBaseUrl());
                    GenerateOptions generateOptions =
                            GenerateOptions.builder()
                                    .maxTokens(llmProperties.getMaxTokens())
                                    .temperature(llmProperties.getTemperature())
                                    .build();
                    OpenAIMultiAgentFormatter formatter;
                    if (llmProperties.getModelName().toLowerCase().contains("glm")) {
                        formatter = new SafeGLMFormatter();
                    } else {
                        formatter = new OpenAIMultiAgentFormatter();
                    }
                    return OpenAIChatModel.builder()
                            .apiKey(llmProperties.getApiKey())
                            .baseUrl(llmProperties.getBaseUrl())
                            .modelName(llmProperties.getModelName())
                            .stream(llmProperties.isStream())
                            .endpointPath(llmProperties.getEndpointPath())
                            .formatter(formatter)
                            .generateOptions(generateOptions)
                            .build();
                });
    }

    private boolean isDockerAvailable() {
        String os = System.getProperty("os.name").toLowerCase();
        if (os.contains("win")) {
            logger.warn("Windows environment detected, skipping Docker sandbox due to command line length limitations");
            return false;
        }
        try {
            Process process = Runtime.getRuntime().exec("docker info");
            int exitCode = process.waitFor();
            if (exitCode == 0) {
                logger.info("Docker daemon is running, enabling security sandbox");
                return true;
            } else {
                logger.warn("Docker daemon is not available, running without security sandbox");
                return false;
            }
        } catch (Exception e) {
            logger.warn("Failed to check Docker availability: {}", e.getMessage());
            return false;
        }
    }
}