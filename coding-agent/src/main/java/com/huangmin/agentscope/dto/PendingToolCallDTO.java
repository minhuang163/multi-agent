package com.huangmin.agentscope.dto;

import java.util.Map;

public class PendingToolCallDTO {

    private String toolCallId;
    private String toolName;
    private Map<String, Object> arguments;
    private String permissionBehavior;
    private String description;

    public PendingToolCallDTO() {
    }

    public PendingToolCallDTO(String toolCallId, String toolName, Map<String, Object> arguments) {
        this.toolCallId = toolCallId;
        this.toolName = toolName;
        this.arguments = arguments;
    }

    public String getToolCallId() {
        return toolCallId;
    }

    public void setToolCallId(String toolCallId) {
        this.toolCallId = toolCallId;
    }

    public String getToolName() {
        return toolName;
    }

    public void setToolName(String toolName) {
        this.toolName = toolName;
    }

    public Map<String, Object> getArguments() {
        return arguments;
    }

    public void setArguments(Map<String, Object> arguments) {
        this.arguments = arguments;
    }

    public String getPermissionBehavior() {
        return permissionBehavior;
    }

    public void setPermissionBehavior(String permissionBehavior) {
        this.permissionBehavior = permissionBehavior;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }
}