package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.core.hud.HudSpace;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RareHighlightTest {
    private static final String JAWBUS = "You have angered a legendary creature... Lord Jawbus has arrived.";
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private Values values;
    private final List<Map<String, Object>> seen = new ArrayList<>();
    private final List<Map<String, Object>> soon = new ArrayList<>();
    private final List<Map<String, Object>> gone = new ArrayList<>();

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        island("crimson_isle");
        values = game.kernel().services().get(Values.class);
        game.services().triggers().listen(Id.of("fishing.rare_seen"), seen::add);
        game.services().triggers().listen(Id.of("fishing.rare_despawn_soon"), soon::add);
        game.services().triggers().listen(Id.of("fishing.rare_gone"), gone::add);
        game.kernel().settings().set(SeaCreatureAlerts.TITLE, false);
        game.kernel().settings().set(SeaCreatureAlerts.SOUND, false);
        // Thunder Sparks holds the mob reader on Crimson Isle by default; these tests check RareHighlight alone.
        game.kernel().settings().set(Setting.toggle("fishing.thunder_sparks.enabled", true), false);
        game.kernel().features().refresh();
    }

    private void island(String mode) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, mode, null));
    }

    private void chat(String text) {
        game.accept(new Facts.Chat(GameText.of(text), false));
    }

    private void read(String... names) {
        List<Facts.SeenEntity> entities = new ArrayList<>();
        int x = 2;
        for (String name : names) {
            entities.add(new Facts.SeenEntity(x, Facts.SeenEntity.MOB, null, x, 64, 0, .6, 2.9));
            entities.add(new Facts.SeenEntity(x + 1, Facts.SeenEntity.NAME_TAG,
                    "[Lv100] " + name + " 12.3M/20M❤", x, 67.4, 0, .5, 1.975));
            x += 4;
        }
        game.accept(new Facts.Entities("Me", 0, 64, 0, entities));
    }

    private List<Shape> shapes() {
        return game.services().worldShapes().shapes();
    }

    @Test
    void catchProducesOneVisibleHighlightAndNoSecondAlert() {
        assertFalse(game.session().mobs().wanted());
        chat(JAWBUS);
        now = now.plusMillis(500);
        read("Lord Jawbus");
        assertEquals(2, shapes().size());
        var outline = (Shape.Outline) shapes().getFirst();
        assertEquals(0xFFFF55FF, outline.argb());
        assertFalse(outline.throughWalls());
        assertFalse(outline.filled());
        var label = (Shape.Label) shapes().getLast();
        assertEquals("Lord Jawbus · 12.3M HP · 6m 0s left", label.text());
        assertFalse(label.throughWalls());
        assertFalse(label.showDistance());
        assertEquals(1L, values.get(RareHighlight.OWN).orElseThrow());
        assertEquals(1L, values.get(RareHighlight.NEARBY).orElseThrow());
        assertEquals(360L, values.get(RareHighlight.DESPAWN_SECONDS).orElseThrow());
        assertEquals(List.of(Map.of("species", "lord_jawbus", "name", "Lord Jawbus",
                "rarity", "mythic", "own", true)), seen);
        assertTrue(game.alerts().isEmpty());
        game.kernel().settings().set(RareHighlight.COLOR_MYTHIC, "#123456");
        assertEquals(0xFF123456, ((Shape.Outline) shapes().getFirst()).argb());
        game.kernel().settings().set(RareHighlight.BOX, false);
        assertTrue(shapes().isEmpty());
        assertEquals(1L, values.get(RareHighlight.OWN).orElseThrow());
    }

    @Test
    void yourOwnKeepsTheCardUpAndAnotherPlayersOnlyWakesIt(@TempDir Path folder) {
        var card = Id.of("fishing.rare_highlight");
        var motion = new AnimationClock();
        game = ReplayHarness.withMotion(folder, () -> now, motion,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        island("crimson_isle");
        values.publish(SkyblockValues.BOBBER_TENTHS).set(1L);
        read("Squid");
        frame(motion, 20_000);
        assertFalse(game.hud().onScreen(card));
        read("Thunder");
        frame(motion, 1_000);
        assertTrue(game.hud().onScreen(card), "somebody else's was just seen");
        assertFalse(game.hud().happening(card));
        frame(motion, 60_000);
        assertFalse(game.hud().onScreen(card), "it is not yours to fight");
        chat(JAWBUS);
        read("Lord Jawbus");
        frame(motion, 1_000);
        frame(motion, 60_000);
        assertTrue(game.hud().onScreen(card), "your creature is still alive");
        assertTrue(game.hud().happening(card));
    }

    private void frame(AnimationClock motion, long millis) {
        for (long left = millis; left > 0; left -= 100) {
            motion.advanceMillis(100);
            game.hud().frame(new TextCanvas(200, 100), new HudSpace(1200, 900, 1, 1), Map.of(), null);
        }
    }

    @Test
    void aTagWithoutANumberKeepsTheCardAndTheLabel() {
        chat(JAWBUS);
        now = now.plusMillis(500);
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(
                new Facts.SeenEntity(2, Facts.SeenEntity.MOB, null, 2, 64, 0, .6, 2.9),
                new Facts.SeenEntity(3, Facts.SeenEntity.NAME_TAG, "[Lv100] Lord Jawbus 20 Hits", 2, 67.4, 0, .5, 1.975))));
        assertEquals("Lord Jawbus · 6m 0s left", ((Shape.Label) shapes().getLast()).text());
        assertEquals(Ui.card(Ui.row("Lord Jawbus", "Yours · 6m 0s left")), RareHighlight.content(values));
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    @Test
    void aFreshThunderSaysHowLongItTakesNoDamage() {
        chat(SeaCreatureCatalog.byKey("thunder").orElseThrow().messages().getFirst());
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(
                new Facts.SeenEntity(2, Facts.SeenEntity.MOB, null, 2, 64, 0, .6, 2.9),
                new Facts.SeenEntity(3, Facts.SeenEntity.NAME_TAG, "[Lv100] Thunder 20M/20M❤", 2, 67.4, 0, .5, 1.975))));
        assertEquals("Thunder · Immune 5s · 20M HP · 6m 0s left", ((Shape.Label) shapes().getLast()).text());
        assertEquals(Ui.card(Ui.row("Thunder", "Immune 5s")), RareHighlight.content(values));
        now = now.plusSeconds(5);
        game.ticks(20);
        assertEquals("Thunder · 20M HP · 5m 55s left", ((Shape.Label) shapes().getLast()).text());
    }

    @Test
    void othersAlertOnceAndDrawingIsIndependent() {
        values.publish(SkyblockValues.BOBBER_TENTHS).set(1L);
        assertTrue(game.session().mobs().wanted());
        read("Thunder");
        assertTrue(game.alerts().isEmpty());
        now = now.plusMillis(1500);
        read("Thunder");
        read("Thunder");
        assertEquals(List.of("title Thunder nearby"), game.alerts(), "no sound until the player turns it on");
        assertEquals(1, seen.size());
        assertEquals(false, seen.getFirst().get("own"));
        assertEquals(0x7FFFAA00, ((Shape.Outline) shapes().getFirst()).argb());
        assertTrue(((Shape.Label) shapes().getLast()).text().endsWith("· other player"));
        assertTrue(values.get(RareHighlight.DESPAWN_SECONDS).isEmpty());
        game.kernel().settings().set(RareHighlight.OTHERS, false);
        assertTrue(shapes().isEmpty());
        assertEquals(1L, values.get(RareHighlight.NEARBY).orElseThrow());
    }

    @Test
    void ownFirstOnHudButNearestValueIgnoresOwnership() {
        chat(JAWBUS);
        read("Thunder", "Lord Jawbus");
        assertEquals("Thunder", values.get(RareHighlight.NEAREST).orElseThrow());
        assertEquals(Ui.card(Ui.row("Lord Jawbus", "12.3M HP · 6m 0s left", Tone.NEUTRAL),
                Ui.row("Thunder", "Other player · 6m 0s left")), RareHighlight.content(values));
        now = now.plusSeconds(301);
        game.ticks(100);
        assertFalse(values.get(FishingTracker.ACTIVE).orElseThrow());
        assertTrue(game.session().mobs().wanted());
        assertEquals(Ui.card(
                Ui.row("Lord Jawbus", new Span("12.3M HP · ", Tone.NEUTRAL.text(), true),
                        new Span("59s left", Tone.WARNING.text(), true)),
                Ui.row("Thunder", new Span("Other player · ", Tone.NEUTRAL.text(), true),
                        new Span("59s left", Tone.WARNING.text(), true))), RareHighlight.content(values));
        assertEquals(1, soon.size());
        assertEquals(59L, soon.getFirst().get("seconds"));
        assertTrue(game.alerts().contains("title Lord Jawbus despawns soon"));
        assertTrue(game.alerts().contains("sound WARNING"));
        now = now.plusSeconds(59);
        game.ticks(20);
        assertFalse(game.session().mobs().wanted());
        assertEquals(2, gone.size());
        assertEquals("despawned", gone.getFirst().get("reason"));
        assertEquals(360L, gone.getFirst().get("seconds_alive"));
        assertEquals(Element.EMPTY, RareHighlight.content(values));
    }

    @Test
    void islandChangeClearsAndExcludedModesStayIdle() {
        values.publish(SkyblockValues.BOBBER_TENTHS).set(1L);
        read("Thunder");
        assertFalse(shapes().isEmpty());
        for (String mode : List.of("dungeon", "kuudra", "kuudras_hollow")) {
            island(mode);
            read("Thunder");
            assertFalse(game.session().mobs().wanted());
            assertTrue(shapes().isEmpty());
            assertEquals(0L, values.get(RareHighlight.NEARBY).orElseThrow());
            assertTrue(values.get(RareHighlight.NEAREST).isEmpty());
        }
    }

    @Test
    void profileAndServerChangesDropTimersAndUnspentClaims() {
        chat("Double Hook! " + JAWBUS);
        read("Lord Jawbus");
        chat("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b16");
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(RareHighlight.DESPAWN_SECONDS).isEmpty());
        read("Lord Jawbus");
        assertEquals(0L, values.get(RareHighlight.OWN).orElseThrow());
        assertEquals(1L, values.get(RareHighlight.NEARBY).orElseThrow());
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(
                GameText.of("12/14/26 m2B"), GameText.of(" Late Winter 14th"), GameText.of("Purse: 1,000"))));
        assertTrue(shapes().isEmpty());
        assertEquals(0L, values.get(RareHighlight.NEARBY).orElseThrow());
        assertTrue(gone.isEmpty());
    }

    @Test
    void bothDoubleHookFormsWorkForCatalogOnlySpecies() {
        String message = SeaCreatureCatalog.byKey("nessie").orElseThrow().messages().getFirst();
        chat("Double Hook!");
        chat(message);
        read("Nessie", "Nessie");
        assertEquals(2L, values.get(RareHighlight.OWN).orElseThrow());
        island("hub");
        chat("Double Hook! " + message);
        read("Nessie", "Nessie");
        assertEquals(2L, values.get(RareHighlight.OWN).orElseThrow());
    }
}
