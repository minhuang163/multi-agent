package com.huangmin.agentscope.middleware;

import io.agentscope.core.agent.Agent;
import io.agentscope.core.agent.RuntimeContext;
import io.agentscope.core.event.AgentEvent;
import io.agentscope.core.middleware.ActingInput;
import io.agentscope.core.middleware.MiddlewareBase;
import io.agentscope.core.middleware.ModelCallInput;
import io.agentscope.core.middleware.ReasoningInput;
import io.agentscope.core.message.ToolUseBlock;
import io.agentscope.core.permission.PermissionBehavior;
import com.huangmin.agentscope.permission.DynamicPermissionProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Flux;

import java.util.List;

/**
 * 权限执行中间件 —— 在工具调用执行前动态检查权限。
 *
 * 与 AgentScope 内置 permissionContext 的区别：
 * - permissionContext 在 Agent 构建时固定为 "default" 用户，无法按用户动态切换
 * - 本中间件在每次 onActing 时从 RuntimeContext 获取真实 userId，按用户角色动态判断权限
 *
 * 关键设计：在 next.apply(actingInput) 之前检查权限，而不是在 doOnNext 中检查。
 * 因为 doOnNext 是事后回调，TOOL_CALL_START 事件发出时工具已经分派执行了。
 */
public class PermissionEnforcementMiddleware implements MiddlewareBase {

    private static final Logger logger = LoggerFactory.getLogger(PermissionEnforcementMiddleware.class);

    private final DynamicPermissionProvider permissionProvider;
    private final ApprovalStore approvalStore;

    public PermissionEnforcementMiddleware(DynamicPermissionProvider permissionProvider, ApprovalStore approvalStore) {
        this.permissionProvider = permissionProvider;
        this.approvalStore = approvalStore;
    }

    /**
     * 推理阶段：透传，不做权限检查。
     * 权限检查在 onActing 中完成（工具执行前）。
     */
    @Override
    public Flux<AgentEvent> onReasoning(
            Agent agent,
            RuntimeContext context,
            ReasoningInput reasoningInput,
            java.util.function.Function<ReasoningInput, Flux<AgentEvent>> next) {

        String userId = context.getUserId();
        logger.info("[PERMISSION_ENFORCEMENT] REASONING_START | userId={}", userId);

        return next.apply(reasoningInput);
    }

    /**
     * 行动阶段：在工具调用执行前检查权限。
     *
     * ActingInput.toolCalls() 返回模型决定要执行的所有工具调用（ToolUseBlock 列表）。
     * 在调用 next.apply(actingInput) 触发实际执行之前，先遍历所有工具调用，
     * 根据当前 userId 的角色判断权限：
     * - ALLOW：放行
     * - ASK：抛出 IllegalStateException，通知上层需要 HITL 确认
     * - DENY：抛出 IllegalStateException，阻止执行
     *
     * 注意：这里不能用 doOnNext 做权限检查，因为 doOnNext 是 Reactive 的副作用操作符，
     * 在事件已经发出后才执行 —— 此时工具调用已经分派给执行器，无法阻止。
     */
    @Override
    public Flux<AgentEvent> onActing(
            Agent agent,
            RuntimeContext context,
            ActingInput actingInput,
            java.util.function.Function<ActingInput, Flux<AgentEvent>> next) {

        String userId = context.getUserId();
        String sessionId = context.getSessionId();

        logger.info("[PERMISSION_ENFORCEMENT] ACTING_START | userId={}, sessionId={}", userId, sessionId);

        List<ToolUseBlock> toolCalls = actingInput.toolCalls();
        if (toolCalls != null && !toolCalls.isEmpty()) {
            logger.info("[PERMISSION_ENFORCEMENT] Pre-checking {} tool call(s) before execution", toolCalls.size());

            for (ToolUseBlock toolCall : toolCalls) {
                String toolName = toolCall.getName();
                logger.info("[PERMISSION_ENFORCEMENT] Tool to check: name={}, id={}", toolName, toolCall.getId());

                PermissionBehavior behavior = permissionProvider.getPermissionBehavior(userId, toolName);
                logger.info("[PERMISSION_ENFORCEMENT] CHECK | userId={}, tool={}, behavior={}",
                        userId, toolName, behavior);

                if (behavior == PermissionBehavior.DENY) {
                    logger.warn("[PERMISSION_ENFORCEMENT] DENY for userId={}, tool={}", userId, toolName);
                    throw new IllegalStateException("Tool " + toolName + " is denied for user " + userId);
                }

                if (behavior == PermissionBehavior.ASK) {
                    if (approvalStore.isApproved(sessionId, toolName)) {
                        logger.info("[PERMISSION_ENFORCEMENT] Tool {} approved by user for session {}, allowing",
                                toolName, sessionId);
                        continue;
                    }
                    logger.warn("[PERMISSION_ENFORCEMENT] ASK required for userId={}, tool={}", userId, toolName);
                    throw new IllegalStateException(
                            "Agent is paused for human-in-the-loop confirmation: " +
                            "the following tool call(s) are in ASKING state and need your approval " +
                            "before the agentscope can continue: [toolName=" + toolName +
                            ", id=" + toolCall.getId() + "]. " +
                            "This call supplied no confirmation, so it cannot proceed."
                    );
                }
            }

            logger.info("[PERMISSION_ENFORCEMENT] All {} tool call(s) passed permission check", toolCalls.size());
        } else {
            logger.info("[PERMISSION_ENFORCEMENT] No tool calls to execute in this acting phase");
        }

        return next.apply(actingInput);
    }

    @Override
    public Flux<AgentEvent> onModelCall(
            Agent agent,
            RuntimeContext context,
            ModelCallInput modelCallInput,
            java.util.function.Function<ModelCallInput, Flux<AgentEvent>> next) {
        return next.apply(modelCallInput);
    }
}