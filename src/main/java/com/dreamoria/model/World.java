package com.dreamoria.model;
import jakarta.persistence.*;
@Entity @Table(name="worlds") public class World {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(nullable=false) private String name; @Column(length=2000) private String description; private String theme; private String icon;
 public World(){} public Long getId(){return id;} public String getName(){return name;} public void setName(String x){name=x;} public String getDescription(){return description;} public void setDescription(String x){description=x;} public String getTheme(){return theme;} public void setTheme(String x){theme=x;} public String getIcon(){return icon;} public void setIcon(String x){icon=x;}
}