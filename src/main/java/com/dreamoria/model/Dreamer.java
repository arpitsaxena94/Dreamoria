package com.dreamoria.model;
import jakarta.persistence.*; import java.time.LocalDateTime;
@Entity @Table(name="dreamers") public class Dreamer {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(nullable=false) private String name; @Column(nullable=false,unique=true) private String username; private LocalDateTime createdAt=LocalDateTime.now();
 public Dreamer(){} public Long getId(){return id;} public String getName(){return name;} public void setName(String x){name=x;} public String getUsername(){return username;} public void setUsername(String x){username=x;} public LocalDateTime getCreatedAt(){return createdAt;}
}