package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.world.Sounds;
import io.github.maltenn.skyblockultimate.core.world.SoundQuietRegistry;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class QuietTest {
    @Test void volumeAndScope(@TempDir Path folder) {
        var modules = new GeneratedModule().modules().stream().map(m -> new ModuleDescriptor(m.id(),
                m.dependsOn(), m.features().stream().filter(f -> f.id().value().endsWith("_quiet")).toList()));
        var game = ReplayHarness.withServices(folder, () -> Instant.EPOCH, modules.toArray(ModuleDescriptor[]::new));
        var rules = new SoundQuietRegistry();
        game.services().setSounds(new Sounds() {
            @Override public boolean available() { return true; }
            @Override public Subscription watch(Set<String> ids) { throw new AssertionError(); }
            @Override public Subscription quiet(Level level) { return rules.add(level); }
        });
        String profile = "11111111-1111-1111-1111-111111111111";
        game.warp("mini1", "foraging_2", "Apple", profile);
        assertFalse(rules.adjusting());
        var settings = game.kernel().settings();
        for (String name : List.of("fusion", "tree"))
            settings.set(Setting.toggle("foraging." + name + "_quiet.enabled", false), true);
        game.kernel().features().refresh();
        String blast = "minecraft:entity.firework_rocket.blast";
        for (String id : List.of(blast, blast + "_far")) {
            assertEquals(0, rules.gain(id, 20));
            for (float volume : new float[]{1, 19.99f, 21}) assertEquals(1, rules.gain(id, volume));
        }
        assertEquals(1, rules.gain(blast + "_other", 20));
        String tree = "minecraft:entity.creaking.death";
        settings.set(TreeQuiet.CUSTOM, 40L);
        assertEquals(.4f, rules.gain(tree, 1));
        game.warp("mini2", "foraging_3", "Apple", profile);
        assertEquals(1, rules.gain(blast, 20));
        assertEquals(.4f, rules.gain(tree, 20));
        game.warp("mini3", "foraging_1", "Apple", profile);
        assertEquals(.25f, rules.gain(tree, 1));
        settings.set(TreeQuiet.VOLUME, 100L);
        assertFalse(rules.adjusting());
        assertTrue(game.errors().isEmpty());
    }
}
