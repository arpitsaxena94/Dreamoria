package com.dreamoria.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name="roleplay_world_states", uniqueConstraints=@UniqueConstraint(columnNames={"session_id"}))
public class RoleplayWorldState {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(name="session_id",nullable=false) private Long sessionId;
 @Column(length=80) private String worldDay="Day 1";
 @Column(length=60) private String timeOfDay="Afternoon";
 @Column(length=80) private String weather="Clear";
 @Column(length=60) private String season="Spring";
 @Column(length=180) private String location="";
 @Column(columnDefinition="TEXT") private String worldNotes="";
 private LocalDateTime updatedAt;
 public RoleplayWorldState(){}
 @PrePersist @PreUpdate public void touch(){updatedAt=LocalDateTime.now();}
 public Long getId(){return id;} public Long getSessionId(){return sessionId;} public void setSessionId(Long v){sessionId=v;}
 public String getWorldDay(){return worldDay;} public void setWorldDay(String v){worldDay=v;}
 public String getTimeOfDay(){return timeOfDay;} public void setTimeOfDay(String v){timeOfDay=v;}
 public String getWeather(){return weather;} public void setWeather(String v){weather=v;}
 public String getSeason(){return season;} public void setSeason(String v){season=v;}
 public String getLocation(){return location;} public void setLocation(String v){location=v;}
 public String getWorldNotes(){return worldNotes;} public void setWorldNotes(String v){worldNotes=v;}
 public LocalDateTime getUpdatedAt(){return updatedAt;}
}
