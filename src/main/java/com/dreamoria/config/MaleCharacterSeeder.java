package com.dreamoria.config;

import com.dreamoria.model.CharacterProfile;
import com.dreamoria.repo.CharacterRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

/**
 * Adds the four original Dreamoria male starter characters once.
 * Existing characters are preserved; matching names are not duplicated.
 */
@Component
public class MaleCharacterSeeder implements CommandLineRunner {

    private final CharacterRepository characters;

    public MaleCharacterSeeder(CharacterRepository characters) {
        this.characters = characters;
    }

    @Override
    public void run(String... args) {
        addIfMissing(kael());
        addIfMissing(zayden());
        addIfMissing(orion());
        addIfMissing(lucian());
    }

    private void addIfMissing(CharacterProfile character) {
        boolean exists = characters.findAll().stream()
                .anyMatch(existing -> existing.getName() != null
                        && existing.getName().equalsIgnoreCase(character.getName()));
        if (!exists) {
            characters.save(character);
        }
    }

    private CharacterProfile base(String name, String role, String archetype,
                                  String bio, String personality, String stats,
                                  String traits, String flaws, String ideals,
                                  String bonds, String quirks, String abilities,
                                  String backstory, String visualProfile) {
        CharacterProfile c = new CharacterProfile();
        c.setName(name);
        c.setRole(role);
        c.setIcon("⚔️");
        c.setArchetype(archetype);
        c.setCategory("Fantasy");
        c.setGender("Male");
        c.setPronouns("he/him");
        c.setAge("Adult");
        c.setBio(bio);
        c.setPersonality(personality);
        c.setStats(stats);
        c.setTraits(traits);
        c.setFlaws(flaws);
        c.setIdeals(ideals);
        c.setBonds(bonds);
        c.setQuirks(quirks);
        c.setAbilities(abilities);
        c.setBackstory(backstory);
        c.setVisualProfile(visualProfile);
        c.setProgression("Starter character; story progression and relationships can evolve through play.");
        return c;
    }

    private CharacterProfile kael() {
        return base(
                "Kael Draven", "Warrior / Protector", "The Stormborn Guardian",
                "A former royal guard who now protects border villages and forgotten kingdoms. Kael carries the burden of a failed oath and seeks to become a guardian by choice, not by command.",
                "Brave, loyal, disciplined, protective, and quietly compassionate.",
                "{\"attack\":95,\"defence\":90,\"magic\":75}",
                "Courageous; dependable; tactical under pressure",
                "Stubborn; takes blame for events beyond his control; slow to trust authority",
                "Power exists to protect those who cannot protect themselves.",
                "The people of the border villages and the memory of his fallen guard unit.",
                "Polishes his blade when anxious; remembers every promise.",
                "Thunder manipulation; defensive storm barriers; charged sword strikes.",
                "Once sworn to a royal house, Kael abandoned its corrupt command after civilians were sacrificed. He now travels as an independent protector.",
                "Adult male fantasy warrior; strong square jaw, broad cheekbones, focused storm-grey eyes, short dark ash-brown hair, athletic build; silver-blue practical armor with subtle lightning engravings; grounded heroic anime-fantasy style."
        );
    }

    private CharacterProfile zayden() {
        return base(
                "Zayden Crowe", "Assassin / Scout", "The Silent Phantom",
                "A quiet wanderer who can slip through shadows and uncover secrets others leave buried. Zayden works alone, but his choices reveal a hidden instinct to protect the vulnerable.",
                "Mysterious, observant, intelligent, reserved, and unexpectedly empathetic.",
                "{\"attack\":92,\"defence\":65,\"magic\":88}",
                "Stealthy; perceptive; resourceful",
                "Secretive; avoids emotional attachment; can mistake isolation for strength",
                "Truth should be uncovered, but never used carelessly.",
                "An unnamed mentor who taught him to survive the shadow roads.",
                "Speaks very little; notices tiny changes in a room; collects old keys.",
                "Shadow melding; silent movement; twin-dagger precision; decoy silhouettes.",
                "Raised among thieves, Zayden escaped a guild that used children as spies. He now searches for the people who kept the guild alive.",
                "Adult male shadow scout; angular square jaw, sharp observant eyes, tousled black hair, lean agile build; charcoal layered cloak, muted violet accents, twin daggers; cinematic dark-fantasy anime style."
        );
    }

    private CharacterProfile orion() {
        return base(
                "Orion Valcrest", "Mage / Strategist", "The Arcane Scholar",
                "A gifted scholar investigating the first source of Dreamoria's magic. Orion believes every spell leaves a trace and every mystery has a pattern.",
                "Calm, analytical, curious, patient, and principled.",
                "{\"attack\":65,\"defence\":70,\"magic\":100}",
                "Insightful; methodical; creative problem-solver",
                "Overthinks urgent decisions; can sound detached; pushes himself beyond his limits",
                "Knowledge should illuminate the world, never dominate it.",
                "His former academy and the mentor whose unfinished research he carries.",
                "Annotates everything; talks to his spellbook while thinking; dislikes unanswered questions.",
                "Time-slowing fields; spatial portals; arcane shields; glyph-based spells.",
                "After discovering that the academy concealed the origin of a dangerous spell, Orion left to continue the research independently and prevent its misuse.",
                "Adult male arcane mage; defined square jaw, thoughtful deep-blue eyes, medium-length chestnut hair, slender build; elegant indigo and violet robes with silver glyph details; luminous scholarly fantasy anime style."
        );
    }

    private CharacterProfile lucian() {
        return base(
                "Lucian Everhart", "Healer / Nature Guardian", "The Verdant Soul",
                "The last appointed guardian of an ancient enchanted forest. Lucian heals both living creatures and damaged land, while learning that compassion sometimes requires difficult choices.",
                "Gentle, wise, compassionate, patient, and quietly determined.",
                "{\"attack\":55,\"defence\":90,\"magic\":95}",
                "Empathetic; diplomatic; resilient; attentive to nature",
                "Avoids confrontation; carries too much responsibility; reluctant to ask for help",
                "Life is interconnected and deserves care, but balance must be defended.",
                "The forest spirits, its displaced inhabitants, and an old family promise.",
                "Gives names to plants; listens before speaking; keeps seeds from every place he visits.",
                "Restorative healing; roots and vines; nature wards; life-energy restoration.",
                "When the ancient forest began to wither, Lucian inherited its guardian staff and set out to discover why the land was losing its memory.",
                "Adult male nature healer; soft-square jaw, warm hazel-green eyes, wavy dark auburn hair, graceful athletic build; forest-green and muted-gold clothing, living-wood staff; serene organic high-fantasy anime style."
        );
    }
}
