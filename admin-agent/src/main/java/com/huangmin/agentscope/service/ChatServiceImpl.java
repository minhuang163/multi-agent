package com.huangmin.agentscope.service;

import com.huangmin.agentscope.cache.ChatSession;
import com.huangmin.agentscope.cache.ChatSessionStore;
import com.huangmin.agentscope.cache.PromptCacheService;
import com.huangmin.agentscope.common.ChatRequest;
import com.huangmin.agentscope.common.ChatResponse;
import io.agentscope.core.agent.RuntimeContext;
import io.agentscope.core.event.AgentEvent;
import io.agentscope.core.event.AgentEventType;
import io.agentscope.core.event.TextBlockDeltaEvent;
import io.agentscope.core.message.Msg;
import io.agentscope.core.message.MsgRole;
import io.agentscope.core.model.ChatUsage;
import io.agentscope.harness.agent.HarnessAgent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;


@Service
@RefreshScope
public class ChatServiceImpl {

    private final Logger log = LoggerFactory.getLogger(ChatServiceImpl.class);

    private static final Duration SESSION_TTL = Duration.ofMinutes(30);
    private final ObjectProvider<HarnessAgent> agentProvider;
    private final ChatSessionStore sessionStore;
    private final PromptCacheService promptCacheService;

    public ChatServiceImpl(ObjectProvider<HarnessAgent> agentProvider, ChatSessionStore sessionStore, PromptCacheService promptCacheService) {
        this.agentProvider = agentProvider;
        this.sessionStore = sessionStore;
        this.promptCacheService = promptCacheService;
    }

    public ChatResponse chatJson(ChatRequest request, String token, String cookieToken, String requestId) {

        String effectiveToken = (token != null && !token.isBlank()) ? token : cookieToken;

        try {
            String authenticatedUserId = currentUsername();
            ChatSession session = resolveSession(effectiveToken, authenticatedUserId);


            String text;
            ChatUsage chatUsage = null;

            String cachedResponse = promptCacheService.get(cacheKey(session, request.getMessage()));
            if (cachedResponse != null) {
                text = cachedResponse;
                log.info("[chatJson] cache hit, skip LLM call");
            } else {
                Msg userMsg =
                        Msg.builder().role(MsgRole.USER).textContent(request.getMessage()).build();
                RuntimeContext context =
                        RuntimeContext.builder()
                                .sessionId(session.sessionId())
                                .userId(session.userId())
                                .build();
                HarnessAgent currentAgent = agentProvider.getIfAvailable();
                if (currentAgent == null) {
                    throw new IllegalStateException("Agent 未初始化完成");
                }
                Msg responseMsg = currentAgent.call(List.of(userMsg), context).block();
                text = responseMsg != null ? responseMsg.getTextContent() : "(无响应)";
                chatUsage = responseMsg != null ? responseMsg.getChatUsage() : null;
                log.info("chatUsage: {}", chatUsage);
                if (responseMsg != null && responseMsg.getMetadata() != null) {
                    Map<String, Object> metadata = responseMsg.getMetadata();
                    log.info("metadata: {}", metadata);
                }
                promptCacheService.put(cacheKey(session, request.getMessage()), text);
                log.info("[chatJson] requestId={}, response={}", requestId, text);
            }

            sessionStore.refreshTtl(session.token(), SESSION_TTL);

            return new ChatResponse(text, session.token(), session.sessionId(), session.userId());
        } catch (SecurityException e) {
            log.warn("[chatJson] requestId={}, forbidden={}", requestId, e.getMessage());
            return null;
        } catch (Exception e) {
            log.error("[chatJson] requestId={}, error={}", requestId, e.getMessage(), e);
            return null;
        }
    }

    public SseEmitter chatStream(ChatRequest request, String token, String cookieToken, String requestId) {

        String effectiveToken = (token != null && !token.isBlank()) ? token : cookieToken;

        SseEmitter emitter = new SseEmitter(300000L);

        try {
            String authenticatedUserId = currentUsername();
            ChatSession session = resolveSession(effectiveToken, authenticatedUserId);

            log.info(
                    "[chatStream] requestId={}, token={}, sessionId={}, userId={}, message={}",
                    requestId,
                    session.token(),
                    session.sessionId(),
                    session.userId(),
                    request.getMessage());

            String cachedResponse = promptCacheService.get(cacheKey(session, request.getMessage()));
            if (cachedResponse != null) {
                log.info(
                        "[chatStream] requestId={}, cache hit, sending cached response", requestId);
                emitter.send(
                        SseEmitter.event()
                                .name("metadata")
                                .data(
                                        Map.of(
                                                "sessionToken", session.token(),
                                                "sessionId", session.sessionId(),
                                                "userId", session.userId())));
                emitter.send(SseEmitter.event().name("content").data(cachedResponse));
                emitter.send(SseEmitter.event().name("end").data(""));
                emitter.complete();
                return emitter;
            }

            Msg userMsg =
                    Msg.builder().role(MsgRole.USER).textContent(request.getMessage()).build();

            StringBuilder fullResponse = new StringBuilder();

            emitter.send(
                    SseEmitter.event()
                            .name("metadata")
                            .data(
                                    Map.of(
                                            "sessionToken", session.token(),
                                            "sessionId", session.sessionId(),
                                            "userId", session.userId())));

            RuntimeContext context =
                    RuntimeContext.builder()
                            .sessionId(session.sessionId())
                            .userId(session.userId())
                            .build();

            HarnessAgent currentAgent = agentProvider.getIfAvailable();
            if (currentAgent == null) {
                emitter.send(SseEmitter.event().name("error").data("聊天服务未初始化完成"));
                emitter.completeWithError(new IllegalStateException("Agent 未初始化完成"));
                return emitter;
            }

            currentAgent.streamEvents(List.of(userMsg), context)
                    .subscribe(
                            event -> {
                                try {
                                    String content = extractTextFromEvent(event);
                                    if (content != null && !content.isEmpty()) {
                                        fullResponse.append(content);
                                        emitter.send(
                                                SseEmitter.event().name("content").data(content));
                                    }
                                } catch (IOException e) {
                                    log.error(
                                            "[chatStream] requestId={}, send error={}",
                                            requestId,
                                            e.getMessage());
                                    emitter.completeWithError(e);
                                }
                            },
                            error -> {
                                log.error(
                                        "[chatStream] requestId={}, stream error={}",
                                        requestId,
                                        error.getMessage());
                                try {
                                    emitter.send(
                                            SseEmitter.event()
                                                    .name("error")
                                                    .data("聊天服务异常，请稍后重试"));
                                } catch (IOException e) {
                                    log.error(
                                            "[chatStream] requestId={}, error send error={}",
                                            requestId,
                                            e.getMessage());
                                }
                                emitter.completeWithError(error);
                            },
                            () -> {
                                try {
                                    String fullText = fullResponse.toString();
                                    if (!fullText.isEmpty()) {
                                        promptCacheService.put(cacheKey(session, request.getMessage()), fullText);
                                        log.info(
                                                "[chatStream] requestId={}, response={}",
                                                requestId,
                                                fullText);
                                    }
                                    sessionStore.refreshTtl(session.token(), SESSION_TTL);
                                    emitter.send(SseEmitter.event().name("end").data(""));
                                    emitter.complete();
                                } catch (IOException e) {
                                    log.error(
                                            "[chatStream] requestId={}, complete error={}",
                                            requestId,
                                            e.getMessage());
                                    emitter.completeWithError(e);
                                }
                            });

            emitter.onCompletion(
                    () -> log.info("[chatStream] requestId={}, connection closed", requestId));
            emitter.onTimeout(
                    () -> log.warn("[chatStream] requestId={}, connection timeout", requestId));
            emitter.onError(
                    e ->
                            log.error(
                                    "[chatStream] requestId={}, emitter error={}",
                                    requestId,
                                    e.getMessage()));

        } catch (Exception e) {
            log.error("[chatStream] requestId={}, error={}", requestId, e.getMessage(), e);
            try {
                emitter.send(SseEmitter.event().name("error").data("聊天服务异常，请稍后重试"));
            } catch (IOException ex) {
                log.error(
                        "[chatStream] requestId={}, error send error={}",
                        requestId,
                        ex.getMessage());
            }
            emitter.completeWithError(e);
        }
        return emitter;
    }

    private String currentUsername() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null) {
            return null;
        }
        return authentication.getName();
    }

    private String cacheKey(ChatSession session, String message) {
        return session.userId() + "::" + message;
    }

    private ChatSession resolveSession(String token, String authenticatedUserId) {
        if (authenticatedUserId == null || authenticatedUserId.isBlank()) {
            throw new SecurityException("未认证");
        }

        if (token != null && !token.isBlank()) {
            ChatSession existing = sessionStore.find(token);
            if (existing != null) {
                if (!authenticatedUserId.equals(existing.userId())) {
                    throw new SecurityException("会话不属于当前用户");
                }
                return existing;
            }
        }

        String newToken = "tk-" + UUID.randomUUID();
        String newSessionId = "sess-" + UUID.randomUUID();
        ChatSession session = new ChatSession(newToken, newSessionId, authenticatedUserId);
        sessionStore.save(session, SESSION_TTL);
        return session;
    }

    private String extractTextFromEvent(AgentEvent event) {
        if (event == null) {
            return null;
        }
        if (event.getType() == AgentEventType.TEXT_BLOCK_DELTA) {
            return ((TextBlockDeltaEvent) event).getDelta();
        }
        /* try {
            if (event.getMessage() != null) {
                return event.getMessage().getTextContent();
            }
        } catch (Exception e) {
            log.debug("Failed to extract text from event: {}", e.getMessage());
        } */
        return null;
    }
}
