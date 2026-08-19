package com.huangmin.agentscope.permission;

import io.agentscope.core.permission.PermissionBehavior;

/**
 * 角色 × 工具分类 → 行为的唯一策略来源。
 *
 * <p>工具级权限（{@link DynamicPermissionProvider}）与路径级权限（{@link PathPermissionChecker}）
 * 都从这里取值，保证两层使用同一套角色权限模型。
 *
 * <p>路径级权限的 action 字符串通过 {@link #categoryOfAction(String)} 归一化为 {@link ToolCategory}，
 * 与工具分类共用同一策略。
 */
public final class PermissionPolicy {

    private PermissionPolicy() {}

    public static PermissionBehavior behaviorFor(UserRole role, ToolCategory category) {
        return switch (role) {
            case ADMIN -> category == ToolCategory.DELETE
                    ? PermissionBehavior.ASK
                    : PermissionBehavior.ALLOW;
            case EDITOR -> category == null
                    ? PermissionBehavior.DENY
                    : switch (category) {
                        case SEARCH, READ, WRITE, EXECUTE -> PermissionBehavior.ALLOW;
                        case DELETE -> PermissionBehavior.ASK;
                    };
            case VIEWER, RESTRICTED -> category == null
                    ? PermissionBehavior.DENY
                    : switch (category) {
                        case SEARCH, READ -> PermissionBehavior.ASK;
                        case WRITE, DELETE, EXECUTE -> PermissionBehavior.DENY;
                    };
            case GUEST -> category == null
                    ? PermissionBehavior.DENY
                    : switch (category) {
                        case SEARCH, READ -> PermissionBehavior.ALLOW;
                        case WRITE, DELETE, EXECUTE -> PermissionBehavior.DENY;
                    };
        };
    }

    public static ToolCategory categoryOfAction(String action) {
        if (action == null) {
            return null;
        }
        return switch (action.trim().toLowerCase()) {
            case "search" -> ToolCategory.SEARCH;
            case "read" -> ToolCategory.READ;
            case "write" -> ToolCategory.WRITE;
            case "delete" -> ToolCategory.DELETE;
            default -> null;
        };
    }
}