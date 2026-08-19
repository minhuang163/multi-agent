package com.huangmin.agentscope.config.formatter;

import io.agentscope.core.message.ContentBlock;
import io.agentscope.core.message.ToolUseBlock;
import io.agentscope.core.model.ChatResponse;
import io.agentscope.extensions.model.openai.dto.OpenAIResponse;
import io.agentscope.extensions.model.openai.formatter.GLMFormatter;
import io.agentscope.extensions.model.openai.formatter.GLMMultiAgentFormatter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * GLM 模型安全格式化器，解决 GLM 4.6v 等模型返回 tool call 时 function name 为 null 的问题。
 * <p>
 * 当模型返回的 tool call 名称为空时，使用占位名称 "unknown_tool_call" 替代，
 * 避免下游工具执行时抛出 NullPointerException。
 */
public class SafeGLMFormatter extends GLMMultiAgentFormatter {

    private static final Logger log = LoggerFactory.getLogger(SafeGLMFormatter.class);

    private static final String UNKNOWN_TOOL_NAME = "unknown_tool_call";

    @Override
    public ChatResponse parseResponse(OpenAIResponse response, Instant timestamp) {
        ChatResponse original = super.parseResponse(response, timestamp);
        return fixNullToolNames(original);
    }

    /**
     * 修复 ChatResponse 中 ToolUseBlock 的 null/空名称。
     */
    private ChatResponse fixNullToolNames(ChatResponse response) {
        List<ContentBlock> blocks = response.getContent();
        if (blocks == null || blocks.isEmpty()) {
            return response;
        }

        boolean hasNull = false;
        List<ContentBlock> fixedBlocks = new ArrayList<>(blocks.size());

        for (ContentBlock block : blocks) {
            if (block instanceof ToolUseBlock toolUseBlock) {
                String name = toolUseBlock.getName();
                if (name == null || name.isEmpty() || name.startsWith("__")) {
                    hasNull = true;
                    ToolUseBlock fixed = ToolUseBlock.builder()
                            .id(toolUseBlock.getId() != null ? toolUseBlock.getId() : "unknown_id")
                            .name(UNKNOWN_TOOL_NAME)
                            .input(toolUseBlock.getInput())
                            .content(toolUseBlock.getContent())
                            .metadata(toolUseBlock.getMetadata())
                            .build();
                    fixedBlocks.add(fixed);
                    log.warn(
                            "GLM 模型返回了空名称/占位符名称的 tool call，已修复: id={}, original name={}, 替换为 fallback name={}",
                            toolUseBlock.getId(),
                            name,
                            UNKNOWN_TOOL_NAME);
                } else {
                    fixedBlocks.add(block);
                }
            } else {
                fixedBlocks.add(block);
            }
        }

        if (hasNull) {
            return ChatResponse.builder()
                    .id(response.getId())
                    .content(fixedBlocks)
                    .usage(response.getUsage())
                    .metadata(response.getMetadata())
                    .finishReason(response.getFinishReason())
                    .build();
        }

        return response;
    }
}