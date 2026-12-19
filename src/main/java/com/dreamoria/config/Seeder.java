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
                CharacterProfile character = new CharacterProfile();
                character.setName("Lumi");
                character.setRole("Star Fairy");
                character.setIcon("🧚");
                character.setBio("Collects fallen stars.");
                character.setPersonality("Kind and curious");
                character.setWorldId(world.getId());
                characters.save(character);
            }
        };
    }
}
