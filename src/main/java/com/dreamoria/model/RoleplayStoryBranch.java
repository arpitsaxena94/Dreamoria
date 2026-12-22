package com.dreamoria.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name="roleplay_story_branches")
public class RoleplayStoryBranch {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(nullable=false) private Long sessionId;
 private Long parentBranchId;
 @Column(length=180) private String title;
 @Column(length=1200) private String choiceText;
 @Column(columnDefinition="TEXT") private String storySnapshot;
 private boolean ending=false;
 private boolean selected=false;
 private LocalDateTime createdAt;
 public RoleplayStoryBranch(){}
 public RoleplayStoryBranch(Long sessionId,String title,String choiceText,String storySnapshot,boolean ending){this.sessionId=sessionId;this.title=title;this.choiceText=choiceText;this.storySnapshot=storySnapshot;this.ending=ending;}
 @PrePersist public void beforeInsert(){if(createdAt==null)createdAt=LocalDateTime.now();}
 public Long getId(){return id;} public Long getSessionId(){return sessionId;} public Long getParentBranchId(){return parentBranchId;} public void setParentBranchId(Long v){parentBranchId=v;}
 public String getTitle(){return title;} public void setTitle(String v){title=v;}
 public String getChoiceText(){return choiceText;} public void setChoiceText(String v){choiceText=v;}
 public String getStorySnapshot(){return storySnapshot;} public void setStorySnapshot(String v){storySnapshot=v;}
 public boolean isEnding(){return ending;} public void setEnding(boolean v){ending=v;}
 public boolean isSelected(){return selected;} public void setSelected(boolean v){selected=v;}
 public LocalDateTime getCreatedAt(){return createdAt;}
}
