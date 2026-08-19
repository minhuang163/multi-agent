package com.huangmin.agentscope.permission;

/**
 * 工具分类维度：用于权限中间件（getPermissionBehavior）与工具组激活（ToolGroupConfig）。
 */
public enum ToolCategory {
    SEARCH,
    READ,
    WRITE,
    DELETE,
    EXECUTE
}