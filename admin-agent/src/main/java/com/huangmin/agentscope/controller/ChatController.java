package com.huangmin.agentscope.controller;

import com.huangmin.agentscope.common.ChatRequest;
import com.huangmin.agentscope.common.ChatResponse;
import com.huangmin.agentscope.cache.ChatSession;
import com.huangmin.agentscope.cache.ChatSessionStore;
import com.huangmin.agentscope.service.ChatServiceImpl;
import com.huangmin.agentscope.common.ApiResponse;

import java.time.Duration;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/chat")
public class ChatController {

    private static final Logger log = LoggerFactory.getLogger(ChatController.class);
    private static final Duration SESSION_TTL = Duration.ofMinutes(30);


    private final ChatSessionStore sessionStore;
    private final ChatServiceImpl chatService;

    public ChatController(
            ChatSessionStore sessionStore,
            ChatServiceImpl chatService) {
        this.sessionStore = sessionStore;
        this.chatService = chatService;
    }

    @PostMapping(value = "/json", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ApiResponse<ChatResponse>> chatJson(
            @RequestBody @Validated ChatRequest request,
            @RequestHeader(value = "X-Session-Token", required = false) String token,
            @CookieValue(value = "session_token", required = false) String cookieToken) {

        String requestId = UUID.randomUUID().toString();
        ChatResponse response = chatService.chatJson(request, token, cookieToken, requestId);
        return ResponseEntity.ok()
                .header("X-Request-Id", requestId)
                .header("X-Session-Token", response.getSessionToken())
                .header("X-Session-Id", response.getSessionId())
                .header("X-User-Id", response.getUserId())
                .body(ApiResponse.success(response, requestId));
    }

    @PostMapping(value = "/stream", consumes = MediaType.APPLICATION_JSON_VALUE)
    public SseEmitter chatStream(
            @RequestBody @Validated ChatRequest request,
            @RequestHeader(value = "X-Session-Token", required = false) String token,
            @CookieValue(value = "session_token", required = false) String cookieToken) {
        String requestId = UUID.randomUUID().toString();
        return chatService.chatStream(request, token, cookieToken, requestId);
    }



    @DeleteMapping("/json")
    public ResponseEntity<ApiResponse<Void>> logoutJson(
            @RequestHeader(value = "X-Session-Token", required = false) String token,
            @RequestParam(value = "token", required = false) String tokenParam) {
        String requestId = UUID.randomUUID().toString();
        String t = (token != null && !token.isBlank()) ? token : tokenParam;

        if (t == null || t.isBlank()) {
            return ResponseEntity.badRequest()
                    .header("X-Request-Id", requestId)
                    .body(ApiResponse.badRequest("缺少 token"));
        }

        String authenticatedUserId = currentUsername();
        ChatSession session = sessionStore.find(t);
        if (session != null
                && authenticatedUserId != null
                && !authenticatedUserId.equals(session.userId())) {
            log.warn("[logoutJson] requestId={}, forbidden, token 属于其他用户", requestId);
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .header("X-Request-Id", requestId)
                    .body(ApiResponse.error(403, "会话不属于当前用户", requestId));
        }

        sessionStore.delete(t);
        log.info("[logoutJson] requestId={}, token={}", requestId, t);

        return ResponseEntity.ok()
                .header("X-Request-Id", requestId)
                .body(ApiResponse.success(null, requestId));
    }

    private String currentUsername() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null) {
            return null;
        }
        return authentication.getName();
    }


}
