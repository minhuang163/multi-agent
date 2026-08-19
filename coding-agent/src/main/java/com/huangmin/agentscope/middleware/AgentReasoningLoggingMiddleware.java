package com.huangmin.agentscope.middleware;

import io.agentscope.core.agent.Agent;
import io.agentscope.core.agent.RuntimeContext;
import io.agentscope.core.event.AgentEvent;
import io.agentscope.core.event.AgentEventType;
import io.agentscope.core.middleware.ActingInput;
import io.agentscope.core.middleware.MiddlewareBase;
import io.agentscope.core.middleware.ModelCallInput;
import io.agentscope.core.middleware.ReasoningInput;
import io.agentscope.core.message.Msg;
import io.agentscope.core.model.ChatUsage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Flux;

public class AgentReasoningLoggingMiddleware implements MiddlewareBase {

    private static final Logger logger = LoggerFactory.getLogger(AgentReasoningLoggingMiddleware.class);

    @Override
    public Flux<AgentEvent> onReasoning(
            Agent agent,
            RuntimeContext context,
            ReasoningInput reasoningInput,
            java.util.function.Function<ReasoningInput, Flux<AgentEvent>> next) {

        logger.info("========== 推理阶段开始 ==========");
        logger.info("Agent: {}", agent.getName());
        logger.info("Session ID: {}", context.getSessionId());
        logger.info("Available tools count: {}", reasoningInput.tools().size());
        logger.info("Available tools: {}", reasoningInput.tools().stream()
                .map(t -> t.getName())
                .toList());
        logger.info("Tool details:");
        for (var tool : reasoningInput.tools()) {
            logger.info("  - {}: {}", tool.getName(), tool.getDescription());
        }

        logger.info("Messages:");
        for (Msg msg : reasoningInput.messages()) {
            logger.info("  [{}] {}: {}", msg.getRole(), msg.getName(), msg.getTextContent());
            
            if (msg.getMetadata() != null && !msg.getMetadata().isEmpty()) {
                logger.info("    Metadata: {}", msg.getMetadata());
            }
            
            if (msg.getGenerateReason() != null) {
                logger.info("    Generate Reason: {}", msg.getGenerateReason());
            }
            
            ChatUsage usage = msg.getChatUsage();
            if (usage != null) {
                logger.info("    Token Usage - Input: {}, Output: {}, Total: {}, Time: {}ms",
                        usage.getInputTokens(), usage.getOutputTokens(), 
                        usage.getTotalTokens(), usage.getTime());
            }
        }

        return next.apply(reasoningInput);
                //.doOnNext(this::logAgentEvent);
    }

    @Override
    public Flux<AgentEvent> onActing(
            Agent agent,
            RuntimeContext context,
            ActingInput actingInput,
            java.util.function.Function<ActingInput, Flux<AgentEvent>> next) {

        logger.info("========== 行动阶段开始 ==========");
        logger.info("Agent: {}", agent.getName());
        logger.info("Session ID: {}", context.getSessionId());

        return next.apply(actingInput);
                //.doOnNext(this::logAgentEvent);
    }

    @Override
    public Flux<AgentEvent> onModelCall(
            Agent agent,
            RuntimeContext context,
            ModelCallInput modelCallInput,
            java.util.function.Function<ModelCallInput, Flux<AgentEvent>> next) {

        logger.info("========== 模型调用阶段 ==========");
        logger.info("Agent: {}", agent.getName());
        logger.info("Model: {}", modelCallInput.model());
        logger.info("Session ID: {}", context.getSessionId());

        logger.info("Model input messages:");
        for (Msg msg : modelCallInput.messages()) {
            logger.info("  [{}] {}", msg.getRole(), msg.getTextContent());
        }

        return next.apply(modelCallInput);
    }

    private void logAgentEvent(AgentEvent event) {
        AgentEventType type = event.getType();
        
        switch (type) {
            case AGENT_START -> logger.info("[AGENT_START] Agent execution started");
            case AGENT_END -> logger.info("[AGENT_END] Agent execution ended");
            case AGENT_RESULT -> logger.info("[AGENT_RESULT] Agent produced final result");
            
            case MODEL_CALL_START -> logger.info("[MODEL_CALL_START] Starting model call");
            case MODEL_CALL_END -> logger.info("[MODEL_CALL_END] Model call completed");
            
            case THINKING_BLOCK_START -> logger.info("[THINKING] Thinking started");
            case THINKING_BLOCK_DELTA -> logger.info("[THINKING] Thinking delta: {}", extractEventContent(event));
            case THINKING_BLOCK_END -> logger.info("[THINKING] Thinking completed");
            
            case TEXT_BLOCK_START -> logger.info("[TEXT] Text generation started");
            case TEXT_BLOCK_DELTA -> logger.info("[TEXT] Text delta: {}", extractEventContent(event));
            case TEXT_BLOCK_END -> logger.info("[TEXT] Text generation completed");
            
            case TOOL_CALL_START -> logger.info("[TOOL_CALL] Tool call started");
            case TOOL_CALL_DELTA -> logger.info("[TOOL_CALL] Tool call delta: {}", extractEventContent(event));
            case TOOL_CALL_END -> logger.info("[TOOL_CALL] Tool call completed");
            
            case TOOL_RESULT_START -> logger.info("[TOOL_RESULT] Tool result started");
            case TOOL_RESULT_TEXT_DELTA -> logger.info("[TOOL_RESULT] Text result: {}", extractEventContent(event));
            case TOOL_RESULT_DATA_DELTA -> logger.info("[TOOL_RESULT] Data result: {}", extractEventContent(event));
            case TOOL_RESULT_END -> logger.info("[TOOL_RESULT] Tool result completed");
            
            case EXCEED_MAX_ITERS -> logger.warn("[EXCEED_MAX_ITERS] Max iterations exceeded");
            case REQUIRE_USER_CONFIRM -> logger.info("[REQUIRE_CONFIRM] Waiting for user confirmation");
            case ALL_TOOLS_DENIED -> logger.warn("[ALL_TOOLS_DENIED] All tools were denied");
            
            case HINT_BLOCK -> logger.info("[HINT] Hint: {}", extractEventContent(event));
            case SUBAGENT_EXPOSED -> logger.info("[SUBAGENT] Subagent exposed");
            
            default -> logger.debug("[{}] Event: {}", type, event);
        }
        
        if (event.getMetadata() != null && !event.getMetadata().isEmpty()) {
            logger.debug("[{}] Metadata: {}", type, event.getMetadata());
        }
    }

    private String extractEventContent(AgentEvent event) {
        try {
            return event.toString();
        } catch (Exception e) {
            return "N/A";
        }
    }
}