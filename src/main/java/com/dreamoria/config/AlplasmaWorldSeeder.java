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

        for (String name : names) {
            CharacterProfile character = byName.get(name.toLowerCase());
            if (character != null && !world.getId().equals(character.getWorldId())) {
                character.setWorldId(world.getId());
                characters.save(character);
            }
        }
    }
}
