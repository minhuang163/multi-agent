package com.huangmin.agentscope.middleware;

import io.agentscope.core.agent.Agent;
import io.agentscope.core.agent.RuntimeContext;
import io.agentscope.core.event.AgentEvent;
import io.agentscope.core.event.AgentEventType;
import io.agentscope.core.middleware.ActingInput;
import io.agentscope.core.middleware.MiddlewareBase;
import io.agentscope.core.middleware.ModelCallInput;
import io.agentscope.core.middleware.ReasoningInput;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Flux;

public class PermissionAuditMiddleware implements MiddlewareBase {

    private static final Logger auditLogger = LoggerFactory.getLogger("PERMISSION_AUDIT");
    private static final Logger logger = LoggerFactory.getLogger(PermissionAuditMiddleware.class);

    @Override
    public Flux<AgentEvent> onReasoning(
            Agent agent,
            RuntimeContext context,
            ReasoningInput reasoningInput,
            java.util.function.Function<ReasoningInput, Flux<AgentEvent>> next) {

        String userId = context.getUserId();
        String sessionId = context.getSessionId();
        String agentName = agent.getName();
        
        auditLogger.info("[PERMISSION_AUDIT] REASONING_START | agentscope={}, userId={}, sessionId={}",
                agentName, userId, sessionId);

        return next.apply(reasoningInput)
                .doOnNext(event -> {
                    if (event.getType() == AgentEventType.TOOL_CALL_END) {
                        auditLogger.info("[PERMISSION_AUDIT] TOOL_CALL_END | agentscope={}, userId={}, sessionId={}",
                                agentName, userId, sessionId);
                    }
                });
    }

    @Override
    public Flux<AgentEvent> onActing(
            Agent agent,
            RuntimeContext context,
            ActingInput actingInput,
            java.util.function.Function<ActingInput, Flux<AgentEvent>> next) {

        String userId = context.getUserId();
        String sessionId = context.getSessionId();
        String agentName = agent.getName();
        
        auditLogger.info("[PERMISSION_AUDIT] ACTING_START | agentscope={}, userId={}, sessionId={}",
                agentName, userId, sessionId);

        return next.apply(actingInput)
                .doOnNext(event -> {
                    if (event.getType() == AgentEventType.TOOL_RESULT_END) {
                        auditLogger.info("[PERMISSION_AUDIT] TOOL_RESULT_END | agentscope={}, userId={}, sessionId={}",
                                agentName, userId, sessionId);
                    }
                });
    }

    @Override
    public Flux<AgentEvent> onModelCall(
            Agent agent,
            RuntimeContext context,
            ModelCallInput modelCallInput,
            java.util.function.Function<ModelCallInput, Flux<AgentEvent>> next) {

        String userId = context.getUserId();
        String sessionId = context.getSessionId();
        String agentName = agent.getName();
        
        auditLogger.info("[PERMISSION_AUDIT] MODEL_CALL | agentscope={}, userId={}, sessionId={}, model={}",
                agentName, userId, sessionId, modelCallInput.model());

        return next.apply(modelCallInput);
    }

    public static void logPermissionDecision(String userId, String toolName, 
            String role, boolean allowed, String reason) {
        auditLogger.info("[PERMISSION_AUDIT] DECISION | userId={}, role={}, tool={}, allowed={}, reason={}",
                userId, role, toolName, allowed, reason);
    }

    public static void logPathAccess(String userId, String filePath, String action, 
            boolean allowed, String reason) {
        auditLogger.info("[PERMISSION_AUDIT] PATH_ACCESS | userId={}, action={}, path={}, allowed={}, reason={}",
                userId, action, filePath, allowed, reason);
    }

    public static void logRoleChange(String userId, String oldRole, String newRole) {
        auditLogger.info("[PERMISSION_AUDIT] ROLE_CHANGE | userId={}, old_role={}, new_role={}",
                userId, oldRole, newRole);
    }
}