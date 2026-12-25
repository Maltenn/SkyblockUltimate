package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.EndermanSounds.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.world.Sounds;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class EndermanSoundsTest {
    private static final String SOUND = "minecraft:entity.enderman.";
    private final List<Map<String, Integer>> filters = new ArrayList<>();
    private ReplayHarness game;
    private Settings settings;
    private int installed;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        settings = game.kernel().settings();
        settings.set(Setting.toggle("combat.enderman_sounds.enabled", false), true);
    }

    private void soundHook() {
        game.services().setSounds(new Sounds() {
            @Override public boolean available() { return true; }
            @Override public boolean quietAvailable() { return true; }
            @Override public Subscription watch(Set<String> ids) {
                // Fire Freeze listens for its own sounds.
                assertTrue(ids.stream().noneMatch(id -> id.startsWith(SOUND)), ids.toString());
                return () -> {};
            }
            @Override public Subscription quiet(Map<String, Integer> gaps) {
                installed++;
                filters.add(gaps);
                return () -> assertTrue(filters.remove(gaps));
            }
        });
    }

    private void location(String mode) {
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, mode, null));
    }

    private void progress(String text) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("Slayer Quest"),
                GameText.of("Voidgloom Seraph IV"), GameText.of(text))));
    }

    @Test
    void separateGroupsAndScope() {
        soundHook();
        location("combat_3");
        assertEquals(Map.of(SOUND + "ambient", 0, SOUND + "scream", 0, SOUND + "stare", 0,
                SOUND + "hurt", 0, SOUND + "death", 0), filters.getFirst());
        settings.set(GAP, 5L);
        assertEquals(1, installed);
        settings.set(CALLS, "keep");
        settings.set(HITS, "thin");
        assertEquals(Map.of(SOUND + "hurt", 5000, SOUND + "death", 5000), filters.getFirst());
        settings.set(HITS, "keep");
        assertTrue(filters.isEmpty());
        settings.set(CALLS, "thin");
        assertEquals(3, filters.getFirst().size());
        location("hub");
        assertTrue(filters.isEmpty());
        location("the_end");
        assertTrue(game.session().values().get(ACTIVE).orElseThrow());
        settings.set(Setting.toggle("combat.enderman_sounds.enabled", false), false);
        game.kernel().features().refresh();
        assertTrue(filters.isEmpty());
    }

    @Test
    void voidgloomPausesOnlyOurRules() {
        soundHook();
        settings.set(Setting.toggle("combat.slayer_cleanup.enabled", false), true);
        settings.set(SlayerCleanup.WHEN, "quest");
        settings.set(SlayerCleanup.ENDERMAN_SOUNDS, "thin");
        settings.set(KEEP_IN_FIGHT, true);
        location("combat_3");
        progress("100/2000 Combat XP");
        assertEquals(2, filters.size());
        progress("Slay the boss!");
        assertEquals(1, filters.size());
        assertTrue(filters.getFirst().get(SOUND + "hurt") > 0);
        progress("10/2000 Combat XP");
        assertEquals(2, filters.size());
        assertEquals(0, filters.getLast().get(SOUND + "hurt"));
    }

    @Test
    void noPlaybackHook() {
        location("combat_3");
        assertFalse(game.session().values().get(AVAILABLE).orElseThrow());
        assertFalse(game.session().values().get(ACTIVE).orElseThrow());
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }
}
