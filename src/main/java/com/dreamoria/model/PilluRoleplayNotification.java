package com.dreamoria.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name="pillu_roleplay_notifications")
public class PilluRoleplayNotification {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(nullable=false) private Long sessionId;
 @Column(nullable=false) private Long characterId;
 @Column(length=180) private String characterName;
 @Column(length=180) private String title;
 @Column(length=1000) private String body;
 @Column(length=40) private String eventType="ROLEPLAY_REPLY";
 private LocalDateTime createdAt;
 public PilluRoleplayNotification(){}
 public PilluRoleplayNotification(Long sessionId,Long characterId,String characterName,String title,String body,String eventType){this.sessionId=sessionId;this.characterId=characterId;this.characterName=characterName;this.title=title;this.body=body;this.eventType=eventType;}
 @PrePersist public void beforeInsert(){if(createdAt==null)createdAt=LocalDateTime.now();}
 public Long getId(){return id;} public Long getSessionId(){return sessionId;} public Long getCharacterId(){return characterId;}
 public String getCharacterName(){return characterName;} public String getTitle(){return title;} public String getBody(){return body;}
 public String getEventType(){return eventType;} public LocalDateTime getCreatedAt(){return createdAt;}
}
