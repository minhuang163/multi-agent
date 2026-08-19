package com.huangmin.agentscope.session;

import com.huangmin.agentscope.cache.ChatSession;
import com.huangmin.agentscope.cache.ChatSessionStore;
import com.huangmin.agentscope.config.properties.SessionProperties;
import java.time.Duration;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * 会话管理服务。
 *
 * <p>提供会话的创建、查询、续期、删除等操作，确保多轮对话的上下文一致性。
 *
 * <p><b>多实例环境下的一致性保证</b>：
 * <ul>
 *     <li>会话元信息存储在 Redis，跨实例共享</li>
 *     <li>对话上下文存储在 MySQL，跨实例共享</li>
 *     <li>通过 session_token 绑定用户会话，确保请求路由到任意实例都能恢复上下文</li>
 * </ul>
 */
@Service
public class SessionManagementService {

    private static final Logger log = LoggerFactory.getLogger(SessionManagementService.class);

    private final ChatSessionStore sessionStore;
    private final SessionProperties sessionProperties;

    public SessionManagementService(
            ChatSessionStore sessionStore, SessionProperties sessionProperties) {
        this.sessionStore = sessionStore;
        this.sessionProperties = sessionProperties;
    }

    /**
     * 创建新会话。
     *
     * @param userId 用户 ID（可选，不传则自动生成）
     * @return 新创建的会话
     */
    public ChatSession createSession(String userId) {
        String sid = "sess-" + UUID.randomUUID();
        String uid = (userId != null && !userId.isBlank()) ? userId : "user-" + UUID.randomUUID();
        String token = "tk-" + UUID.randomUUID();
        ChatSession session = new ChatSession(token, sid, uid);
        sessionStore.save(session, getDefaultTtl());
        log.info("创建新会话: token={}, sessionId={}, userId={}", token, sid, uid);
        return session;
    }

    /**
     * 根据 token 获取会话。
     *
     * <p>会话不存在或已过期时返回 null。
     *
     * @param token 会话 token
     * @return 会话信息，不存在返回 null
     */
    public ChatSession getSession(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        return sessionStore.find(token);
    }

    /**
     * 根据 token 获取会话，不存在则创建新会话。
     *
     * <p>这是最常用的方法，确保用户始终有有效的会话。
     *
     * @param token 会话 token（可为 null）
     * @param userId 用户 ID（可选）
     * @return 会话信息
     */
    public ChatSession getOrCreateSession(String token, String userId) {
        if (token != null && !token.isBlank()) {
            ChatSession existing = sessionStore.find(token);
            if (existing != null) {
                sessionStore.refreshTtl(token, getDefaultTtl());
                return existing;
            }
        }
        return createSession(userId);
    }

    /**
     * 刷新会话 TTL。
     *
     * <p>每次用户活跃时调用，延长会话有效期。
     *
     * @param token 会话 token
     * @return 是否刷新成功
     */
    public boolean refreshSession(String token) {
        return sessionStore.refreshTtl(token, getDefaultTtl());
    }

    /**
     * 删除会话。
     *
     * <p>用户登出时调用，清除会话信息。
     *
     * @param token 会话 token
     */
    public void deleteSession(String token) {
        sessionStore.delete(token);
        log.info("删除会话: token={}", token);
    }

    /**
     * 获取默认 TTL。
     *
     * @return TTL 时长
     */
    public Duration getDefaultTtl() {
        return Duration.ofMinutes(sessionProperties.getTimeoutMinutes());
    }
}
