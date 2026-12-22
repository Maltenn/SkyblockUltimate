package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.DungeonTags;
import io.github.maltenn.skyblockultimate.api.world.Sounds;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.core.render.RenderLimitRegistry;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DungeonCleanupTest {
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private RenderLimitRegistry registry;
    private int mutes;
    private List<Id> initialWidgets;

    @BeforeEach
    void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().iterator().next();
        var cleanup = module.features().stream().filter(f -> f.id().value().equals("dungeons.cleanup"))
                .findFirst().orElseThrow();
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new ModuleDescriptor(module.id(), module.dependsOn(), List.of(cleanup)));
        game.services().setSounds(new Sounds() {
            @Override public boolean available() { return true; }
            @Override public Subscription watch(Set<String> ids) { return () -> {}; }
            @Override public Subscription quiet(Map<String, Integer> rules) {
                assertEquals(26, rules.size());
                assertEquals(0, rules.get("minecraft:block.note_block.harp"));
                assertTrue(rules.keySet().stream().allMatch(id -> id.startsWith("minecraft:block.note_block.")));
                mutes++;
                return () -> mutes--;
            }
        });
        var services = game.kernel().services();
        settings = services.get(Settings.class);
        values = services.get(Values.class);
        registry = (RenderLimitRegistry) services.get(RenderLimits.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        initialWidgets = List.copyOf(game.hud().widgets());
        visit("mini1", "dungeon");
    }

    private void visit(String server, String mode) {
        game.accept(new Facts.Location(server, "SKYBLOCK", null, mode, null));
    }

    private void line(String line) {
        game.accept(new Facts.Chat(GameText.of(line), false));
    }

    @AfterEach
    void quiet() {
        assertEquals(initialWidgets, game.hud().widgets());
        assertTrue(game.alerts().isEmpty());
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    @Test
    void missingHookThenStablePlanAndShutdown() {
        game.ticks(20);
        assertTrue(values.get(DungeonCleanup.ACTIVE).orElseThrow());
        assertFalse(values.get(DungeonCleanup.AVAILABLE).orElseThrow());
        assertFalse(game.session().mobs().wanted());
        registry.reportProps(true, 12, 0);
        game.ticks(5);
        assertTrue(game.session().mobs().wanted());
        var input = new Facts.Entities("Me", 0, 0, 0, List.of(
                new Facts.SeenEntity(42, Facts.SeenEntity.NAME_TAG, "Superboom TNT", 0, 1, 0, 0, 0)));
        game.accept(input).ticks(20);
        assertEquals(Set.of(42), registry.current().props().ids());
        assertEquals(12L, values.get(DungeonCleanup.HIDDEN).orElseThrow());
        assertTrue(values.get(DungeonCleanup.AVAILABLE).orElseThrow());
        long version = registry.version();
        game.accept(input).ticks(20);
        assertEquals(version, registry.version());
        for (var setting : List.of(DungeonCleanup.PROPS, DungeonCleanup.SKULLS, DungeonCleanup.HEALER)) {
            settings.set(setting, false);
        }
        game.ticks(5);
        assertFalse(game.session().mobs().wanted());
        assertTrue(registry.current().props().ids().isEmpty());
        settings.set(Setting.toggle("dungeons.cleanup.enabled", true), false);
        game.kernel().features().refresh();
        assertEquals(RenderLimits.Limits.NONE, registry.current());
        assertTrue(values.get(DungeonCleanup.ACTIVE).isEmpty());
        assertTrue(values.get(DungeonCleanup.HIDDEN).isEmpty());
        assertTrue(values.get(DungeonCleanup.END).isEmpty());
        assertTrue(values.get(DungeonCleanup.AVAILABLE).isEmpty());
    }

    @Test
    void endScoreTransferAndLeave() {
        line(" ☠ Defeated Bonzo");
        game.ticks(5);
        assertFalse(registry.current().endScene().hide());
        assertEquals(0, mutes);
        visit("mini2", "dungeon");
        settings.set(DungeonCleanup.CLEAN_END, true);
        line(" ☠ Defeated Necron in 6m 23s");
        game.ticks(20);
        assertTrue(registry.current().endScene().keepPlayers());
        assertTrue(values.get(DungeonCleanup.END).orElseThrow());
        assertEquals(0, registry.current().particlePercent());
        assertEquals(initialWidgets, game.hud().widgets());
        assertEquals(1, mutes);
        settings.set(DungeonCleanup.END_MUSIC, false);
        settings.set(DungeonCleanup.END_PLAYERS, false);
        game.ticks(5);
        assertEquals(0, mutes);
        assertFalse(registry.current().endScene().keepPlayers());
        settings.set(DungeonCleanup.END_MUSIC, true);
        game.ticks(5);
        assertEquals(1, mutes);
        line("Team Score: 300 (S+)");
        assertEquals(0, mutes);
        assertTrue(registry.current().endScene().hide());
        visit("mini3", "dungeon");
        game.ticks(5);
        assertFalse(registry.current().endScene().hide());
        line(" ☠ Defeated Bonzo");
        assertEquals(1, mutes);
        visit("mini4", "dungeon_hub");
        assertEquals(0, mutes);
        assertEquals(RenderLimits.Limits.NONE, registry.current());
    }

    @Test
    void catalogueEvidence() {
        var entries = game.session().patterns().entries();
        for (var tag : List.of(DungeonTags.ORB, DungeonTags.SUPERBOOM, DungeonTags.FLESH,
                DungeonTags.STONE, DungeonTags.BLESSING)) {
            var entry = entries.stream().filter(e -> e.declared().equals(tag)).findFirst().orElseThrow();
            assertEquals(tag == DungeonTags.ORB ? Confidence.UNVERIFIED : Confidence.OBSERVED, entry.confidence());
        }
    }
}
