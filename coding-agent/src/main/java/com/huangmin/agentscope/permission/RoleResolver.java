package com.huangmin.agentscope.permission;

import org.springframework.stereotype.Component;

/**
 * 角色解析 —— 唯一的角色判定入口。
 *
 * <p>解析顺序：
 * <ol>
 *   <li>userId 为空 → {@link UserRole#GUEST}</li>
 *   <li>{@link UserPermissionConfig} 显式配置的角色（最高优先级）</li>
 *   <li>精确匹配角色 id（admin/editor/viewer/restricted），不再使用 startsWith 前缀匹配，
 *       避免 "administrator"、"admin2" 被误判为管理员</li>
 * </ol>
 */
@Component
public class RoleResolver {

    private final UserPermissionConfig userPermissionConfig;

    public RoleResolver(UserPermissionConfig userPermissionConfig) {
        this.userPermissionConfig = userPermissionConfig;
    }

    public UserRole resolve(String userId) {
        if (userId == null || userId.isBlank()) {
            return UserRole.GUEST;
        }

        if (userPermissionConfig.hasUserRole(userId)) {
            return userPermissionConfig.getUserRole(userId);
        }

        return UserRole.fromRoleId(userId);
    }
}
