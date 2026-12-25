package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.world.Sounds;
import io.github.maltenn.skyblockultimate.core.world.SoundQuietRegistry;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TreeQuietTest {
    private static final String TREE = "minecraft:entity.creaking.death";
    private static final String GALATEA = "foraging_2", PARK = "foraging_1";
    private static final Setting<Boolean> ENABLED = Setting.toggle("foraging.tree_quiet.enabled", false);
    private SoundQuietRegistry rules;
    private ReplayHarness game;
    private Settings settings;
    private int open;

    @BeforeEach
    void start(@TempDir Path folder) {
        rules = new SoundQuietRegistry();
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().stream().map(m -> new ModuleDescriptor(m.id(), m.dependsOn(),
                        m.features().stream().filter(f -> f.id().value().equals("foraging.tree_quiet")).toList()))
                        .toArray(ModuleDescriptor[]::new));
        game.services().setSounds(new Sounds() {
            @Override public boolean available() { return true; }
            @Override public Subscription watch(Set<String> ids) { throw new AssertionError(); }
            @Override public Subscription quiet(Level level) {
                var rule = rules.add(level);
                open++;
                return new Subscription() {
                    private boolean closed;

                    @Override public void close() {
                        if (closed) return;
                        closed = true;
                        open--;
                        rule.close();
                    }
                };
            }
        });
        settings = game.kernel().settings();
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
        assertTrue(open <= 1, open + " rules at once");
    }

    private void enable(boolean on) {
        settings.set(ENABLED, on);
        game.kernel().features().refresh();
    }

    private void warp(String server, String island) {
        game.warp(server, island, "Apple", "11111111-1111-1111-1111-111111111111");
    }

    private float volume() { return rules.gain(TREE, 1); }

    @Test
    void untouchedUntilSwitchedOnAndAgainAfterwards() {
        warp("mini1", GALATEA);
        assertEquals(1, volume());
        enable(true);
        assertEquals(.25f, volume());
        assertEquals(1, rules.gain("minecraft:entity.creaking.ambient", 1));
        enable(false);
        assertEquals(1, volume());
        assertFalse(rules.adjusting());
        assertEquals(0, open);
    }

    @Test
    void silentAndFullAreBothPossible() {
        warp("mini1", PARK);
        enable(true);
        settings.set(TreeQuiet.VOLUME, 0L);
        assertEquals(0, volume());
        settings.set(TreeQuiet.VOLUME, 100L);
        assertEquals(1, volume());
        assertEquals(0, open);
        settings.set(TreeQuiet.VOLUME, 60L);
        assertEquals(.6f, volume());
    }

    @Test
    void eachChoiceStaysOnItsOwnIslands() {
        enable(true);
        settings.set(TreeQuiet.VOLUME, 80L);
        settings.set(TreeQuiet.CUSTOM, 10L);
        warp("mini1", GALATEA);
        assertEquals(.1f, volume());
        settings.set(TreeQuiet.VOLUME, 70L);
        assertEquals(.1f, volume());
        warp("mini2", PARK);
        assertEquals(.7f, volume());
        settings.set(TreeQuiet.CUSTOM, 0L);
        assertEquals(.7f, volume());
        warp("mini3", GALATEA);
        assertEquals(0, volume());
    }

    @Test
    void warpsNeverStackOrDropTheRule() {
        enable(true);
        for (int i = 0; i < 5; i++) {
            warp("mini" + i, GALATEA);
            assertEquals(.25f, volume());
            assertEquals(1, open);
        }
        settings.set(TreeQuiet.CUSTOM, 100L);
        warp("mini6", GALATEA);
        assertEquals(1, volume());
        assertEquals(0, open);
    }
}
