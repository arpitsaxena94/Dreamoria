package com.dreamoria.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name="roleplay_relationships", uniqueConstraints=@UniqueConstraint(columnNames={"session_id","character_id"}))
public class RoleplayRelationship {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(name="session_id",nullable=false) private Long sessionId;
 @Column(name="character_id",nullable=false) private Long characterId;
 @Column(length=160) private String characterName;
 @Column(length=40) private String bondType="ACQUAINTANCE";
 private int trust=0, affection=0, friendship=0, rivalry=0;
 @Column(columnDefinition="TEXT") private String notes="";
 private LocalDateTime updatedAt;
 public RoleplayRelationship(){}
 @PrePersist @PreUpdate public void touch(){updatedAt=LocalDateTime.now();}
 public Long getId(){return id;} public Long getSessionId(){return sessionId;} public void setSessionId(Long v){sessionId=v;}
 public Long getCharacterId(){return characterId;} public void setCharacterId(Long v){characterId=v;}
 public String getCharacterName(){return characterName;} public void setCharacterName(String v){characterName=v;}
 public String getBondType(){return bondType;} public void setBondType(String v){bondType=v;}
 public int getTrust(){return trust;} public void setTrust(int v){trust=clamp(v);}
 public int getAffection(){return affection;} public void setAffection(int v){affection=clamp(v);}
 public int getFriendship(){return friendship;} public void setFriendship(int v){friendship=clamp(v);}
 public int getRivalry(){return rivalry;} public void setRivalry(int v){rivalry=clamp(v);}
 public String getNotes(){return notes;} public void setNotes(String v){notes=v;}
 public LocalDateTime getUpdatedAt(){return updatedAt;}
 private int clamp(int v){return Math.max(0,Math.min(100,v));}
}
