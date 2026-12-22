package com.dreamoria.controller;

import com.dreamoria.model.MangaLibraryItem;
import com.dreamoria.repo.MangaLibraryRepository;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import java.time.Instant;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.*;

@RestController
@RequestMapping("/api/manga")
@CrossOrigin(origins="*")
public class MangaHubController {
 private final MangaLibraryRepository library;
 private final RestClient mangaDex=RestClient.builder().baseUrl("https://api.mangadex.org")
   .defaultHeader("User-Agent","DreamoriaMangaHub/1.0 (personal reader)")
   .defaultHeader("Accept","application/json").build();
 private final RestClient media=RestClient.create();
 private final RestClient aniList=RestClient.builder().baseUrl("https://graphql.anilist.co")
   .defaultHeader("Accept","application/json").defaultHeader("Content-Type","application/json").build();
 public MangaHubController(MangaLibraryRepository library){this.library=library;}

 @GetMapping("/top")
 public Map<String,Object> topManga(@RequestParam(defaultValue="1") int page){
  int p=Math.max(1,Math.min(page,10));
  try {
   JsonNode body=mangaDex.get().uri(b->b.path("/manga").queryParam("limit",18)
    .queryParam("offset",(p-1)*18).queryParam("includes[]","cover_art")
    .queryParam("contentRating[]","safe").queryParam("order[followedCount]","desc").build())
    .retrieve().body(JsonNode.class);
   List<Map<String,Object>> out=new ArrayList<>();JsonNode nodes=body==null?null:body.path("data");
   if(nodes!=null&&nodes.isArray())for(JsonNode n:nodes){
    JsonNode attrs=n.path("attributes");String title=localized(attrs.path("title"));
    String cover="";
    for(JsonNode rel:n.path("relationships"))if("cover_art".equals(rel.path("type").asText())){
     String file=rel.path("attributes").path("fileName").asText("");
     if(!file.isBlank())cover="/api/manga/cover/"+n.path("id").asText()+"/"+file+".256.jpg";
    }
    if(!title.isBlank())out.add(item("mangadex",n.path("id").asText(),title,cover,
     localized(attrs.path("description")),attrs.path("publicationDemographic").asText("Manga"),
     null,"","https://mangadex.org/title/"+n.path("id").asText()));
   }
   if(!out.isEmpty())return Map.of("source","mangadex","sort","FOLLOWED_COUNT_DESC","results",out);
  } catch(RestClientException ignored) { }
  String query="query ($page:Int){Page(page:$page,perPage:18){media(type:MANGA,sort:POPULARITY_DESC,isAdult:false){id title{romaji english native} description(asHtml:false) format status chapters averageScore genres coverImage{large extraLarge} siteUrl}}}";
  JsonNode body=aniList.post().body(Map.of("query",query,"variables",Map.of("page",p))).retrieve().body(JsonNode.class);
  List<Map<String,Object>> out=new ArrayList<>();JsonNode nodes=body==null?null:body.path("data").path("Page").path("media");
  if(nodes!=null&&nodes.isArray())for(JsonNode n:nodes){
   JsonNode t=n.path("title");String title=text(t,"english",text(t,"romaji","Untitled"));
   out.add(item("anilist",n.path("id").asText(),title,n.path("coverImage").path("extraLarge").asText(n.path("coverImage").path("large").asText("")),
    n.path("description").asText(""),n.path("format").asText("MANGA"),n.path("chapters").isNumber()?n.path("chapters").asInt():null,
    n.path("averageScore").asText(""),n.path("siteUrl").asText("")));
  }
  return Map.of("source","anilist","sort","POPULARITY_DESC","results",out);
 }

 @GetMapping("/search")
 public Map<String,Object> search(@RequestParam(defaultValue="mangadex") String source,@RequestParam String q,
   @RequestParam(defaultValue="1") int page) {
  if(q.isBlank()) return Map.of("results",List.of(),"source",source);
  int p=Math.max(1,Math.min(page,100));
  if("all".equalsIgnoreCase(source)) return searchUnified(q,p);
  if("anilist".equalsIgnoreCase(source)) return searchAniList(q,p);
  if("mangadex".equalsIgnoreCase(source)) {
   try {
    Map<String,Object> result=searchMangaDex(q,p);
    if(!((List<?>)result.getOrDefault("results",List.of())).isEmpty()) return result;
   } catch(RestClientException ignored) { }
   Map<String,Object> fallback=searchAniList(q,p);
   fallback.put("fallback",true);
   fallback.put("message","MangaDex is temporarily unavailable; showing AniList results instead.");
   return fallback;
  }
  throw new IllegalArgumentException("Supported sources: anilist, mangadex");
 }
 private Map<String,Object> searchUnified(String q,int page){
  Map<String,Object> md=searchMangaDex(q,page), al=searchAniList(q,page);
  List<Map<String,Object>> merged=new ArrayList<>();
  Map<String,Map<String,Object>> byTitle=new LinkedHashMap<>();
  for(Object raw:(List<?>)al.getOrDefault("results",List.of())){
   Map<String,Object> a=(Map<String,Object>)raw;
   String id=String.valueOf(a.get("externalId"));
   a.put("aniListId",id);a.put("mangaDexId","");a.put("sourceBadges",new ArrayList<>(List.of("AniList")));
   byTitle.put(normalizeTitle(String.valueOf(a.get("title"))),a);
  }
  for(Object raw:(List<?>)md.getOrDefault("results",List.of())){
   Map<String,Object> d=(Map<String,Object>)raw;
   String key=normalizeTitle(String.valueOf(d.get("title")));
   Map<String,Object> a=byTitle.get(key);
   if(a==null){
    d.put("mangaDexId",String.valueOf(d.get("externalId")));d.put("aniListId","");
    d.put("sourceBadges",new ArrayList<>(List.of("MangaDex")));merged.add(d);
   }else{
    a.put("mangaDexId",String.valueOf(d.get("externalId")));
    a.put("source","mangadex");a.put("externalId",String.valueOf(d.get("externalId")));
    a.put("sourceUrl",d.get("sourceUrl"));
    if(String.valueOf(d.get("coverUrl")).length()>0)a.put("coverUrl",d.get("coverUrl"));
    if(String.valueOf(a.getOrDefault("synopsis","")).isBlank())a.put("synopsis",d.get("synopsis"));
    ((List<String>)a.get("sourceBadges")).add("MangaDex");
   }
  }
  merged.addAll(byTitle.values());
  Set<String> seen=new HashSet<>();List<Map<String,Object>> unique=new ArrayList<>();
  for(Map<String,Object> item:merged){String key=normalizeTitle(String.valueOf(item.get("title")));if(seen.add(key))unique.add(item);}
  return Map.of("source","all","results",unique,"total",unique.size());
 }
 private String normalizeTitle(String value){
  return value==null?"":value.toLowerCase(Locale.ROOT).replaceAll("&"," and ")
   .replaceAll("[^\\p{L}\\p{N}]","").replaceAll("^(the|a|an)","");
 }
 private Map<String,Object> searchAniList(String q,int page){
  String query="query ($search:String,$page:Int){Page(page:$page,perPage:24){media(search:$search,type:MANGA,sort:SEARCH_MATCH){id title{romaji english native} description(asHtml:false) format status chapters averageScore genres coverImage{large extraLarge} siteUrl}}}";
  JsonNode body=aniList.post().body(Map.of("query",query,"variables",Map.of("search",q,"page",page))).retrieve().body(JsonNode.class);
  List<Map<String,Object>> out=new ArrayList<>();
  JsonNode nodes=body==null?null:body.path("data").path("Page").path("media");
  if(nodes!=null&&nodes.isArray()) for(JsonNode n:nodes){
   JsonNode t=n.path("title");String title=text(t,"english",text(t,"romaji","Untitled"));
   out.add(item("anilist",n.path("id").asText(),title,n.path("coverImage").path("extraLarge").asText(n.path("coverImage").path("large").asText("")),
    n.path("description").asText(""),n.path("format").asText("MANGA"),n.path("chapters").isNumber()?n.path("chapters").asInt():null,
    n.path("averageScore").asText(""),n.path("siteUrl").asText("")));
  }
  return Map.of("source","anilist","results",out);
 }
 private Map<String,Object> searchMangaDex(String q,int page){
  JsonNode body=mangaDex.get().uri(b->b.path("/manga").queryParam("title",q).queryParam("limit",24).queryParam("offset",(page-1)*24)
    .queryParam("includes[]","cover_art").queryParam("order[relevance]","desc").build()).retrieve().body(JsonNode.class);
  List<Map<String,Object>> out=new ArrayList<>();
  JsonNode nodes=body==null?null:body.path("data");
  if(nodes!=null&&nodes.isArray()) for(JsonNode n:nodes){
   JsonNode a=n.path("attributes");String title=localized(a.path("title"));
   String desc=localized(a.path("description"));String cover="";
   for(JsonNode rel:n.path("relationships")) if("cover_art".equals(rel.path("type").asText())){
    String file=rel.path("attributes").path("fileName").asText("");
    if(!file.isBlank())cover="/api/manga/cover/"+n.path("id").asText()+"/"+file+".256.jpg";
   }
   out.add(item("mangadex",n.path("id").asText(),title,cover,desc,a.path("publicationDemographic").asText("Manga"),
    null,"", "https://mangadex.org/title/"+n.path("id").asText()));
  }
  return Map.of("source","mangadex","results",out,"total",body==null?0:body.path("total").asInt());
 }
 private Map<String,Object> item(String source,String id,String title,String cover,String synopsis,String format,Integer chapters,String score,String url){
  Map<String,Object> m=new LinkedHashMap<>();m.put("source",source);m.put("externalId",id);m.put("title",title);m.put("coverUrl",cover);
  m.put("synopsis",synopsis);m.put("format",format);m.put("totalChapters",chapters);m.put("score",score);m.put("sourceUrl",url);return m;
 }
 private String localized(JsonNode n){if(n==null||!n.isObject())return "";for(String k:List.of("en","ja-ro","ja","ko","zh","zh-hk"))if(n.hasNonNull(k))return n.path(k).asText();var it=n.fields();return it.hasNext()?it.next().getValue().asText():"";}
 private String text(JsonNode n,String key,String fallback){return n.path(key).isMissingNode()||n.path(key).isNull()||n.path(key).asText().isBlank()?fallback:n.path(key).asText();}

 @GetMapping("/{source}/{id}/chapters")
 public Map<String,Object> chapters(@PathVariable String source,@PathVariable String id,
   @RequestParam(defaultValue="en") String language,@RequestParam(defaultValue="1") int page){
  if(!"mangadex".equalsIgnoreCase(source))return Map.of("available",false,"message","Chapter listing is currently available through MangaDex.");
  JsonNode body=mangaDex.get().uri(b->b.path("/manga/"+id+"/feed").queryParam("translatedLanguage[]",language)
    .queryParam("limit",100).queryParam("offset",(Math.max(1,page)-1)*100).queryParam("order[chapter]","asc")
    .queryParam("includes[]","scanlation_group").build()).retrieve().body(JsonNode.class);
  List<Map<String,Object>> rows=new ArrayList<>();JsonNode data=body==null?null:body.path("data");
  if(data!=null&&data.isArray())for(JsonNode c:data){JsonNode a=c.path("attributes");rows.add(Map.of(
   "id",c.path("id").asText(),"chapter",a.path("chapter").asText("Oneshot"),"title",a.path("title").asText(""),
   "volume",a.path("volume").asText(""),"pages",a.path("pages").asInt(0),"publishedAt",a.path("publishAt").asText("")));}
  return Map.of("source","mangadex","chapters",rows,"total",body==null?0:body.path("total").asInt());
 }

 @GetMapping("/reader/{chapterId}")
 public Map<String,Object> reader(@PathVariable String chapterId){
  JsonNode n=mangaDex.get().uri("/at-home/server/{id}",chapterId).retrieve().body(JsonNode.class);
  if(n==null||n.path("chapter").isMissingNode())return Map.of("message","Chapter pages are unavailable.");
  JsonNode c=n.path("chapter");String base=n.path("baseUrl").asText();String hash=c.path("hash").asText();
  List<String> pages=new ArrayList<>();for(JsonNode f:c.path("data")){
   String remote=base+"/data/"+hash+"/"+f.asText();
   pages.add("/api/manga/page?url="+URLEncoder.encode(remote,StandardCharsets.UTF_8));
  }
  return Map.of("chapterId",chapterId,"pages",pages,"dataSaver",false);
 }

 @GetMapping(value="/cover/{mangaId}/{fileName}")
 public ResponseEntity<byte[]> cover(@PathVariable String mangaId,@PathVariable String fileName){
  String url="https://uploads.mangadex.org/covers/"+mangaId+"/"+fileName;
  return proxyImage(url);
 }
 @GetMapping(value="/page")
 public ResponseEntity<byte[]> page(@RequestParam String url){
  URI uri;
  try{uri=URI.create(url);}catch(Exception e){return ResponseEntity.badRequest().build();}
  String host=uri.getHost();
  if(!"https".equalsIgnoreCase(uri.getScheme())||host==null||
    !(host.equals("mangadex.network")||host.endsWith(".mangadex.network")))
   return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
  return proxyImage(url);
 }
 private ResponseEntity<byte[]> proxyImage(String url){
  try{
   ResponseEntity<byte[]> upstream=media.get().uri(url).retrieve().toEntity(byte[].class);
   HttpHeaders headers=new HttpHeaders();
   MediaType type=upstream.getHeaders().getContentType();
   headers.setContentType(type!=null&&type.getType().equals("image")?type:MediaType.APPLICATION_OCTET_STREAM);
   headers.setCacheControl("public, max-age=86400, stale-while-revalidate=604800");
   return new ResponseEntity<>(upstream.getBody(),headers,upstream.getStatusCode());
  }catch(RestClientException e){return ResponseEntity.status(HttpStatus.BAD_GATEWAY).build();}
 }

 @GetMapping("/recommendations")
 public Map<String,Object> recommendations(){
  List<MangaLibraryItem> shelf=library.findAll();
  LinkedHashSet<String> seeds=new LinkedHashSet<>();
  Set<String> ownedIds=new HashSet<>(),ownedTitles=new HashSet<>();
  for(MangaLibraryItem x:shelf){
   if(x.getAniListId()!=null&&!x.getAniListId().isBlank())seeds.add(x.getAniListId());
   if(x.getAniListId()!=null)ownedIds.add(x.getAniListId());
   ownedTitles.add(normalizeTitle(x.getTitle()));
  }
  if(seeds.isEmpty())return Map.of("results",List.of(),"message","Add a title linked with AniList to your shelf to unlock personalised recommendations.");
  Map<String,Map<String,Object>> ranked=new LinkedHashMap<>();
  String query="query ($id:Int){Media(id:$id,type:MANGA){recommendations(perPage:12,sort:RATING_DESC){nodes{rating mediaRecommendation{id type isAdult title{english romaji} description(asHtml:false) format chapters averageScore coverImage{large extraLarge} siteUrl}}}}}";
  int seedCount=0;
  for(String seed:seeds){
   if(seedCount++>=6)break;
   try{
    JsonNode response=aniList.post().body(Map.of("query",query,"variables",Map.of("id",Integer.parseInt(seed)))).retrieve().body(JsonNode.class);
    JsonNode nodes=response==null?null:response.path("data").path("Media").path("recommendations").path("nodes");
    if(nodes==null||!nodes.isArray())continue;
    for(JsonNode node:nodes){
     JsonNode n=node.path("mediaRecommendation");
     if(n.isMissingNode()||! "MANGA".equals(n.path("type").asText())||n.path("isAdult").asBoolean(true))continue;
     String id=n.path("id").asText();
     JsonNode titleNode=n.path("title");String title=text(titleNode,"english",text(titleNode,"romaji","Untitled"));
     if(id.isBlank()||ownedIds.contains(id)||ownedTitles.contains(normalizeTitle(title)))continue;
     Map<String,Object> candidate=item("anilist",id,title,
      n.path("coverImage").path("extraLarge").asText(n.path("coverImage").path("large").asText("")),
      n.path("description").asText(""),n.path("format").asText("MANGA"),
      n.path("chapters").isNumber()?n.path("chapters").asInt():null,
      n.path("averageScore").asText(""),n.path("siteUrl").asText(""));
     candidate.put("aniListId",id);candidate.put("mangaDexId","");candidate.put("sourceBadges",List.of("AniList","Recommended"));
     ranked.putIfAbsent(id,candidate);
    }
   }catch(Exception ignored){ }
  }
  return Map.of("source","anilist-personalised","basedOn",seeds.size(),"results",new ArrayList<>(ranked.values()));
 }

 @GetMapping("/library") public List<MangaLibraryItem> library(){return library.findAll();}
 @PostMapping("/library")
 public ResponseEntity<?> save(@RequestBody MangaLibraryItem input){
  if(input.getSource()==null||input.getExternalId()==null||input.getTitle()==null||input.getTitle().isBlank())return ResponseEntity.badRequest().body(Map.of("message","source, externalId and title are required"));
  String source=input.getSource().toLowerCase(Locale.ROOT);
  if(!Set.of("anilist","mangadex").contains(source))return ResponseEntity.badRequest().body(Map.of("message","Unsupported source"));
  MangaLibraryItem x=library.findBySourceAndExternalId(source,input.getExternalId())
   .or(()->input.getAniListId()==null||input.getAniListId().isBlank()?Optional.empty():library.findByAniListId(input.getAniListId()))
   .or(()->input.getMangaDexId()==null||input.getMangaDexId().isBlank()?Optional.empty():library.findByMangaDexId(input.getMangaDexId()))
   .orElseGet(MangaLibraryItem::new);
  x.setSource(source);x.setExternalId(input.getExternalId());
  if(input.getAniListId()!=null&&!input.getAniListId().isBlank())x.setAniListId(input.getAniListId());
  if(input.getMangaDexId()!=null&&!input.getMangaDexId().isBlank())x.setMangaDexId(input.getMangaDexId());
  x.setTitle(input.getTitle());x.setCoverUrl(input.getCoverUrl());x.setSynopsis(input.getSynopsis());
  x.setFormat(input.getFormat());x.setSourceUrl(input.getSourceUrl());x.setTotalChapters(input.getTotalChapters());
  if(input.getStatus()!=null)x.setStatus(input.getStatus());if(input.getProgress()!=null)x.setProgress(Math.max(0,input.getProgress()));
  x.setUpdatedAt(Instant.now());return ResponseEntity.status(HttpStatus.OK).body(library.save(x));
 }
 @PutMapping("/library/{id}")
 public ResponseEntity<?> update(@PathVariable Long id,@RequestBody Map<String,Object> data){
  return library.findById(id).map(x->{if(data.containsKey("status"))x.setStatus(String.valueOf(data.get("status")));
   if(data.containsKey("progress"))x.setProgress(Math.max(0,Integer.parseInt(String.valueOf(data.get("progress")))));
   x.setUpdatedAt(Instant.now());return ResponseEntity.ok(library.save(x));}).orElseGet(()->ResponseEntity.notFound().build());
 }
 @DeleteMapping("/library/{id}") public ResponseEntity<Void> remove(@PathVariable Long id){if(!library.existsById(id))return ResponseEntity.notFound().build();library.deleteById(id);return ResponseEntity.noContent().build();}
 @ExceptionHandler(RestClientException.class) public ResponseEntity<?> providerError(RestClientException e){
  int status=e instanceof RestClientResponseException r&&r.getStatusCode().value()==429?429:502;
  return ResponseEntity.status(status).body(Map.of("message",status==429?"The manga provider rate limit was reached. Wait a moment and retry.":"Manga provider is temporarily unavailable."));
 }
}
