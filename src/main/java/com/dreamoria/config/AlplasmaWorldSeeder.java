package com.dreamoria.config;

import com.dreamoria.model.CharacterProfile;
import com.dreamoria.model.World;
import com.dreamoria.repo.CharacterRepository;
import com.dreamoria.repo.WorldRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Creates the Alplasma world and places the eight original starter characters in it.
 * Runs after the other starter-character seeders so their records already exist.
 */
@Component
@Order(Ordered.LOWEST_PRECEDENCE)
public class AlplasmaWorldSeeder implements CommandLineRunner {

    private final WorldRepository worlds;
    private final CharacterRepository characters;

    public AlplasmaWorldSeeder(WorldRepository worlds, CharacterRepository characters) {
        this.worlds = worlds;
        this.characters = characters;
    }

    @Override
    public void run(String... args) {
        World world = worlds.findAll().stream()
                .filter(w -> w.getName() != null && w.getName().equalsIgnoreCase("alplasma"))
                .findFirst()
                .orElseGet(() -> {
                    World created = new World();
                    created.setName("alplasma");
                    created.setDescription("A newly discovered fantasy realm where the eight original guardians, mages, scouts and seers begin their shared story.");
                    created.setTheme("Fantasy Adventure");
                    created.setIcon("🌌");
                    return worlds.save(created);
                });

        List<String> names = List.of(
                "Seraphina Vale", "Nyra Voss", "Vespera Noct", "Elowen Thorne",
                "Kael Draven", "Zayden Crowe", "Orion Valcrest", "Lucian Everhart"
        );

        Map<String, CharacterProfile> byName = characters.findAll().stream()
                .filter(c -> c.getName() != null)
                .collect(Collectors.toMap(
                        c -> c.getName().toLowerCase(),
                        Function.identity(),
                        (first, ignored) -> first
                ));

        Map<String, String[]> portraits = Map.of(
                "seraphina vale", new String[] {
                        "https://cdn.pixabay.com/photo/2022/09/20/18/31/woman-7468518_1280.jpg",
                        "7468518", "https://pixabay.com/illustrations/woman-fantasy-portrait-warrior-7468518/"
                },
                "nyra voss", new String[] {
                        "https://cdn.pixabay.com/photo/2019/07/22/03/45/female-4354079_1280.png",
                        "4354079", "https://pixabay.com/illustrations/female-elf-fantasy-woman-magic-4354079/"
                },
                "vespera noct", new String[] {
                        "https://cdn.pixabay.com/photo/2025/01/08/02/22/mage-9318049_1280.jpg",
                        "9318049", "https://pixabay.com/illustrations/mage-sorceress-princess-anime-9318049/"
                },
                "elowen thorne", new String[] {
                        "https://cdn.pixabay.com/photo/2021/01/27/05/25/elf-5953577_1280.jpg",
                        "5953577", "https://pixabay.com/photos/elf-fairy-druid-5953577/"
                },
                "kael draven", new String[] {
                        "https://cdn.pixabay.com/photo/2020/11/22/22/17/male-5768177_1280.png",
                        "5768177", "https://pixabay.com/illustrations/male-character-man-avatar-5768177/"
                },
                "zayden crowe", new String[] {
                        "https://cdn.pixabay.com/photo/2019/06/09/15/27/fantasy-4262318_1280.jpg",
                        "4262318", "https://pixabay.com/illustrations/fantasy-male-portrait-serious-4262318/"
                },
                "orion valcrest", new String[] {
                        "https://cdn.pixabay.com/photo/2020/08/12/16/01/man-5483029_1280.jpg",
                        "5483029", "https://pixabay.com/illustrations/man-character-wizard-fantasy-magic-5483029/"
                },
                "lucian everhart", new String[] {
                        "https://cdn.pixabay.com/photo/2023/08/10/16/50/man-8182047_1280.png",
                        "8182047", "https://pixabay.com/illustrations/man-druid-wizard-ancient-medieval-8182047/"
                }
        );

        for (String name : names) {
            CharacterProfile character = byName.get(name.toLowerCase());
            if (character == null) {
                continue;
            }

            boolean changed = false;
            if (!world.getId().equals(character.getWorldId())) {
                character.setWorldId(world.getId());
                changed = true;
            }

            String[] portrait = portraits.get(name.toLowerCase());
            if (portrait != null) {
                if (!portrait[0].equals(character.getImage())) {
                    character.setImage(portrait[0]);
                    changed = true;
                }
                if (!"Pixabay".equals(character.getExternalSource())) {
                    character.setExternalSource("Pixabay");
                    changed = true;
                }
                if (!portrait[1].equals(character.getExternalId())) {
                    character.setExternalId(portrait[1]);
                    changed = true;
                }
                if (!portrait[2].equals(character.getSourceUrl())) {
                    character.setSourceUrl(portrait[2]);
                    changed = true;
                }
            }

            if (changed) {
                characters.save(character);
            }
        }
    }
}
