package com.huangmin.agentscope.service;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class UserDetailsServiceImpl implements UserDetailsService {

    private static final Logger log = LoggerFactory.getLogger(UserDetailsServiceImpl.class);

    private final Map<String, UserInfo> users = new ConcurrentHashMap<>();
    private final PasswordEncoder passwordEncoder;

    public UserDetailsServiceImpl(
            PasswordEncoder passwordEncoder,
            @Value("${security.bootstrap-admin-username:}") String adminUsername,
            @Value("${security.bootstrap-admin-password:}") String adminPassword,
            @Value("${security.bootstrap-admin-roles:ROLE_ADMIN}") String adminRoles) {
        this.passwordEncoder = passwordEncoder;
        if (adminUsername == null || adminUsername.isBlank()) {
            log.warn(
                    "未配置 security.bootstrap-admin-username，系统无默认登录账号（fail-closed），"
                            + "请通过环境变量/配置中心注入引导管理员后再登录");
            return;
        }

        if (adminPassword == null || adminPassword.isBlank()) {
            throw new IllegalStateException(
                    "已配置 security.bootstrap-admin-username，但 security.bootstrap-admin-password 不能为空");
        }

        List<String> roles =
                Arrays.stream(adminRoles.split(","))
                        .map(String::trim)
                        .filter(s -> !s.isEmpty())
                        .toList();

        users.put(
                adminUsername,
                new UserInfo(adminUsername, passwordEncoder.encode(adminPassword), roles));
        log.info("已加载引导管理员账号: {} (roles={})", adminUsername, roles);
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        log.info("loadUserByUsername called: username={}, totalUsers={}, storedUsers={}",
                username, users.size(), users.keySet());
        UserInfo user = users.get(username);
        if (user == null) {
            throw new UsernameNotFoundException("用户不存在: " + username);
        }
        return new User(
                user.username(),
                user.password(),
                user.roles().stream().map(SimpleGrantedAuthority::new).toList());
    }

    public record UserInfo(String username, String password, List<String> roles) {}
}