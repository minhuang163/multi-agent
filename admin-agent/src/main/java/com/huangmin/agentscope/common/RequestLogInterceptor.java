package com.huangmin.agentscope.common;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class RequestLogInterceptor implements HandlerInterceptor {

    private static final Logger log = LoggerFactory.getLogger(RequestLogInterceptor.class);
    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Override
    public boolean preHandle(
            HttpServletRequest request, HttpServletResponse response, Object handler) {
        String requestId = UUID.randomUUID().toString();
        request.setAttribute("requestId", requestId);
        request.setAttribute("startTime", System.currentTimeMillis());

        log.info(
                "[REQUEST] requestId={}, timestamp={}, method={}, url={}, remoteAddr={},"
                        + " userAgent={}",
                requestId,
                LocalDateTime.now().format(FORMATTER),
                request.getMethod(),
                request.getRequestURI(),
                request.getRemoteAddr(),
                request.getHeader("User-Agent"));

        return true;
    }

    @Override
    public void afterCompletion(
            HttpServletRequest request,
            HttpServletResponse response,
            Object handler,
            Exception ex) {
        String requestId = (String) request.getAttribute("requestId");
        Long startTime = (Long) request.getAttribute("startTime");
        long duration = startTime != null ? System.currentTimeMillis() - startTime : 0;

        if (ex != null) {
            log.error(
                    "[RESPONSE] requestId={}, timestamp={}, status={}, duration={}ms, error={}",
                    requestId,
                    LocalDateTime.now().format(FORMATTER),
                    response.getStatus(),
                    duration,
                    ex.getMessage());
        } else {
            log.info(
                    "[RESPONSE] requestId={}, timestamp={}, status={}, duration={}ms",
                    requestId,
                    LocalDateTime.now().format(FORMATTER),
                    response.getStatus(),
                    duration);
        }
    }
}
