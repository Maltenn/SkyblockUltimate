package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.SlayerCleanup.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Limits;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.NameTagText.*;
import io.github.maltenn.skyblockultimate.api.world.Sounds;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SlayerCleanupTest {
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private Instant now = Instant.EPOCH;
    private Map<String, Integer> quiet = Map.of();
    private long stopped = 50;
    private final List<Map<String, Object>> events = new ArrayList<>();

    @BeforeEach
    void start(@TempDir Path folder) {
        var modules = new GeneratedModule().modules().stream().map(m -> new ModuleDescriptor(m.id(),
                m.dependsOn(), m.features().stream().filter(f -> f.id().equals(Id.of("combat.slayer_cleanup"))).toList()));
        game = ReplayHarness.withServices(folder, () -> now, modules.toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        game.services().setSounds(new Sounds() {
            @Override public boolean available() { return true; }
            @Override public Subscription watch(Set<String> ids) { throw new AssertionError(); }
            @Override public boolean quietAvailable() { return true; }
            @Override public long quieted(Set<String> ids) { return stopped; }
            @Override public Subscription quiet(Map<String, Integer> gaps) {
                assertTrue(quiet.isEmpty());
                quiet = gaps;
                return () -> quiet = Map.of();
            }
        });
        game.services().triggers().listen(Id.of("slayer.cleanup_on"), events::add);
        game.services().triggers().listen(Id.of("slayer.cleanup_off"), events::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        enable(true);
    }

    private void enable(boolean enabled) {
        settings.set(Setting.toggle("combat.slayer_cleanup.enabled", false), enabled);
        game.kernel().features().refresh();
    }

    private void location(String mode) {
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, mode, null));
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private static Tag label(int id, String boss) {
        String text = "☠ " + boss + " 15M❤";
        return new Tag(id, text, List.of(new Span(text, 0, false)));
    }

    private void fight(String boss, int x) {
        List<SeenEntity> entities = new ArrayList<>();
        for (int id : List.of(1, 11)) {
            int pos = id == 1 ? x : -6;
            entities.add(new SeenEntity(id, SeenEntity.MOB, null, pos, 64, 0, 0.6, 2.9));
            entities.add(new SeenEntity(id + 1, SeenEntity.NAME_TAG, label(id + 1, boss).plain(), pos, 67.4, 0, 1, 2));
            entities.add(new SeenEntity(id + 2, SeenEntity.NAME_TAG, "02:41", pos, 67.1, 0, 1, 2));
            entities.add(new SeenEntity(id + 3, SeenEntity.NAME_TAG, "Spawned by: " + (id == 1 ? "Me" : "Other"),
                    pos, 66.8, 0, 1, 2));
        }
        game.accept(new Facts.Entities("Me", 0, 64, 0, entities));
    }

    @Test
    void closeOnlyAndTimeout() {
        location("combat_3");
        fight("Voidgloom Seraph", 8);
        assertEquals(Set.of("minecraft:large_smoke", "minecraft:flame", "minecraft:witch"),
                game.services().renderLimits().current().local().particles().iterator().next().types());
        assertEquals(8, game.services().renderLimits().current().local().particles().iterator().next().center().x(),
                "Around your boss, not around the other player's");
        settings.set(RADIUS, 4L);
        assertEquals(Limits.NONE, game.services().renderLimits().current());
        settings.set(RADIUS, 16L);
        fight("Voidgloom Seraph", 30);
        assertEquals(Limits.NONE, game.services().renderLimits().current());
        now = now.plusSeconds(6);
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of()));
        assertTrue(values.get(ACTIVE).isEmpty());
        assertEquals(List.of(Map.of("line", "enderman", "when", "fight"),
                Map.of("line", "enderman", "reason", "fight_end")), events);
    }

    @Test
    void activeLineAndRelease() {
        location("crimson_isle");
        settings.set(SPIDER_SOUNDS, "mute");
        fight("Inferno Demonlord", 4);
        assertTrue(quiet.isEmpty());
        settings.set(BLAZE_SOUNDS, "thin");
        assertEquals(2000, quiet.get("minecraft:entity.blaze.burn"));
        assertFalse(quiet.containsKey("minecraft:entity.spider.hurt"));
        stopped += 3;
        settings.set(BLAZE_SOUNDS, "mute");
        assertEquals(0, quiet.get("minecraft:entity.blaze.burn"));
        assertEquals(3L, values.get(SOUNDS).orElseThrow());
        assertEquals(6L, values.get(PARTICLES).orElseThrow());
        enable(false);
        assertTrue(quiet.isEmpty());
        assertEquals(Limits.NONE, game.services().renderLimits().current());
        assertTrue(game.services().nameTagText().edit(label(12, "Inferno Demonlord")).isEmpty());
        assertTrue(values.get(LINE).isEmpty());
        assertEquals("off", events.getLast().get("reason"));
    }

    @Test
    void svenAndKeepList() {
        location("hub");
        fight("Sven Packmaster", 4);
        var registry = game.services().nameTagText();
        assertTrue(registry.edit(label(2, "Sven Packmaster")).isEmpty());
        assertTrue(registry.edit(label(12, "Sven Packmaster")).orElseThrow().hidden());
        settings.set(KEEP_NAMES, "Friend, OTHER");
        assertTrue(registry.edit(label(12, "Sven Packmaster")).isEmpty());
    }

    @Test
    void hidingWinsOverAnEarlierRewrite() {
        var registry = game.services().nameTagText();
        var edit = Edit.text(List.of(new Span("Earlier", 0, false)));
        registry.add(Id.of("combat.mob_types"), tag -> Optional.of(edit));
        location("hub");
        fight("Sven Packmaster", 4);
        assertTrue(values.get(TAGS).orElseThrow() > 0);
        assertTrue(registry.edit(label(12, "Sven Packmaster")).orElseThrow().hidden());
        assertEquals(edit, registry.edit(label(2, "Sven Packmaster")).orElseThrow());
    }

    @Test
    void liveModesAndExcludedPlaces() {
        settings.set(SPIDER_SOUNDS, "mute");
        location("combat_1");
        fight("Tarantula Broodfather", 5);
        assertEquals(12, quiet.size());
        location("rift");
        settings.set(WITHER_DEDUPE, true);
        fight("Riftstalker Bloodfiend", 5);
        assertEquals(Map.of("minecraft:entity.wither.spawn", 50), quiet);
        for (String mode : List.of("garden", "dungeon")) {
            location(mode);
            fight("Tarantula Broodfather", 5);
            assertTrue(quiet.isEmpty());
            assertTrue(values.get(LINE).isEmpty());
        }
    }
}
