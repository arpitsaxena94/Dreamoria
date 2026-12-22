package com.dreamoria.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name="manga_library_items", uniqueConstraints=@UniqueConstraint(columnNames={"source","external_id"}))
public class MangaLibraryItem {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(nullable=false,length=24) private String source;
 @Column(name="external_id",nullable=false,length=100) private String externalId;
 @Column(name="anilist_id",length=100) private String aniListId;
 @Column(name="mangadex_id",length=100) private String mangaDexId;
 @Column(nullable=false,length=500) private String title;
 @Column(length=1200) private String coverUrl;
 @Column(length=80) private String format;
 @Column(length=40) private String status="PLANNING";
 @Column(length=1200) private String sourceUrl;
 @Column(columnDefinition="TEXT") private String synopsis;
 private Integer progress=0;
 private Integer totalChapters;
 private Instant updatedAt=Instant.now();
 public MangaLibraryItem(){}
 public Long getId(){return id;} public String getSource(){return source;} public void setSource(String v){source=v;}
 public String getExternalId(){return externalId;} public void setExternalId(String v){externalId=v;}
 public String getAniListId(){return aniListId;} public void setAniListId(String v){aniListId=v;}
 public String getMangaDexId(){return mangaDexId;} public void setMangaDexId(String v){mangaDexId=v;}
 public String getTitle(){return title;} public void setTitle(String v){title=v;}
 public String getCoverUrl(){return coverUrl;} public void setCoverUrl(String v){coverUrl=v;}
 public String getFormat(){return format;} public void setFormat(String v){format=v;}
 public String getStatus(){return status;} public void setStatus(String v){status=v;}
 public String getSourceUrl(){return sourceUrl;} public void setSourceUrl(String v){sourceUrl=v;}
 public String getSynopsis(){return synopsis;} public void setSynopsis(String v){synopsis=v;}
 public Integer getProgress(){return progress;} public void setProgress(Integer v){progress=v;}
 public Integer getTotalChapters(){return totalChapters;} public void setTotalChapters(Integer v){totalChapters=v;}
 public Instant getUpdatedAt(){return updatedAt;} public void setUpdatedAt(Instant v){updatedAt=v;}
}
