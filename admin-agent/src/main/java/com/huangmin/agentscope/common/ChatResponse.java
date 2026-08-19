package com.huangmin.agentscope.common;

public class ChatResponse {
    private String content;
    private String sessionToken;
    private String sessionId;
    private String userId;

    public ChatResponse() {}

    public ChatResponse(String content, String sessionToken, String sessionId, String userId) {
        this.content = content;
        this.sessionToken = sessionToken;
        this.sessionId = sessionId;
        this.userId = userId;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getSessionToken() {
        return sessionToken;
    }

    public void setSessionToken(String sessionToken) {
        this.sessionToken = sessionToken;
    }

    public String getSessionId() {
        return sessionId;
    }

    public void setSessionId(String sessionId) {
        this.sessionId = sessionId;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }
}
