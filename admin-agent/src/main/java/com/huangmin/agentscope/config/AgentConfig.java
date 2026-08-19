package com.huangmin.agentscope.config;

import com.huangmin.agentscope.config.properties.*;
import com.huangmin.agentscope.tool.DaytonaCodeExecutionTool;
import io.agentscope.core.model.Model;
import io.agentscope.core.skill.AgentSkill;
import io.agentscope.core.skill.repository.mysql.MysqlSkillRepository;
import io.agentscope.core.tool.Toolkit;
import io.agentscope.core.tool.mcp.McpClientBuilder;
import io.agentscope.core.tool.mcp.McpClientWrapper;
import io.agentscope.core.tracing.OtelTracingMiddleware;
import io.agentscope.extensions.mysql.MysqlDistributedStore;
import io.agentscope.extensions.redis.RedisDistributedStore;
import io.agentscope.harness.agent.DistributedStore;
import io.agentscope.harness.agent.HarnessAgent;
import io.agentscope.harness.agent.memory.compaction.CompactionConfig;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import javax.sql.DataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import redis.clients.jedis.JedisPooled;

@Configuration
public class AgentConfig {

    private static final Logger log = LoggerFactory.getLogger(AgentConfig.class);

    private final AgentProperties agentProperties;
    private final LlmProperties llmProperties;
    private final RedisProperties redisProperties;
    private final DataSource dataSource;
    private final DaytonaProperties daytonaProperties;
    private final SubAgentAutoRegistrar subAgentAutoRegistrar;


    public AgentConfig(
            AgentProperties agentProperties,
            LlmProperties llmProperties,
            RedisProperties redisProperties,
            DaytonaProperties daytonaProperties,
            DataSource dataSource,
            SubAgentAutoRegistrar subAgentAutoRegistrar) {
        this.agentProperties = agentProperties;
        this.llmProperties = llmProperties;
        this.redisProperties = redisProperties;
        this.daytonaProperties = daytonaProperties;
        this.dataSource = dataSource;
        this.subAgentAutoRegistrar = subAgentAutoRegistrar;
    }

    @Bean
    @Primary
    public HarnessAgent agent(Model model) {
        Toolkit toolkit = new Toolkit();

        List<String> toolDescriptions = new ArrayList<>();

        if (daytonaProperties.isEnabled()
                && daytonaProperties.getApiKey() != null
                && !daytonaProperties.getApiKey().isEmpty()) {
            try {
                toolkit.registerTool(new DaytonaCodeExecutionTool(daytonaProperties));
                toolDescriptions.add(
                        "execute_code(code, language) - 在安全沙箱中执行代码，支持 Python、JavaScript、Java、Go、Shell");
                log.info(
                        "Daytona 代码执行工具已注册: controlPlaneUrl={}",
                        daytonaProperties.getControlPlaneUrl());
            } catch (Exception e) {
                log.warn("注册 Daytona 工具失败: {}", e.getMessage());
            }
        }

        try {
            McpClientWrapper mcpClient =
                    McpClientBuilder.create("open-meteo")
                            .streamableHttpTransport("https://open-meteo.caseyjhand.com/mcp")
                            .buildSync();
            List<String> enableTools = List.of("openmeteo_geocode", "openmeteo_get_forecast");
            toolkit.registration().mcpClient(mcpClient).enableTools(enableTools).apply();
            toolDescriptions.add(
                    " 获取指定城市的天气预报，包括温度、天气状况、湿度、风速等信息");
            log.info("MCP 天气工具已注册: server=open-meteo, tools={}", enableTools);
        } catch (Exception e) {
            log.warn("MCP 天气工具注册失败: {}", e.getMessage());
        }

        // 第二参数 createIfNotExist=true：自动建库建表
        MysqlSkillRepository repo = new MysqlSkillRepository(dataSource, true, true);
        List<AgentSkill> skills = repo.getAllSkills();
        // TODO 注册所有技能
        //skills.forEach(toolkit::registerSkill);

        List<SubAgentAutoRegistrar.ToolInfo> registeredSubAgents =
                subAgentAutoRegistrar.registerAll(toolkit);
        for (SubAgentAutoRegistrar.ToolInfo info : registeredSubAgents) {
            toolDescriptions.add(info.toolName() + " - " + info.description());
        }

        String today = LocalDate.now().format(DateTimeFormatter.ISO_DATE);
        String routerPrompt = buildSystemPrompt(toolDescriptions, today);
        log.info("Router Agent 系统提示已生成: {}", routerPrompt);
        JedisPooled jedisPooled = new JedisPooled("redis://"+redisProperties.getHost()+":"+redisProperties.getPort());//"redis://localhost:6379"
        RedisDistributedStore redisStore = RedisDistributedStore.fromJedis(jedisPooled);
        MysqlDistributedStore mysqlStore = MysqlDistributedStore.create(dataSource);
        DistributedStore store =
                DistributedStore.builder()
                        .agentStateStore(mysqlStore.agentStateStore())
                        .baseStore(mysqlStore.baseStore())
                        .sandboxSnapshotSpec(redisStore.sandboxSnapshotSpec())
                        .sandboxExecutionGuard(redisStore.sandboxExecutionGuard())
                        .build();

        HarnessAgent agent =
                HarnessAgent.builder()
                        .name(agentProperties.getName())
                        .description(agentProperties.getDescription())
                        .sysPrompt(routerPrompt)
                        .model(model)
                        .toolkit(toolkit)
                        .workspace(getWorkspacePath(agentProperties.getName()))
                        .distributedStore(store)
                        .compaction(
                                CompactionConfig.builder()
                                        .triggerMessages(50)
                                        .keepMessages(20)
                                        .build())
                        .maxIters(agentProperties.getMaxIters())
                        .middlewares(List.of(new OtelTracingMiddleware()))
                        .build();

        log.info(
                "Router Agent 单例实例已创建: name={}, model={}, tools=[weather-mcp]",
                agentProperties.getName(),
                llmProperties.getModelName());

        return agent;
    }

    private Path getWorkspacePath(String agentName) {
        return Paths.get(agentProperties.getWorkspace(), agentName);
    }

    /**
     * 根据已注册的工具生成 system prompt。
     *
     * <p>工具列表由内置工具（天气、代码执行）和 SubAgent 自动注册结果拼接而成，
     * 新增 SubAgent 后 prompt 自动更新，无需手动维护。
     */
    private String buildSystemPrompt(List<String> toolDescriptions, String today) {
        StringBuilder sb = new StringBuilder();
        sb.append("你是一个智能旅行规划助手。你的任务是分析用户意图，**必须调用工具**来获取数据，然后用自然语言总结结果。\n\n");
        sb.append("## 可用工具（必须使用工具获取数据，不能凭空猜测）\n");

        int index = 1;
        for (String desc : toolDescriptions) {
            sb.append(index++).append(". ").append(desc).append("\n");
        }

        sb.append("\n## 强制规则（必须严格遵守）\n");
        sb.append("- **不要直接回答**：除非用户只是打招呼或闲聊，否则**必须**先调用工具获取数据，再根据工具返回的结果进行总结\n");
        sb.append("- **使用自然语言**：调用工具后，用友好、自然的语言将结果总结给用户\n");
        sb.append("- 当前日期：").append(today).append("\n");

        return sb.toString();
    }
}