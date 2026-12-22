package com.dreamoria.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "roleplay_sessions")
public class RoleplaySession {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long characterId;

    @Column(nullable = false, length = 180)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String scenario;

    @Column(length = 120)
    private String roomType = "Lounge";

    @Column(length = 100)
    private String customRoomName;

    @Column(length = 180)
    private String scene;

    @Column(columnDefinition = "TEXT")
    private String studioSettings;

    @Column(columnDefinition = "TEXT")
    private String castCharacterIds;

    @Column(columnDefinition = "TEXT")
    private String storySummary;

    @Column(columnDefinition = "TEXT")
    private String storyMemory;

    @Column(nullable = false, length = 20)
    private String status = "ACTIVE";

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    public RoleplaySession() {}

    @PrePersist
    public void beforeInsert() {
        LocalDateTime now = LocalDateTime.now();
        if (createdAt == null) createdAt = now;
        if (updatedAt == null) updatedAt = now;
        if (status == null || status.isBlank()) status = "ACTIVE";
    }

    @PreUpdate
    public void beforeUpdate() { updatedAt = LocalDateTime.now(); }

    public Long getId() { return id; }
    public Long getCharacterId() { return characterId; }
    public void setCharacterId(Long characterId) { this.characterId = characterId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getScenario() { return scenario; }
    public void setScenario(String scenario) { this.scenario = scenario; }
    public String getRoomType() { return roomType; }
    public void setRoomType(String roomType) { this.roomType = roomType; }
    public String getCustomRoomName() { return customRoomName; }
    public void setCustomRoomName(String customRoomName) { this.customRoomName = customRoomName; }
    public String getScene() { return scene; }
    public void setScene(String scene) { this.scene = scene; }
    public String getStudioSettings() { return studioSettings; }
    public void setStudioSettings(String studioSettings) { this.studioSettings = studioSettings; }
    public String getCastCharacterIds() { return castCharacterIds; }
    public void setCastCharacterIds(String castCharacterIds) { this.castCharacterIds = castCharacterIds; }
    public String getStorySummary() { return storySummary; }
    public void setStorySummary(String storySummary) { this.storySummary = storySummary; }
    public String getStoryMemory() { return storyMemory; }
    public void setStoryMemory(String storyMemory) { this.storyMemory = storyMemory; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void touch() { this.updatedAt = LocalDateTime.now(); }
}