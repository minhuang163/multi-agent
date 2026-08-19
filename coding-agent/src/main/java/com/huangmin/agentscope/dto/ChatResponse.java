package com.huangmin.agentscope.dto;

import java.util.List;

public class ChatResponse {

    private String answer;
    private String sessionId;
    private String source;
    private boolean requiresConfirmation;
    private List<PendingToolCallDTO> pendingToolCalls;
    private String confirmationMessage;

    public ChatResponse() {}

    public ChatResponse(String answer) {
        this.answer = answer;
    }

    public ChatResponse(String answer, String sessionId) {
        this.answer = answer;
        this.sessionId = sessionId;
    }

    public String getAnswer() {
        return answer;
    }

    public void setAnswer(String answer) {
        this.answer = answer;
    }

    public String getSessionId() {
        return sessionId;
    }

    public void setSessionId(String sessionId) {
        this.sessionId = sessionId;
    }

    public String getSource() {
        return source;
    }

    public void setSource(String source) {
        this.source = source;
    }

    public boolean isRequiresConfirmation() {
        return requiresConfirmation;
    }

    public void setRequiresConfirmation(boolean requiresConfirmation) {
        this.requiresConfirmation = requiresConfirmation;
    }

    public List<PendingToolCallDTO> getPendingToolCalls() {
        return pendingToolCalls;
    }

    public void setPendingToolCalls(List<PendingToolCallDTO> pendingToolCalls) {
        this.pendingToolCalls = pendingToolCalls;
    }

    public String getConfirmationMessage() {
        return confirmationMessage;
    }

    public void setConfirmationMessage(String confirmationMessage) {
        this.confirmationMessage = confirmationMessage;
    }
}
