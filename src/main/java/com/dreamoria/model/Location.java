package com.dreamoria.model;
import jakarta.persistence.*;
@Entity @Table(name="locations") public class Location {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(nullable=false) private String name; @Column(length=2000) private String description; private String icon; private String mood; private Long worldId;
 public Location(){} public Long getId(){return id;} public String getName(){return name;} public void setName(String x){name=x;} public String getDescription(){return description;} public void setDescription(String x){description=x;} public String getIcon(){return icon;} public void setIcon(String x){icon=x;} public String getMood(){return mood;} public void setMood(String x){mood=x;} public Long getWorldId(){return worldId;} public void setWorldId(Long x){worldId=x;}
}