package com.huangmin.agentscope.service;

import com.huangmin.agentscope.middleware.ApprovalStore;
import com.huangmin.agentscope.permission.RoleResolver;
import com.huangmin.agentscope.permission.UserRole;
import com.huangmin.agentscope.tool.ToolGroupConfig;
import io.agentscope.core.agent.RuntimeContext;
import com.huangmin.agentscope.dto.ChatRequest;
import com.huangmin.agentscope.dto.ChatResponse;
import com.huangmin.agentscope.dto.ConfirmResultDTO;
import com.huangmin.agentscope.dto.PendingToolCallDTO;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

import io.agentscope.core.message.*;
import io.agentscope.core.tool.Toolkit;
import io.agentscope.harness.agent.HarnessAgent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.stereotype.Service;

@Service
@RefreshScope
public class AgentChatService {

    private static final Logger logger = LoggerFactory.getLogger(AgentChatService.class);

    private final ObjectProvider<HarnessAgent> agentObjectProvider;
    private final ApprovalStore approvalStore;
    private final Toolkit toolkit;
    private final RoleResolver roleResolver;

    private final Map<String, List<PendingToolCallDTO>> pendingConfirmations = new ConcurrentHashMap<>();

    public AgentChatService(ObjectProvider<HarnessAgent> agentObjectProvider, Toolkit toolkit, RoleResolver roleResolver, ApprovalStore approvalStore) {
        this.agentObjectProvider = agentObjectProvider;
        this.toolkit = toolkit;
        this.roleResolver = roleResolver;
        this.approvalStore = approvalStore;
    }

    public ChatResponse ask(ChatRequest request) {
        String question = request.getQuestion();
        String sessionId = request.getSessionId();
        String userId = request.getUserId();

        logger.info("Received question: {}, sessionId: {}, userId: {}", question, sessionId, userId);

        if (sessionId == null || sessionId.isEmpty()) {
            sessionId = UUID.randomUUID().toString();
            logger.info("Created new session: {}", sessionId);
        }
        
        RuntimeContext context = RuntimeContext.builder()
                .sessionId(sessionId)
                .userId(userId)
                .build();

        String answer;
        boolean requiresConfirmation = false;
        List<PendingToolCallDTO> pendingToolCalls = new ArrayList<>();
        String confirmationMessage = null;

        try {
            List<ConfirmResultDTO> confirmResults = request.getConfirmResults();
            
            if (confirmResults != null && !confirmResults.isEmpty()) {
                logger.info("Processing {} confirm results for session {}", confirmResults.size(), sessionId);
                for (ConfirmResultDTO cr : confirmResults) {
                    if (cr.isApproved() && cr.getToolName() != null) {
                        approvalStore.approve(sessionId, cr.getToolName());
                    }
                }
                answer = doChat(question, context, confirmResults);
                approvalStore.clear(sessionId);
                pendingConfirmations.remove(sessionId);
            } else {
                answer = doChat(question, context, confirmResults);
            }

           /* if (answer != null && answer.contains("安全限制")) {
                answer = "安全限制：不允许访问项目目录之外的文件";
            }*/

        } catch (IllegalStateException e) {
            if (e.getMessage() != null && e.getMessage().contains("Agent is paused for human-in-the-loop confirmation")) {
                logger.warn("HITL confirmation required for session: {}", sessionId);
                
                String toolCallInfo = extractToolCallInfo(e.getMessage());
                String toolCallId = extractToolCallId(e.getMessage());
                String toolName = extractToolName(e.getMessage());
                
                PendingToolCallDTO pendingCall = new PendingToolCallDTO();
                pendingCall.setToolCallId(toolCallId);
                pendingCall.setToolName(toolName);
                pendingCall.setPermissionBehavior("ASK");
                pendingCall.setDescription(toolCallInfo);
                pendingToolCalls.add(pendingCall);
                
                pendingConfirmations.put(sessionId, pendingToolCalls);
                
                requiresConfirmation = true;
                confirmationMessage = "需要您的确认才能继续执行以下操作：";
                answer = null;
            } else {
                throw e;
            }
        }

        logger.info("Response received: {}, requiresConfirmation: {}", answer, requiresConfirmation);

        ChatResponse response = new ChatResponse(answer, sessionId);
        response.setRequiresConfirmation(requiresConfirmation);
        response.setPendingToolCalls(requiresConfirmation ? pendingToolCalls : null);
        response.setConfirmationMessage(confirmationMessage);
        
        return response;
    }

    private String doChat(String question, RuntimeContext context, List<ConfirmResultDTO> myconfirmResults) {
        String userId = context.getUserId();
        logger.info("Processing request for user: {}, hasConfirmResults: {}", userId, myconfirmResults != null);

        //activateToolsForRole(userId);

        String effectiveQuestion = question;
        if (myconfirmResults != null && !myconfirmResults.isEmpty()) {
            StringBuilder approvedTools = new StringBuilder();
            for (ConfirmResultDTO cr : myconfirmResults) {
                if (cr.isApproved() && cr.getToolName() != null) {
                    approvedTools.append(cr.getToolName()).append(", ");
                }
            }
            if (!approvedTools.isEmpty()) {
                approvedTools.setLength(approvedTools.length() - 2);
                effectiveQuestion = question + "\n\n[系统提示] 用户已批准以下工具调用: " + approvedTools
                        + "。请立即重新执行这些工具调用，无需再次请求确认。";
                logger.info("Appended approval hint to question: {}", effectiveQuestion);
            }
        }

        Msg.Builder msgBuilder = Msg.builder().textContent(effectiveQuestion);

        HarnessAgent agentInstance = agentObjectProvider.getIfAvailable();
        if (agentInstance == null) {
            throw new IllegalStateException("Agent 未初始化完成");
        }
        Msg response = agentInstance.call(msgBuilder.build(), context).block();
        if (response == null) {
            logger.warn("Agent call returned null response for question: {}", question);
            return "抱歉，系统暂时无法回答您的问题，请稍后重试。";
        }

        String content = response.getTextContent();
        if (content == null || content.trim().isEmpty()) {
            logger.warn("Agent response content is empty for question: {}", question);
            return "抱歉，系统暂时无法回答您的问题，请稍后重试。";
        }


        // 3. 检查是否需要用户确认
        Msg finalResult = response;
        logger.info("Agent response generate reason: {}", response.getGenerateReason());

        if (response.getGenerateReason() == GenerateReason.PERMISSION_ASKING) {
            logger.info("PERMISSION_ASKING detected, but handled by PermissionEnforcementMiddleware");
        }


        return finalResult.getTextContent();
    }

    private void activateToolsForRole(String userId) {
        if (toolkit == null) {
            return;
        }
        UserRole role = roleResolver.resolve(userId);
        List<String> activeGroups = ToolGroupConfig.getActiveGroupsForRole(role);
        toolkit.setActiveGroups(activeGroups);
        logger.info("Activated tool groups {} for user {} (role: {})", activeGroups, userId, role);
    }

    private String extractToolCallInfo(String errorMessage) {
        int start = errorMessage.indexOf("[");
        int end = errorMessage.indexOf("]");
        if (start >= 0 && end > start) {
            return errorMessage.substring(start + 1, end);
        }
        return "需要确认的工具调用";
    }

    private String extractToolCallId(String errorMessage) {
        int start = errorMessage.indexOf("id=");
        if (start >= 0) {
            int end = errorMessage.indexOf(",", start);
            if (end < 0) {
                end = errorMessage.indexOf("]", start);
            }
            if (end > start) {
                return errorMessage.substring(start + 3, end);
            }
            return errorMessage.substring(start + 3);
        }
        return UUID.randomUUID().toString();
    }

    private String extractToolName(String errorMessage) {
        int start = errorMessage.indexOf("toolName=");
        if (start >= 0) {
            int end = errorMessage.indexOf(",", start);
            if (end < 0) {
                end = errorMessage.indexOf("]", start);
            }
            if (end > start) {
                return errorMessage.substring(start + 9, end);
            }
            return errorMessage.substring(start + 9);
        }
        return "未知工具";
    }

    public List<PendingToolCallDTO> getPendingConfirmations(String sessionId) {
        return pendingConfirmations.getOrDefault(sessionId, new ArrayList<>());
    }

    public void clearPendingConfirmations(String sessionId) {
        pendingConfirmations.remove(sessionId);
    }
}