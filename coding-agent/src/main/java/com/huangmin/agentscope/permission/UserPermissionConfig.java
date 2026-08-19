package com.huangmin.agentscope.permission;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class UserPermissionConfig {

    private static final Logger logger = LoggerFactory.getLogger(UserPermissionConfig.class);

    private final Map<String, UserRole> userRoleMap = new ConcurrentHashMap<>();
    private final Map<String, PermissionOverride> permissionOverrides = new ConcurrentHashMap<>();

    public void setUserRole(String userId, UserRole role) {
        userRoleMap.put(userId, role);
        logger.info("User role set: userId={}, role={}", userId, role);
    }

    public UserRole getUserRole(String userId) {
        return userRoleMap.getOrDefault(userId, UserRole.GUEST);
    }

    public boolean hasUserRole(String userId) {
        return userId != null && userRoleMap.containsKey(userId);
    }

    public void addPermissionOverride(String userId, String toolName, PermissionBehaviorType behavior) {
        permissionOverrides.put(userId + ":" + toolName, new PermissionOverride(userId, toolName, behavior));
        logger.info("Permission override added: userId={}, toolName={}, behavior={}", userId, toolName, behavior);
    }

    public PermissionBehaviorType getPermissionOverride(String userId, String toolName) {
        PermissionOverride override = permissionOverrides.get(userId + ":" + toolName);
        return override != null ? override.getBehavior() : null;
    }

    public void removePermissionOverride(String userId, String toolName) {
        permissionOverrides.remove(userId + ":" + toolName);
        logger.info("Permission override removed: userId={}, toolName={}", userId, toolName);
    }

    public void clearUserPermissions(String userId) {
        userRoleMap.remove(userId);
        permissionOverrides.keySet().removeIf(key -> key.startsWith(userId + ":"));
        logger.info("User permissions cleared: userId={}", userId);
    }

    public Map<String, UserRole> getAllUserRoles() {
        return new HashMap<>(userRoleMap);
    }

    public record PermissionOverride(String userId, String toolName, PermissionBehaviorType behavior) {
        public PermissionBehaviorType getBehavior() {
            return behavior;
        }
    }
}