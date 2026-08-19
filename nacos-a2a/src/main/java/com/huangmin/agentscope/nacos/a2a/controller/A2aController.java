package com.huangmin.agentscope.nacos.a2a.controller;

import com.huangmin.agentscope.nacos.a2a.a2a.A2aApiKeyValidator;
import com.huangmin.agentscope.nacos.a2a.a2a.A2aRateLimiter;
import io.agentscope.core.a2a.server.AgentScopeA2aServer;
import io.agentscope.core.a2a.server.transport.TransportWrapper;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.UUID;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.cloud.context.scope.refresh.RefreshScopeRefreshedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/a2a")
public class A2aController {

    private static final Logger log = LoggerFactory.getLogger(A2aController.class);

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS");
    private final ObjectProvider<AgentScopeA2aServer> serverProvider;
    private final A2aApiKeyValidator apiKeyValidator;
    private final A2aRateLimiter rateLimiter;
    private volatile TransportWrapper transportWrapper;

    public A2aController(
            ObjectProvider<AgentScopeA2aServer> serverProvider,
            A2aApiKeyValidator apiKeyValidator,
            A2aRateLimiter rateLimiter) {
        this.serverProvider = serverProvider;
        this.apiKeyValidator = apiKeyValidator;
        this.rateLimiter = rateLimiter;
    }

    @PostMapping(
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = {MediaType.APPLICATION_JSON_VALUE, MediaType.TEXT_EVENT_STREAM_VALUE})
    public Object handleRequest(
            @RequestBody String body,
            @RequestHeader Map<String, String> headers,
            HttpServletRequest request) {
        String requestId = UUID.randomUUID().toString();
        long startTime = System.currentTimeMillis();
        String remoteAddr = request.getRemoteAddr();
        String timestamp = LocalDateTime.now().format(FORMATTER);

        try {
            if (body == null || body.isBlank()) {
                return buildErrorResponse(
                        HttpStatus.BAD_REQUEST, -32600, "Invalid request: body is empty");
            }

            if (!apiKeyValidator.validate(headers, requestId)) {
                log.warn("[A2A] requestId={}, ip={}, api key validation failed", requestId, remoteAddr);
                return buildErrorResponse(
                        HttpStatus.UNAUTHORIZED, -32001, "Unauthorized: invalid API key");
            }

            if (!rateLimiter.allow(requestId, remoteAddr)) {
                return buildErrorResponse(
                        HttpStatus.TOO_MANY_REQUESTS, -32002, "Too many requests");
            }

            Object result = getTransportWrapper().handleRequest(body, headers, Map.of());

            long duration = System.currentTimeMillis() - startTime;
            log.info(
                    "[A2A] requestId={}, timestamp={}, ip={}, bodyLength={}, duration={}ms,"
                            + " status=success",
                    requestId,
                    timestamp,
                    remoteAddr,
                    body.length(),
                    duration);

            return result;

        } catch (Exception e) {
            long duration = System.currentTimeMillis() - startTime;
            log.error(
                    "[A2A] requestId={}, timestamp={}, ip={}, bodyLength={}, duration={}ms,"
                            + " status=error, message={}",
                    requestId,
                    timestamp,
                    remoteAddr,
                    body != null ? body.length() : 0,
                    duration,
                    e.getMessage());
            return buildErrorResponse(
                    HttpStatus.INTERNAL_SERVER_ERROR, -32000, "Internal server error");
        }
    }

    private TransportWrapper getTransportWrapper() {
        if (transportWrapper == null) {
            synchronized (this) {
                if (transportWrapper == null) {
                    transportWrapper = getServer().getTransportWrapper("JSONRPC");
                }
            }
        }
        return transportWrapper;
    }

    private AgentScopeA2aServer getServer() {
        AgentScopeA2aServer server = serverProvider.getIfAvailable();
        if (server == null) {
            throw new IllegalStateException("AgentScopeA2aServer 不可用");
        }
        return server;
    }

    @EventListener(RefreshScopeRefreshedEvent.class)
    public void onRefresh(RefreshScopeRefreshedEvent event) {
        log.info("检测到配置刷新，重置 TransportWrapper 缓存");
        transportWrapper = null;
    }

    private ResponseEntity<String> buildErrorResponse(HttpStatus status, int code, String message) {
        String body =
                String.format(
                        "{\"jsonrpc\":\"2.0\",\"error\":{\"code\":%d,\"message\":\"%s\"},\"id\":null}",
                        code, message);
        return ResponseEntity.status(status).body(body);
    }
}