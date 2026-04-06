package com.nameless.agentproject.model;

import java.util.ArrayList;
import java.util.List;

public class SessionContext {

    private final String sessionId;
    private final List<ChatMessage> history = new ArrayList<>();
    private String userId;
    private String city;
    private boolean reportMode;

    public SessionContext(String sessionId) {
        this.sessionId = sessionId;
    }

    public String getSessionId() {
        return sessionId;
    }

    public List<ChatMessage> getHistory() {
        return history;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }

    public boolean isReportMode() {
        return reportMode;
    }

    public void setReportMode(boolean reportMode) {
        this.reportMode = reportMode;
    }
}

