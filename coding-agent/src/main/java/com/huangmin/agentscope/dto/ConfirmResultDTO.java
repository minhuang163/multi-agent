package com.huangmin.agentscope.dto;

public class ConfirmResultDTO {

    private boolean approved;
    private String toolCallId;
    private String toolName;
    private String reason;

    public ConfirmResultDTO() {
    }

    public ConfirmResultDTO(boolean approved, String toolCallId, String toolName) {
        this.approved = approved;
        this.toolCallId = toolCallId;
        this.toolName = toolName;
    }

    public ConfirmResultDTO(boolean approved, String toolCallId, String toolName, String reason) {
        this.approved = approved;
        this.toolCallId = toolCallId;
        this.toolName = toolName;
        this.reason = reason;
    }

    public boolean isApproved() {
        return approved;
    }

    public void setApproved(boolean approved) {
        this.approved = approved;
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

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}