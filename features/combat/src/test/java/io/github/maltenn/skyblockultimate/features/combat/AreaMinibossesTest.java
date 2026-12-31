package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AreaMinibossesTest {
    private Instant now = Instant.ofEpochSecond(1_000_000);
    private ReplayHarness game;
    private Settings settings;

    @BeforeEach
    void start(@TempDir Path folder) {
        var combat = new GeneratedModule().modules().getFirst();
        var features = combat.features().stream().filter(f -> f.id().equals(Id.of("combat.slayer"))
                || f.id().equals(Id.of("combat.area_minibosses"))).toList();
        game = ReplayHarness.withServices(folder, (InstantSource) () -> now,
                new ModuleDescriptor(combat.id(), combat.dependsOn(), features));
        settings = game.kernel().services().get(Settings.class);
        settings.set(AreaMinibosses.TIMER, true);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "combat_3", null));
    }

    @AfterEach
    void noErrors() {
        assertEquals(List.of(), game.errors());
    }

    /** Id 0 leaves the place empty; {@code dead} says which body lies there. */
    private void read(int id, int dead) {
        var entities = new ArrayList<SeenEntity>();
        if (id != 0) {
            entities.add(new SeenEntity(id, SeenEntity.MOB, null, 5, 64, 0, 0.6, 2.9));
            entities.add(new SeenEntity(id + 500, SeenEntity.NAME_TAG, "[Lv305]  Voidling Extremist 8M/8M❤",
                    5, 67, 0, 0.5, 1.975));
        }
        if (dead != 0) entities.add(new SeenEntity(dead, SeenEntity.DEAD, null, 5, 64, 0, 0, 0));
        game.accept(new Facts.Entities("Me", 0, 64, 0, entities));
    }

    private void kill(int id) {
        game.session().mobs().attacked(id);
        read(0, id);
    }

    private List<Shape> shapes() {
        return game.services().worldShapes().shapes();
    }

    private String label() {
        return shapes().stream().filter(Shape.Label.class::isInstance).map(s -> ((Shape.Label) s).text())
                .findFirst().orElse("");
    }

    private void after(int seconds) {
        now = now.plusSeconds(seconds);
        read(0, 0);
    }

    @Test
    void quietUntilThePlayerKillsOne() {
        read(1, 0);
        assertTrue(shapes().isEmpty());
        read(0, 1);
        assertTrue(shapes().isEmpty(), "somebody else's kill");
        read(2, 0);
        kill(2);
        after(1);
        assertEquals("Voidling Extremist ~6s", label());
        assertFalse(((Shape.Label) shapes().getFirst()).throughWalls());
        after(7);
        assertEquals("Voidling Extremist any moment", label());
        read(3, 0);
        assertEquals("", label());
        var box = (Shape.Outline) shapes().getFirst();
        assertFalse(box.throughWalls());
        assertEquals(1, shapes().size());
        assertTrue(game.alerts().isEmpty());
        now = now.plusMillis(AreaMinibosses.FARMING);
        read(3, 0);
        assertTrue(shapes().isEmpty());
    }

    @Test
    void aSlayerQuestIsEnoughAndPartsSwitchOff() {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("Purse: 1,000"),
                GameText.of("Slayer Quest"), GameText.of("Voidgloom Seraph IV"),
                GameText.of("(100/5,000) Combat XP"))));
        read(1, 0);
        assertEquals(1, shapes().size());
        read(0, 1);
        assertEquals("Voidling Extremist ~7s", label());
        settings.set(AreaMinibosses.TIMER, false);
        settings.set(AreaMinibosses.BOX, false);
        after(1);
        assertTrue(shapes().isEmpty());
        read(2, 0);
        assertTrue(shapes().isEmpty());
    }

    @Test
    void aWarpStopsTheClocksAndKeepsThePlaces() {
        read(1, 0);
        kill(1);
        now = now.plusSeconds(6);
        read(2, 0);
        assertEquals("voidling_extremist@5,64,0;voidling_extremist~6000", settings.get(AreaMinibosses.LEARNED));
        kill(2);
        assertFalse(label().isEmpty());
        game.accept(new Facts.Location("mini2B", "SKYBLOCK", null, "hub", null));
        assertTrue(shapes().isEmpty());
        game.accept(new Facts.Location("mini3C", "SKYBLOCK", null, "combat_3", null));
        read(0, 0);
        assertTrue(shapes().isEmpty());
        assertTrue(settings.get(AreaMinibosses.LEARNED).startsWith("voidling_extremist@5,64,0"));
    }

    @Test
    void entityReadingInTheHubWaitsForASlayerArea() {
        settings.set(SlayerTracker.KILLS_BY_MOB, false); // the slayer tracker reads mobs itself with this on
        game.accept(new Facts.Location("mini2B", "SKYBLOCK", null, "hub", null));
        assertFalse(game.session().mobs().wanted());
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("Purse: 1,000"), GameText.of(" ⏣ Crypts"))));
        assertTrue(game.session().mobs().wanted());
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("Purse: 1,000"), GameText.of(" ⏣ Village"))));
        assertFalse(game.session().mobs().wanted());
    }

    @Test
    void namesFromTheReference() {
        var catalog = new PatternCatalog();
        catalog.observed("SkyHanni AreaMiniBossFeatures.kt", AreaMiniboss.NAME);
        for (var kind : AreaMiniboss.values()) assertEquals(kind, AreaMiniboss.of(kind.shown).orElseThrow());
        assertEquals(AreaMiniboss.OLD_WOLF, AreaMiniboss.of("Runic Old Wolf").orElseThrow());
        assertEquals(AreaMiniboss.GOLDEN_GHOUL, AreaMiniboss.of("aCorrupted Golden Ghoula").orElseThrow());
        for (String other : List.of("Crypt Ghoul", "Voidling Fanatic", "Blaze", "Wolf", "Golden Ghoul Shard"))
            assertTrue(AreaMiniboss.of(other).isEmpty(), other);
    }
}
