package com.dreamoria.model;

import jakarta.persistence.*;

@Entity
@Table(name = "roleplay_feature_states", uniqueConstraints = @UniqueConstraint(columnNames = "sessionId"))
public class RoleplayFeatureState {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private Long sessionId;

    @Column(columnDefinition = "TEXT")
    private String stateJson;

    public RoleplayFeatureState() {}
    public RoleplayFeatureState(Long sessionId, String stateJson) {
        this.sessionId = sessionId;
        this.stateJson = stateJson;
    }
    public Long getId() { return id; }
    public Long getSessionId() { return sessionId; }
    public void setSessionId(Long sessionId) { this.sessionId = sessionId; }
    public String getStateJson() { return stateJson; }
    public void setStateJson(String stateJson) { this.stateJson = stateJson; }
}