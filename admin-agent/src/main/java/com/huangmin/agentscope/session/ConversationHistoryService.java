package com.huangmin.agentscope.session;

import io.agentscope.core.message.Msg;
import io.agentscope.core.message.MsgRole;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * 对话历史服务。
 *
 * <p>提供消息创建和对话历史管理的辅助方法。
 *
 * <p><b>上下文管理策略</b>：
 * <ul>
 *     <li>HarnessAgent 通过 AgentStateStore（MySQL）自动加载和保存历史上下文</li>
 *     <li>创建 Agent 时传入 sessionId，Agent 会自动从 stateStore 获取该会话的历史消息</li>
 *     <li>每次调用完成后，Agent 自动将新消息追加到上下文</li>
 * </ul>
 */
@Service
public class ConversationHistoryService {

    private static final Logger log = LoggerFactory.getLogger(ConversationHistoryService.class);

    /**
     * 创建用户消息。
     *
     * @param content 消息内容
     * @return 用户消息对象
     */
    public Msg createUserMessage(String content) {
        return Msg.builder().role(MsgRole.USER).textContent(content).build();
    }

    /**
     * 清空对话历史。
     *
     * @param userId 用户 ID
     * @param sessionId 会话 ID
     */
    public void clearHistory(String userId, String sessionId) {
        log.info("清空对话历史: userId={}, sessionId={}", userId, sessionId);
    }
}
