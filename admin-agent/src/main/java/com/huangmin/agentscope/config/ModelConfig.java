package com.huangmin.agentscope.config;

import com.huangmin.agentscope.config.properties.LlmProperties;
import io.agentscope.core.model.GenerateOptions;
import io.agentscope.core.model.Model;
import io.agentscope.extensions.model.dashscope.DashScopeChatModel;
import io.agentscope.extensions.model.dashscope.formatter.DashScopeChatFormatter;
import io.agentscope.extensions.model.openai.OpenAIChatModel;
import com.huangmin.agentscope.config.formatter.SafeGLMFormatter;
import io.agentscope.extensions.model.openai.formatter.OpenAIChatFormatter;
import io.agentscope.extensions.model.openai.formatter.OpenAIMultiAgentFormatter;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Configuration
public class ModelConfig {
    private static final Logger log = LoggerFactory.getLogger(ModelConfig.class);

    private final LlmProperties llmProperties;

    public ModelConfig(LlmProperties llmProperties) {
        this.llmProperties = llmProperties;
    }

    @Bean
    @Primary
    @RefreshScope
    public Model chatModel() {
        if ("dashscope".equalsIgnoreCase(llmProperties.getProvider())) {
            log.info(
                    "LLM 路由: provider=dashscope, model={}, stream={}",
                    llmProperties.getModelName(),
                    llmProperties.isStream());
            return DashScopeChatModel.builder()
                    .apiKey(llmProperties.getApiKey())
                    .modelName(llmProperties.getModelName())
                    .stream(llmProperties.isStream())
                    .formatter(new DashScopeChatFormatter())
                    .build();
        }
        log.info(
                "LLM 路由: provider=openai-compatible, baseUrl={}, model={}, stream={}, maxTokens={},"
                        + " temperature={}",
                llmProperties.getBaseUrl(),
                llmProperties.getModelName(),
                llmProperties.isStream(),
                llmProperties.getMaxTokens(),
                llmProperties.getTemperature());
        GenerateOptions generateOptions =
                GenerateOptions.builder()
                        .maxTokens(llmProperties.getMaxTokens())
                        .temperature(llmProperties.getTemperature())
                        .build();

        OpenAIMultiAgentFormatter formatter;
        if (llmProperties.getModelName().toLowerCase().contains("glm")) {
            formatter = new SafeGLMFormatter();
            log.info("使用 SafeGLMFormatter 适配智谱 GLM 模型（支持工具调用，含空名称修复）");
        } else {
            formatter = new OpenAIMultiAgentFormatter();
            log.info("使用 OpenAIChatFormatter 适配标准 OpenAI 模型格式");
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
    }
}