package com.huangmin.agentscope.controller;

import com.huangmin.agentscope.auth.JwtTokenProvider;
import com.huangmin.agentscope.cache.ChatSession;
import com.huangmin.agentscope.cache.ChatSessionStore;
import com.huangmin.agentscope.common.ApiResponse;
import com.huangmin.agentscope.service.UserDetailsServiceImpl;
import com.huangmin.agentscope.session.SessionManagementService;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private static final Logger log = LoggerFactory.getLogger(AuthController.class);

    private final AuthenticationManager authenticationManager;
    private final JwtTokenProvider tokenProvider;
    private final UserDetailsServiceImpl userDetailsService;
    private final ChatSessionStore sessionStore;
    private final SessionManagementService sessionManagementService;

    public AuthController(
            AuthenticationManager authenticationManager,
            JwtTokenProvider tokenProvider,
            UserDetailsServiceImpl userDetailsService,
            ChatSessionStore sessionStore,
            SessionManagementService sessionManagementService) {
        this.authenticationManager = authenticationManager;
        this.tokenProvider = tokenProvider;
        this.userDetailsService = userDetailsService;
        this.sessionStore = sessionStore;
        this.sessionManagementService = sessionManagementService;
    }

    @PostMapping("/login")
    public ApiResponse<LoginResponse> login(@RequestBody LoginRequest request) {
        log.info("Login attempt for user: {}", request.username());

        Authentication authentication =
                authenticationManager.authenticate(
                        new UsernamePasswordAuthenticationToken(
                                request.username(), request.password()));

        SecurityContextHolder.getContext().setAuthentication(authentication);
        UserDetails userDetails = userDetailsService.loadUserByUsername(request.username());

        String accessToken = tokenProvider.generateToken(userDetails);
        String refreshToken = tokenProvider.generateRefreshToken(userDetails);

        ChatSession chatSession = sessionStore.findByUserId(userDetails.getUsername());
        if (chatSession == null) {
            chatSession = sessionManagementService.createSession(userDetails.getUsername());
            log.info(
                    "为用户 {} 创建新会话: sessionId={}",
                    userDetails.getUsername(),
                    chatSession.sessionId());
        } else {
            log.info(
                    "用户 {} 恢复历史会话: sessionId={}",
                    userDetails.getUsername(),
                    chatSession.sessionId());
        }

        log.info("User {} logged in successfully", request.username());
        return ApiResponse.success(
                new LoginResponse(
                        accessToken,
                        refreshToken,
                        userDetails.getUsername(),
                        chatSession.token(),
                        chatSession.sessionId()));
    }

    @PostMapping("/logout")
    public ApiResponse<Void> logout(HttpServletRequest request) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof UserDetails) {
            String username = ((UserDetails) authentication.getPrincipal()).getUsername();
            log.info("User {} logged out", username);
        }
        SecurityContextHolder.clearContext();
        return ApiResponse.success(null);
    }

    @GetMapping("/me")
    public ApiResponse<UserInfoResponse> getCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof UserDetails) {
            UserDetails userDetails = (UserDetails) authentication.getPrincipal();
            return ApiResponse.success(
                    new UserInfoResponse(
                            userDetails.getUsername(),
                            userDetails.getAuthorities().stream()
                                    .map(a -> a.getAuthority())
                                    .toList()));
        }
        return ApiResponse.error(401, "未登录");
    }

    @GetMapping("/session")
    public ApiResponse<SessionInfoResponse> getCurrentSession() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof UserDetails) {
            UserDetails userDetails = (UserDetails) authentication.getPrincipal();
            ChatSession chatSession = sessionStore.findByUserId(userDetails.getUsername());
            if (chatSession == null) {
                chatSession = sessionManagementService.createSession(userDetails.getUsername());
                log.info(
                        "为用户 {} 创建新会话: sessionId={}",
                        userDetails.getUsername(),
                        chatSession.sessionId());
            } else {
                log.info(
                        "用户 {} 恢复历史会话: sessionId={}",
                        userDetails.getUsername(),
                        chatSession.sessionId());
            }
            return ApiResponse.success(
                    new SessionInfoResponse(
                            chatSession.token(),
                            chatSession.sessionId(),
                            userDetails.getUsername()));
        }
        return ApiResponse.error(401, "未登录");
    }

    public record LoginRequest(String username, String password) {}

    public record LoginResponse(
            String accessToken,
            String refreshToken,
            String username,
            String sessionToken,
            String sessionId) {}

    public record SessionInfoResponse(String sessionToken, String sessionId, String userId) {}

    public record UserInfoResponse(String username, java.util.List<String> roles) {}
}
