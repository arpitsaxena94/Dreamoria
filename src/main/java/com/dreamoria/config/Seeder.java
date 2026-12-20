package com.dreamoria.config;

import com.dreamoria.model.CharacterProfile;
import com.dreamoria.model.Location;
import com.dreamoria.model.World;
import com.dreamoria.repo.CharacterRepository;
import com.dreamoria.repo.LocationRepository;
import com.dreamoria.repo.WorldRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class Seeder {
    @Bean
    CommandLineRunner seed(WorldRepository worlds, LocationRepository locations, CharacterRepository characters) {
        return args -> {
            World world;
            if (worlds.count() == 0) {
                world = new World();
                world.setName("Dreamoria");
                world.setDescription("The first enchanted realm.");
                world.setTheme("Fantasy");
                world.setIcon("🏰");
                world = worlds.save(world);
            } else {
                world = worlds.findAll().get(0);
            }

            if (locations.count() == 0) {
                Location location = new Location();
                location.setName("Moonlit Kingdom");
                location.setDescription("A silver-lit castle.");
                location.setIcon("🌙");
                location.setMood("Peaceful");
                location.setWorldId(world.getId());
                locations.save(location);
            }

            if (characters.count() == 0) {
                CharacterProfile lumi = new CharacterProfile();
                lumi.setName("Lumi");
                lumi.setRole("Star Fairy");
                lumi.setIcon("🧚");
                lumi.setBio("Collects fallen stars.");
                lumi.setPersonality("Kind and curious");
                lumi.setWorldId(world.getId());
                characters.save(lumi);
            }

            // Seed the four original Dreamoria heroines individually.
            seedIfMissing(characters, world, "Seraphina Vale", "The Azure Oathkeeper", "🛡️",
                "Human • 27 • Knight-Commander",
                "A disciplined guardian of the Moonlit Kingdom. Seraphina protects the old roads between worlds and believes courage means standing between danger and the helpless.",
                "Steadfast, candid, protective and quietly humorous. Slow to trust, but unwavering once she gives her word.",
                "{\"strength\":92,\"agility\":70,\"intelligence\":82,\"magic\":38,\"charisma\":78}",
                "Oathbound; Tactical; Protective; Patient",
                "Carries every failure as a personal debt; struggles to ask for help.",
                "To keep the five realm-gates open without allowing any kingdom to conquer another.",
                "Her oath-sword was forged from the bell of a fallen watchtower. It warms when a sworn promise is broken.",
                "Counts the steps to every doorway; repairs damaged armour herself.",
                "Azure Aegis — creates a shield wall; Dawnsteel Arc — a precise radiant sword strike; Guardian's Call — draws danger away from allies.",
                "When the northern gate fell, Seraphina held the bridge until the last villagers crossed. The kingdom remembers the nameless knight who refused to retreat.",
                "Adult woman with a softly squared jaw, broad balanced cheekbones and a firm chin; deep blue eyes; long dark-brown hair; athletic build. Silver-and-blue plate armour, cobalt cloak, understated star crest. Regal, realistic fantasy portrait.",
                "Unlocks Oathflare after protecting an ally; later becomes Warden of the Five Roads.");

            seedIfMissing(characters, world, "Nyra Voss", "The Veilrunner", "🗡️",
                "Human • 24 • Scout and relic-runner",
                "A resourceful wanderer who slips through forgotten passages and retrieves dangerous relics before tyrants can claim them. Nyra knows the hidden paths beneath the Whispering Forest.",
                "Witty, observant, independent and compassionate beneath a guarded exterior. Prefers clever plans to fair fights.",
                "{\"strength\":62,\"agility\":96,\"intelligence\":88,\"magic\":54,\"charisma\":74}",
                "Stealthy; Resourceful; Perceptive; Loyal",
                "Avoids emotional commitments; can mistake secrecy for safety.",
                "No relic should own the person who carries it.",
                "Keeps a broken compass from her missing older sister and follows it whenever it points somewhere impossible.",
                "Gives people playful nicknames; leaves a silver thread at places she has safely passed.",
                "Umbral Step — short-range shadow dash; Echo Pin — marks a target's trail; Moonwire — traps foes with enchanted thread.",
                "Nyra grew up among the forest's abandoned border stations. After her sister vanished while tracking a stolen moonstone, Nyra became the realm's most elusive relic-runner.",
                "Adult woman with a softly squared jawline, defined but natural cheekbones and a strong chin; warm hazel eyes; dark wavy hair tied back; lean agile build. Black travel leathers, violet scarf and twin short blades. Moonlit stealth-fantasy portrait.",
                "Finds the compass's true direction and learns to share secrets with a trusted party.");

            seedIfMissing(characters, world, "Vespera Noct", "The Crimson Arcanist", "🔮",
                "Human • 31 • Royal sorceress",
                "A brilliant court mage whose forbidden research saved a city at a terrible cost. Vespera now seeks to master the rift-magic she once unleashed.",
                "Intelligent, poised, ambitious and fiercely self-controlled. Her sharp wit hides remorse and a fear of losing control.",
                "{\"strength\":48,\"agility\":66,\"intelligence\":98,\"magic\":99,\"charisma\":86}",
                "Arcane Scholar; Commanding; Determined; Strategic",
                "Pride and overconfidence; risks treating people as pieces in a grand design.",
                "Power is only justified when its consequences are accepted by the one who wields it.",
                "The surviving apprentices of her ruined tower; she secretly funds their sanctuary.",
                "Writes equations in the margins of old poetry; never removes her signet ring.",
                "Rift Lance — focused arcane bolt; Violet Ward — absorbs a spell; Ashen Reversal — turns a portion of incoming magic back on its caster.",
                "Vespera opened a sealed star-vault to stop an invading army. The victory fractured the sky above her city. Branded a villain, she has spent years repairing the damage in secret.",
                "Adult woman with a softly squared face, strong jaw and balanced cheekbones; dark eyes; long black hair; elegant posture. Crimson-and-black embroidered royal robes, antique gold details and violet arcane light. Dramatic dark-fantasy portrait.",
                "Learns to weave stable rifts and must choose between restoring her reputation and saving a rival realm.");

            seedIfMissing(characters, world, "Elowen Thorne", "The Verdant Seer", "🌿",
                "Sylvan • 29 • Grove-healer and oracle",
                "A gentle but resolute keeper of the Cloudberry Isles' living archives. Elowen hears memories carried by roots, rain and leaves, and protects the balance between nature and the realm-gates.",
                "Empathetic, patient, perceptive and quietly brave. Avoids violence but does not confuse kindness with surrender.",
                "{\"strength\":58,\"agility\":68,\"intelligence\":90,\"magic\":94,\"charisma\":89}",
                "Healer; Wise; Nature-bound; Diplomatic",
                "Takes on others' pain until she becomes exhausted; hesitates when a choice may harm one to save many.",
                "Every living thing deserves a chance to be heard.",
                "A tiny seed from the first world-tree, entrusted to her by the previous grove-keeper.",
                "Speaks to old trees before making decisions; collects pressed leaves in a journal.",
                "Verdant Mend — restorative nature magic; Rootbind — restrains enemies; Memory Bloom — reveals an echo of a place's past.",
                "Elowen was found as a child beneath a storm-split elder tree. The grove raised her, and the tree's memories slowly awakened her gift for reading the history hidden in living things.",
                "Adult sylvan woman with a softly squared jaw, gentle strong chin and broad balanced cheekbones; green eyes; long chestnut hair with small white blossoms; graceful build. Ivory dress, layered emerald mantle and living-wood staff. Enchanted forest portrait.",
                "Discovers the world-tree is connected to every realm and must decide what memories should remain buried.");
        };
    }

    private void seedIfMissing(CharacterRepository characters, World world, String name, String title, String icon,
            String identity, String bio, String personality, String stats, String traits, String flaws,
            String ideals, String bonds, String quirks, String abilities, String backstory,
            String visualProfile, String progression) {
        boolean exists = characters.findAll().stream().anyMatch(c -> name.equalsIgnoreCase(c.getName()));
        if (exists) return;

        CharacterProfile c = new CharacterProfile();
        c.setName(name);
        c.setRole(title);
        c.setIcon(icon);
        c.setWorldId(world.getId());
        String[] identityParts = identity.split(" • ");
        c.setRace(identityParts.length > 0 ? identityParts[0] : "Fantasy");
        c.setAge(identityParts.length > 1 ? identityParts[1] : "Adult");
        c.setGender("Female");
        c.setPronouns("she/her");
        c.setCategory("Original Character");
        c.setArchetype(title);
        c.setSetting("Dreamoria — The Five Realms");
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
        c.setProgression(progression);
        characters.save(c);
    }
}
