
package com.dreamoria.model;

import jakarta.persistence.*;

@Entity
@Table(name = "characters")
public class CharacterProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;
    private String role;
    private String icon;
    private Long worldId;
    private String archetype;
    private String setting;
    private String seed;
    private String image;
    private String externalSource;
    private String externalId;
    private String sourceUrl;
    private String race;
    private String age;
    private String pronouns;
    private String gender;
    private String sexuality;
    private String orientation;
    private String category;

    @Column(columnDefinition = "TEXT")
    private String bio;

    @Column(columnDefinition = "TEXT")
    private String personality;

    @Column(columnDefinition = "TEXT")
    private String stats;

    @Column(columnDefinition = "TEXT")
    private String traits;

    @Column(columnDefinition = "TEXT")
    private String flaws;

    @Column(columnDefinition = "TEXT")
    private String ideals;

    @Column(columnDefinition = "TEXT")
    private String bonds;

    @Column(columnDefinition = "TEXT")
    private String quirks;

    @Column(columnDefinition = "TEXT")
    private String abilities;

    @Column(columnDefinition = "TEXT")
    private String backstory;

    @Column(columnDefinition = "TEXT")
    private String visualProfile;

    @Column(columnDefinition = "TEXT")
    private String progression;

    @Column(columnDefinition = "TEXT")
    private String studioSettings;

    @Column(name = "character_memory", columnDefinition = "TEXT")
    private String characterMemory;

    public CharacterProfile() {
    }

    public Long getId() { return id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }

    public String getIcon() { return icon; }
    public void setIcon(String icon) { this.icon = icon; }

    public Long getWorldId() { return worldId; }
    public void setWorldId(Long worldId) { this.worldId = worldId; }

    public String getArchetype() { return archetype; }
    public void setArchetype(String archetype) { this.archetype = archetype; }

    public String getSetting() { return setting; }
    public void setSetting(String setting) { this.setting = setting; }

    public String getSeed() { return seed; }
    public void setSeed(String seed) { this.seed = seed; }
    public String getImage() { return image; }
    public void setImage(String image) { this.image = image; }
    public String getExternalSource() { return externalSource; }
    public void setExternalSource(String externalSource) { this.externalSource = externalSource; }
    public String getExternalId() { return externalId; }
    public void setExternalId(String externalId) { this.externalId = externalId; }
    public String getSourceUrl() { return sourceUrl; }
    public void setSourceUrl(String sourceUrl) { this.sourceUrl = sourceUrl; }
    public String getRace() { return race; }
    public void setRace(String race) { this.race = race; }
    public String getAge() { return age; }
    public void setAge(String age) { this.age = age; }
    public String getPronouns() { return pronouns; }
    public void setPronouns(String pronouns) { this.pronouns = pronouns; }
    public String getGender() { return gender; }
    public void setGender(String gender) { this.gender = gender; }
    public String getSexuality() { return sexuality; }
    public void setSexuality(String sexuality) { this.sexuality = sexuality; }
    public String getOrientation() { return orientation; }
    public void setOrientation(String orientation) { this.orientation = orientation; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }

    public String getBio() { return bio; }
    public void setBio(String bio) { this.bio = bio; }

    public String getPersonality() { return personality; }
    public void setPersonality(String personality) { this.personality = personality; }

    public String getStats() { return stats; }
    public void setStats(String stats) { this.stats = stats; }

    public String getTraits() { return traits; }
    public void setTraits(String traits) { this.traits = traits; }

    public String getFlaws() { return flaws; }
    public void setFlaws(String flaws) { this.flaws = flaws; }

    public String getIdeals() { return ideals; }
    public void setIdeals(String ideals) { this.ideals = ideals; }

    public String getBonds() { return bonds; }
    public void setBonds(String bonds) { this.bonds = bonds; }

    public String getQuirks() { return quirks; }
    public void setQuirks(String quirks) { this.quirks = quirks; }

    public String getAbilities() { return abilities; }
    public void setAbilities(String abilities) { this.abilities = abilities; }

    public String getBackstory() { return backstory; }
    public void setBackstory(String backstory) { this.backstory = backstory; }

    public String getVisualProfile() { return visualProfile; }
    public void setVisualProfile(String visualProfile) { this.visualProfile = visualProfile; }

    public String getProgression() { return progression; }
    public void setProgression(String progression) { this.progression = progression; }

    public String getStudioSettings() { return studioSettings; }
    public void setStudioSettings(String studioSettings) { this.studioSettings = studioSettings; }

    public String getCharacterMemory() { return characterMemory; }
    public void setCharacterMemory(String characterMemory) { this.characterMemory = characterMemory; }
}
