package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Look;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.hud.HudSpace;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class VoidHeadsTest {
    private static final SeenEntity FRONT = head(8, 0, 4);
    private static final SeenEntity LEFT = head(9, 3, 0);
    private static final ValueKey<Boolean> VISIBLE = ValueKey.of("combat.void_heads_visible", Boolean.class);
    private final List<Map<String, Object>> danger = new ArrayList<>();
    private final List<Map<String, Object>> breaks = new ArrayList<>();
    private final List<Map<String, Object>> clears = new ArrayList<>();
    private final List<Map<String, Object>> waves = new ArrayList<>();
    private ReplayHarness game;
    private Values values;
    private long now;
    private Look look;

    @BeforeEach
    void setup(@TempDir Path folder) {
        var ids = Set.of("combat.void_heads", "combat.void_glyph", "combat.slayer");
        var module = new GeneratedModule().modules().iterator().next();
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                        .filter(f -> ids.contains(f.id().value())).toList()));
        values = game.kernel().services().get(Values.class);
        game.showEveryCard(); // the card is one to add: the Slayer card counts the heads
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.of(new Vec3(0, 64, 0)); }
            public Optional<Look> look() { return Optional.ofNullable(look); }
        });
        var triggers = game.services().triggers();
        triggers.listen(Id.of("slayer.void_heads_wave"), waves::add);
        triggers.listen(Id.of("slayer.void_heads_danger"), danger::add);
        triggers.listen(Id.of("slayer.void_head_broken"), breaks::add);
        triggers.listen(Id.of("slayer.void_heads_cleared"), clears::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        visit("combat_3");
        game.kernel().settings().set(SlayerTracker.SPAWN_ALERT, false);
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("Slayer Quest"),
                GameText.of("Voidgloom Seraph IV"), GameText.of("Slay the boss!"))));
        health(40000);
        game.kernel().settings().set(VoidGlyphs.SHOW_SKULLS, false);
    }

    private void health(int max) {
        game.accept(new Facts.Chat(GameText.of("500/" + max + "\ue010"), true));
    }

    private void visit(String island) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, island, null));
    }

    private static SeenEntity head(int id, int x, int z) {
        return new SeenEntity(id, SeenEntity.HEAD, "texture:test", x, 64, z, .5, 1.975, 3L);
    }

    private void read(String owner, SeenEntity... extras) {
        var entities = new ArrayList<>(List.of(extras));
        entities.add(new SeenEntity(1, SeenEntity.MOB, null, 3, 64, 0, .6, 2.9));
        entities.add(new SeenEntity(2, SeenEntity.NAME_TAG, "☠ Voidgloom Seraph 15M❤", 3, 67.4, 0, .5, 2));
        entities.add(new SeenEntity(3, SeenEntity.NAME_TAG, "Spawned by: " + owner, 3, 66.8, 0, .5, 2));
        game.accept(new Facts.Entities("Me", 0, 64, 0, entities));
    }

    private void tick(long millis) {
        now = millis;
        game.ticks(2);
    }

    @AfterEach
    void clean() {
        assertEquals(List.of(), game.errors());
    }

    private String hud() {
        var canvas = new TextCanvas(200, 100);
        game.hud().frame(canvas, new HudSpace(1200, 900, 1, 1), Map.of(), null);
        return canvas.toString();
    }

    @Test
    void warningAndTimersWithoutLook() {
        read("Me", FRONT, LEFT);
        read("Me", FRONT, LEFT);
        tick(300);
        assertEquals(List.of(Map.of("count", 2L)), waves);
        assertEquals(List.of(Map.of("count", 2L, "dps", 8000L, "percent", 20.0)), danger);
        assertEquals(1, game.alerts().stream().filter("title 2 heads"::equals).count());
        assertEquals(8000L, values.get(VoidHeads.DPS).orElseThrow());
        assertEquals("unavailable", values.get(VoidHeads.AIM).orElseThrow());
        assertEquals(.3, values.get(VoidHeads.OLDEST).orElseThrow());
        assertEquals("Nukekubi heads", game.hud().name(Id.of("combat.void_heads")));
        String card = hud();
        assertTrue(card.contains("Look direction unknown") && card.contains("~8k/s"), card);
        var shapes = game.services().worldShapes().shapes();
        assertEquals(2, shapes.size());
        assertTrue(shapes.stream().allMatch(s -> s instanceof Shape.Label l && !l.throughWalls()
                && !l.showDistance() && l.text().equals("0.3s") && l.position().y() == 65.15));
        game.kernel().settings().set(Setting.toggle("combat.void_heads.enabled", true), false);
        game.kernel().features().refresh();
        game.ticks(2);
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        assertTrue(values.get(VoidHeads.DPS).isEmpty());
    }

    @Test
    void lookBreakAndSession() {
        look = new Look(0, 0);
        read("Me", FRONT, LEFT);
        tick(300);
        assertEquals("on", values.get(VoidHeads.AIM).orElseThrow());
        assertEquals(.6, values.get(VoidHeads.GAZE).orElseThrow());
        assertTrue(hud().contains("Keep looking ●"));
        game.hud().setExpanded(true);
        String expanded = hud();
        assertTrue(expanded.contains("Keep looking") && expanded.contains("Oldest") && expanded.contains("Damage"), expanded);
        assertTrue(game.services().worldShapes().shapes().stream().anyMatch(s ->
                s instanceof Shape.Label l && l.text().equals("Look 60%") && l.position().z() == 4));
        tick(600);
        read("Me", LEFT);
        assertEquals(List.of(Map.of("age", .6, "left", 1L)), breaks);
        assertEquals("left", values.get(VoidHeads.AIM).orElseThrow());
        assertTrue(game.services().worldShapes().shapes().stream().anyMatch(s ->
                s instanceof Shape.Line line && !line.throughWalls() && line.to().x() == 3));
        tick(900);
        read("Me");
        assertTrue(values.get(VoidHeads.AIM).isEmpty());
        tick(1800);
        assertTrue(clears.isEmpty());
        tick(1900);
        assertEquals(List.of(Map.of("seconds", .9, "heads", 2L, "broken", 1L)), clears);
        assertEquals(1, breaks.size());
        assertEquals(.9, values.get(VoidHeads.LAST_CLEAR).orElseThrow());
        assertTrue(values.get(VISIBLE).orElseThrow());
        assertTrue(hud().contains("Cleared"));
        tick(4900);
        assertTrue(values.get(VISIBLE).isEmpty());
        visit("hub");
        visit("combat_3");
        assertEquals(1L, values.get(VoidHeads.BROKEN).orElseThrow());
        assertEquals(.9, values.get(VoidHeads.BEST_CLEAR).orElseThrow());
        game.accept(new Facts.Chat(GameText.of("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b16"), false));
        assertTrue(values.get(VoidHeads.BEST_CLEAR).isEmpty());
    }

    @Test
    void simultaneousDamageAndGlyph() {
        health(5000);
        read("Me");
        read("Me", FRONT);
        assertTrue(danger.isEmpty());
        read("Me", FRONT, LEFT, new SeenEntity(0, SeenEntity.BLOCK, GlyphTracker.BEACON, 2, 64, 0, 0, 0));
        assertEquals("placed", values.get(VoidGlyphs.STATE).orElseThrow());
        assertEquals("Heads deal ~8k/s", values.get(ValueKey.of("sbu.alert.line", String.class)).orElseThrow());
        assertTrue(game.alerts().contains("title Break the glyph"));
        assertFalse(game.alerts().contains("title Heads deal ~8k/s"));
        assertEquals(1, danger.size());
    }

    @Test
    void thresholdsRearmSeparately() {
        health(20000);
        read("Me", FRONT, LEFT);
        assertTrue(game.alerts().contains("title Heads deal ~8k/s"));
        assertFalse(game.alerts().contains("title 2 heads"));
        health(50000);
        tick(100);
        health(20000);
        tick(200);
        assertEquals(2, danger.size());
        read("Me", LEFT);
        game.kernel().settings().set(VoidHeads.SOUND, false);
        read("Me", FRONT, LEFT);
        assertEquals(3, danger.size());
        assertEquals(2, game.alerts().stream().filter("sound WARNING"::equals).count());
    }

    @Test
    void sharedDetectionAndLiveSettings() {
        var settings = game.kernel().settings();
        settings.set(VoidGlyphs.SKULL_GUESS, false);
        read("Me", FRONT);
        assertTrue(values.get(VoidHeads.AIM).isEmpty());
        settings.set(VoidGlyphs.EXTRA_TEXTURES, "test");
        settings.set(VoidHeads.WARN_COUNT, 1L);
        look = new Look(90, 0);
        read("Me", FRONT);
        assertEquals(1, danger.size());
        assertEquals(2, game.services().worldShapes().shapes().size());
        settings.set(VoidHeads.LINE, false);
        settings.set(VoidHeads.LABELS, false);
        settings.set(VoidHeads.HUD, false);
        tick(100);
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        assertFalse(values.get(VISIBLE).orElseThrow());
        assertEquals("left", values.get(VoidHeads.AIM).orElseThrow());
    }

    @Test
    void ownFightOnly() {
        read("Other", FRONT, LEFT);
        assertTrue(values.get(VoidHeads.WAVES).isEmpty());
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        read("Me", LEFT);
        read("Other", LEFT);
        assertTrue(values.get(VoidHeads.AIM).isEmpty());
        tick(2200);
        assertTrue(clears.isEmpty());
        visit("hub");
        read("Me", FRONT, LEFT);
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        assertTrue(values.get(VoidHeads.DPS).isEmpty());
        assertTrue(danger.isEmpty());
    }

    private static SeenEntity known(int id, int x) {
        return new SeenEntity(id, SeenEntity.HEAD,
                "texture:eb07594e2df273921a77c101d0bfdfa1115abed5b9b2029eb496ceba9bdbb4b3", x, 64, 0, 0, 0, 300L);
    }

    @Test
    void theKnownSkinCountsAndSilencesTheGuess() {
        read("Me", FRONT);
        assertEquals(1L, values.get(VoidGlyphs.SKULLS).orElseThrow());
        read("Me", FRONT, known(20, 2));
        assertEquals(1L, values.get(VoidGlyphs.SKULLS).orElseThrow());
        assertEquals(2.0, values.get(VoidGlyphs.SKULL_DISTANCE).orElseThrow());
        assertTrue(danger.isEmpty());
        read("Other", known(20, 2), known(21, 1));
        assertTrue(danger.isEmpty());
        assertTrue(values.get(VoidHeads.AIM).isEmpty());
    }

    @Test
    void aWarpDuringAFightRepeatsNothing() {
        var skulls = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("slayer.void_skulls"), skulls::add);
        game.accept(new Facts.Chat(GameText.of("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b16"), false));
        read("Me", known(20, 2), known(21, 1));
        assertEquals(1, danger.size());
        int said = game.said().size();
        now = 5000;
        game.warp("mini1A", "combat_3", "Apple", "691d6a3b-23ea-4541-80b5-771facc73b16");
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("Slayer Quest"),
                GameText.of("Voidgloom Seraph IV"), GameText.of("Slay the boss!"))));
        health(40000);
        read("Me", known(20, 2), known(21, 1));
        assertEquals(2L, values.get(VoidGlyphs.SKULLS).orElseThrow());
        assertEquals(1, danger.size());
        assertEquals(1, waves.size());
        assertEquals(1, skulls.size());
        assertEquals(said, game.said().size(), game.said().toString());
        // Other heads after it are news again.
        read("Me");
        tick(6100);
        tick(7200);
        read("Me", known(30, 2), known(31, 1));
        assertEquals(2, danger.size());
        assertEquals(2, waves.size());
    }
}
