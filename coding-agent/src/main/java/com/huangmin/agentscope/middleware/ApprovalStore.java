package com.huangmin.agentscope.middleware;

import io.agentscope.core.message.ToolUseBlock;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * 用户确认存储 —— 记录用户已批准的工具调用。
 *
 * <p>当权限中间件要求用户确认（ASK）时，前端展示确认对话框。
 * 用户确认后，批准的工具名被存入此存储，权限中间件在下一次检查时放行。
 */
@Component
public class ApprovalStore {

    private static final Logger logger = LoggerFactory.getLogger(ApprovalStore.class);

    private final ConcurrentMap<String, Set<String>> approvedTools = new ConcurrentHashMap<>();

    private final ConcurrentMap<String, List<ToolUseBlock>> pendingToolCalls = new ConcurrentHashMap<>();

    /**
     * 记录用户批准了某个工具调用。
     *
     * @param sessionId 会话ID
     * @param toolName  工具名称
     */
    public void approve(String sessionId, String toolName) {
        approvedTools.computeIfAbsent(sessionId, k -> ConcurrentHashMap.newKeySet()).add(toolName);
        logger.info("Approval recorded: sessionId={}, toolName={}", sessionId, toolName);
    }

    /**
     * 检查某个工具调用是否已被用户批准。
     *
     * @param sessionId 会话ID
     * @param toolName  工具名称
     * @return true 如果已批准
     */
    public boolean isApproved(String sessionId, String toolName) {
        Set<String> tools = approvedTools.get(sessionId);
        boolean approved = tools != null && tools.contains(toolName);
        if (approved) {
            logger.info("Tool approved by user: sessionId={}, toolName={}", sessionId, toolName);
        }
        return approved;
    }

    /**
     * 清除某个会话的所有批准记录。
     *
     * @param sessionId 会话ID
     */
    public void clear(String sessionId) {
        approvedTools.remove(sessionId);
        pendingToolCalls.remove(sessionId);
        logger.info("Approval cleared for sessionId={}", sessionId);
    }

    /**
     * 保存被暂停的工具调用（ToolUseBlock），供后续恢复使用。
     */
    public void storePendingToolCalls(String sessionId, List<ToolUseBlock> toolCalls) {
        pendingToolCalls.put(sessionId, new ArrayList<>(toolCalls));
        logger.info("Pending tool calls stored: sessionId={}, count={}", sessionId, toolCalls.size());
    }

    /**
     * 获取并移除被暂停的工具调用。
     */
    public List<ToolUseBlock> getAndRemovePendingToolCalls(String sessionId) {
        return pendingToolCalls.remove(sessionId);
    }
}