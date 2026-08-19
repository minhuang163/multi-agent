package com.huangmin.agentscope.permission;

public enum UserRole {
    ADMIN("admin", "管理员，拥有所有权限"),
    EDITOR("editor", "编辑者，可读写文件"),
    VIEWER("viewer", "查看者，仅能读取文件"),
    GUEST("guest", "访客，仅能搜索"),
    RESTRICTED("restricted", "受限用户，需要审批");

    private final String roleId;
    private final String description;

    UserRole(String roleId, String description) {
        this.roleId = roleId;
        this.description = description;
    }

    public String getRoleId() {
        return roleId;
    }

    public String getDescription() {
        return description;
    }

    public static UserRole fromRoleId(String roleId) {
        for (UserRole role : values()) {
            if (role.roleId.equalsIgnoreCase(roleId)) {
                return role;
            }
        }
        return GUEST;
    }
}