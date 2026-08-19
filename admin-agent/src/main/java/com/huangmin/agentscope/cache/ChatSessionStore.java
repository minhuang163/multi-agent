package com.huangmin.agentscope.cache;

import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/**
 * 基于 Spring Data Redis 的聊天会话 token 存储。
 *
 * <p>使用 RedisTemplate 替代原有的 Jedis 直连实现，获得以下优势：
 * <ul>
 *   <li>自动配置连接池和序列化</li>
 *   <li>更好的异常处理和重试机制</li>
 *   <li>与 Spring 生态深度集成</li>
 *   <li>支持 Lettuce/Jedis 客户端切换</li>
 *   <li>内置 JSON 序列化支持</li>
 * </ul>
 *
 * <p>Redis key 规则：{@code chat:session:{token}}
 */
@Component
public class ChatSessionStore {

    private static final Logger log = LoggerFactory.getLogger(ChatSessionStore.class);

    private static final String KEY_PREFIX = "chat:session:";
    private static final String USER_KEY_PREFIX = "chat:user:";

    private final RedisTemplate<String, ChatSession> redisTemplate;
    private final StringRedisTemplate stringRedisTemplate;

    public ChatSessionStore(
            RedisTemplate<String, ChatSession> redisTemplate,
            StringRedisTemplate stringRedisTemplate) {
        this.redisTemplate = redisTemplate;
        this.stringRedisTemplate = stringRedisTemplate;
        log.info("ChatSessionStore 初始化完成，使用 RedisTemplate");
    }

    /**
     * 保存会话（覆盖式），并设置 TTL。
     * 同时维护 userId -> token 的反向索引，方便根据用户查找会话。
     */
    public void save(ChatSession session, Duration ttl) {
        String key = KEY_PREFIX + session.token();
        try {
            redisTemplate.opsForValue().set(key, session, ttl);
            if (session.userId() != null && !session.userId().isBlank()) {
                String userKey = USER_KEY_PREFIX + session.userId();
                stringRedisTemplate.opsForValue().set(userKey, session.token(), ttl);
                log.debug("用户会话索引保存: userId={}, token={}", session.userId(), session.token());
            }
            log.debug("会话保存成功: token={}, ttl={}s", session.token(), ttl.toSeconds());
        } catch (Exception e) {
            log.error("会话保存失败: token={}", session.token(), e);
            throw new IllegalStateException("会话保存失败", e);
        }
    }

    /**
     * 按 token 查询会话；不存在或已过期返回 null。
     */
    public ChatSession find(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        try {
            ChatSession session = redisTemplate.opsForValue().get(KEY_PREFIX + token);
            if (session != null) {
                log.debug("会话查询成功: token={}", token);
            }
            return session;
        } catch (Exception e) {
            log.error("会话查询失败: token={}", token, e);
            return null;
        }
    }

    /**
     * 续期（每次访问后刷新 TTL），返回是否续期成功。
     */
    public boolean refreshTtl(String token, Duration ttl) {
        if (token == null || token.isBlank()) {
            return false;
        }
        try {
            Boolean result = redisTemplate.expire(KEY_PREFIX + token, ttl);
            boolean success = Boolean.TRUE.equals(result);
            log.debug("会话续期: token={}, success={}", token, success);
            return success;
        } catch (Exception e) {
            log.error("会话续期失败: token={}", token, e);
            return false;
        }
    }

    /**
     * 根据 userId 查找用户的会话。
     * 通过反向索引查找 token，再获取完整会话信息。
     */
    public ChatSession findByUserId(String userId) {
        if (userId == null || userId.isBlank()) {
            return null;
        }
        try {
            String userKey = USER_KEY_PREFIX + userId;
            String token = stringRedisTemplate.opsForValue().get(userKey);
            if (token != null) {
                ChatSession session = find(token);
                if (session != null) {
                    log.debug("通过 userId 查找会话成功: userId={}, token={}", userId, token);
                    return session;
                } else {
                    stringRedisTemplate.delete(userKey);
                    log.debug("会话已过期，清理用户索引: userId={}", userId);
                }
            }
            return null;
        } catch (Exception e) {
            log.error("通过 userId 查找会话失败: userId={}", userId, e);
            return null;
        }
    }

    /**
     * 删除会话（主动登出场景）。
     * 同时清理用户索引。
     */
    public void delete(String token) {
        if (token == null || token.isBlank()) {
            return;
        }
        try {
            ChatSession session = find(token);
            if (session != null && session.userId() != null) {
                String userKey = USER_KEY_PREFIX + session.userId();
                stringRedisTemplate.delete(userKey);
                log.debug("用户会话索引删除: userId={}", session.userId());
            }
            redisTemplate.delete(KEY_PREFIX + token);
            log.debug("会话删除成功: token={}", token);
        } catch (Exception e) {
            log.error("会话删除失败: token={}", token, e);
        }
    }
}
