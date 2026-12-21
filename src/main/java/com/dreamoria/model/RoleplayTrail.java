package com.dreamoria.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "roleplay_trails")
public class RoleplayTrail {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long sessionId;

    @Column(nullable = false, length = 160)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(nullable = false, length = 24)
    private String type = "MILESTONE";

    @Column(nullable = false)
    private LocalDateTime createdAt;

    public RoleplayTrail() {}
    public RoleplayTrail(Long sessionId, String title, String content, String type) {
        this.sessionId = sessionId; this.title = title; this.content = content; this.type = type;
    }
    @PrePersist
    public void beforeInsert() { if (createdAt == null) createdAt = LocalDateTime.now(); }
    public Long getId() { return id; }
    public Long getSessionId() { return sessionId; }
    public String getTitle() { return title; }
    public String getContent() { return content; }
    public String getType() { return type; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}