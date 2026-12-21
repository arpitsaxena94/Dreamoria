
package com.dreamoria.controller;

import com.dreamoria.model.*;
import com.dreamoria.repo.*;
import com.dreamoria.repo.DreamerRepository;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
@CrossOrigin(origins = "*")
public class CrudController {

    private final WorldRepository worlds;
    private final LocationRepository locations;
    private final CharacterRepository chars;
    private final DreamerRepository dreamers;

    public CrudController(                  
            WorldRepository w,
            LocationRepository l,
            CharacterRepository c,
           DreamerRepository d) {

        this.worlds = w;
        this.locations = l;
        this.chars = c;
        this.dreamers = d;
    }

    // HEALTH CHECK
    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "UP");
    }

    // ================= WORLDS =================

    @GetMapping("/worlds")
    public List<World> getWorlds() {
        return worlds.findAll();
    }

    @PostMapping("/worlds")
    public World addWorld(@RequestBody World x) {
        return worlds.save(x);
    }

    @PutMapping("/worlds/{id}")
    public ResponseEntity<World> editWorld(
            @PathVariable Long id,
            @RequestBody World x) {

        return worlds.findById(id)
                .map(o -> {
                    o.setName(x.getName());
                    o.setDescription(x.getDescription());
                    o.setTheme(x.getTheme());
                    o.setIcon(x.getIcon());

                    return ResponseEntity.ok(worlds.save(o));
                })
                .orElseGet(() ->
                        ResponseEntity.<World>notFound().build());
    }

    @DeleteMapping("/worlds/{id}")
    public ResponseEntity<Void> deleteWorld(@PathVariable Long id) {

        if (!worlds.existsById(id)) {
            return ResponseEntity.notFound().build();
        }

        worlds.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    // ================= LOCATIONS =================

    @GetMapping("/locations")
    public List<Location> getLocations() {
        return locations.findAll();
    }

    @PostMapping("/locations")
    public Location addLocation(@RequestBody Location x) {
        return locations.save(x);
    }

    @PutMapping("/locations/{id}")
    public ResponseEntity<Location> editLocation(
            @PathVariable Long id,
            @RequestBody Location x) {

        return locations.findById(id)
                .map(o -> {
                    o.setName(x.getName());
                    o.setDescription(x.getDescription());
                    o.setIcon(x.getIcon());
                    o.setMood(x.getMood());
                    o.setWorldId(x.getWorldId());

                    return ResponseEntity.ok(locations.save(o));
                })
                .orElseGet(() ->
                        ResponseEntity.<Location>notFound().build());
    }

    @DeleteMapping("/locations/{id}")
    public ResponseEntity<Void> deleteLocation(@PathVariable Long id) {

        if (!locations.existsById(id)) {
            return ResponseEntity.notFound().build();
        }

        locations.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    // ================= CHARACTERS =================

    @GetMapping("/characters")
    public List<CharacterProfile> getCharacters() {
        return chars.findAll();
    }

    @PostMapping("/characters")
    public CharacterProfile addCharacter(
            @RequestBody CharacterProfile x) {
        return chars.save(x);
    }

    @PutMapping("/characters/{id}")
    public ResponseEntity<CharacterProfile> editCharacter(
            @PathVariable Long id,
            @RequestBody CharacterProfile x) {

        return chars.findById(id)
                .map(o -> {
                    o.setName(x.getName());
                    o.setRole(x.getRole());
                    o.setIcon(x.getIcon());
                    o.setBio(x.getBio());
                    o.setPersonality(x.getPersonality());
                    o.setWorldId(x.getWorldId());
                    o.setArchetype(x.getArchetype()); o.setSetting(x.getSetting()); o.setSeed(x.getSeed());
                    if (x.getImage() != null) o.setImage(x.getImage());
                    if (x.getExternalSource() != null) o.setExternalSource(x.getExternalSource());
                    if (x.getExternalId() != null) o.setExternalId(x.getExternalId());
                    if (x.getSourceUrl() != null) o.setSourceUrl(x.getSourceUrl());
                    o.setRace(x.getRace());
                    o.setAge(x.getAge());
                    o.setPronouns(x.getPronouns());
                    o.setGender(x.getGender());
                    o.setSexuality(x.getSexuality());
                    o.setOrientation(x.getOrientation());
                    o.setCategory(x.getCategory());
                    o.setStats(x.getStats()); o.setTraits(x.getTraits()); o.setFlaws(x.getFlaws());
                    o.setIdeals(x.getIdeals()); o.setBonds(x.getBonds()); o.setQuirks(x.getQuirks());
                    o.setAbilities(x.getAbilities()); o.setBackstory(x.getBackstory());
                    if (x.getVisualProfile() != null) o.setVisualProfile(x.getVisualProfile());
                    if (x.getProgression() != null) o.setProgression(x.getProgression());
                    return ResponseEntity.ok(chars.save(o));
                })
                .orElseGet(() ->
                        ResponseEntity.<CharacterProfile>notFound().build());
    }

    @DeleteMapping("/characters/{id}")
    public ResponseEntity<Void> deleteCharacter(
            @PathVariable Long id) {

        if (!chars.existsById(id)) {
            return ResponseEntity.notFound().build();
        }

        chars.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    // ================= DREAMERS =================

    @GetMapping("/dreamers")
    public List<Dreamer> getDreamers() {
        return dreamers.findAll();
    }

    @PostMapping("/dreamers")
    public ResponseEntity<Dreamer> addDreamer(
            @RequestBody Dreamer x) {

        if (x.getUsername() == null
                || x.getUsername().isBlank()
                || x.getName() == null
                || x.getName().isBlank()) {

            return ResponseEntity.badRequest().build();
        }

        x.setUsername(x.getUsername().trim().toLowerCase());
        x.setName(x.getName().trim());

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(dreamers.save(x));
    }

    @PutMapping("/dreamers/{id}")
    public ResponseEntity<Dreamer> editDreamer(
            @PathVariable Long id,
            @RequestBody Dreamer x) {

        if (x.getUsername() == null
                || x.getUsername().isBlank()
                || x.getName() == null
                || x.getName().isBlank()) {

            return ResponseEntity.badRequest().build();
        }

        return dreamers.findById(id)
                .map(o -> {
                    o.setName(x.getName().trim());
                    o.setUsername(
                            x.getUsername().trim().toLowerCase()
                    );

                    return ResponseEntity.ok(dreamers.save(o));
                })
                .orElseGet(() ->
                        ResponseEntity.<Dreamer>notFound().build());
    }

    @DeleteMapping("/dreamers/{id}")
    public ResponseEntity<Void> deleteDreamer(
            @PathVariable Long id) {

        if (!dreamers.existsById(id)) {
            return ResponseEntity.notFound().build();
        }

        dreamers.deleteById(id);
        return ResponseEntity.noContent().build();
    }
}
