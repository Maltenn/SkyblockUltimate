package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.Summons.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.testkit.SafeMarks;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.NameTagText.*;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SummonsTest {
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private static final String SPAWN = SummonPatterns.SPAWNED.examples().getFirst();
    private static final String DESPAWN = SummonPatterns.DESPAWNED.examples().getLast();
    private static final String RECALL = SummonPatterns.RECALLED.examples().getFirst();

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        settings = game.kernel().services().get(Settings.class);
        settings.set(WARN_TITLE, true);
        settings.set(WARN_SOUND, true);
        values = game.kernel().services().get(Values.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private List<Map<String, Object>> listen(String key) {
        List<Map<String, Object>> events = new ArrayList<>();
        game.services().triggers().listen(Id.of("summons." + key), events::add);
        return events;
    }

    private void chat(String line) {
        game.accept(new Facts.Chat(GameText.of(line), false, List.of()));
    }

    private void read(SeenEntity... entities) {
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(entities)));
    }

    private static SeenEntity tag(int id, String text) {
        return new SeenEntity(id, SeenEntity.NAME_TAG, text, id, 67, 0, 1, 2);
    }

    private static SeenEntity tank(int health) {
        return tag(1, "Me's Tank Zombie " + health + "/100❤");
    }

    @Test
    void valuableDipsAndCard() {
        var low = listen("low");
        settings.set(VALUABLE_HEALTH, 100L);
        settings.set(VALUABLE_NAMES, "knight, TANK");
        assertEquals(Element.EMPTY, content(values));
        read(tank(20), tag(2, "Me's Bat 21/100❤"), tag(3, "You's Tank 1/100❤"));
        assertEquals(2L, values.get(COUNT).orElseThrow());
        assertEquals(41L, values.get(TOTAL_HEALTH).orElseThrow());
        assertEquals("Tank Zombie 20%", values.get(LOWEST).orElseThrow());
        assertNotEquals(Element.EMPTY, content(values));
        assertEquals(1, Collections.frequency(game.alerts(), "title Tank Zombie 20%"));
        read(tank(18), tag(4, "Me's Tank 1/99❤"));
        read(tank(35));
        read(tank(25));
        assertEquals(1, low.size());
        read(tank(36));
        read(tank(25));
        assertEquals(2, low.size());
        assertEquals(25L, low.getLast().get("percent"));
        read();
        assertEquals(Element.EMPTY, content(values));
        assertTrue(values.get(LOWEST_PERCENT).isEmpty());
    }

    @Test
    void aDyingSummonDoesNotWaitForOtherNews() {
        settings.set(WARN_TITLE, false);
        settings.set(VALUABLE_HEALTH, 100L);
        game.services().alerts().line("Other news", 3);
        read(tank(20));
        assertEquals("Tank Zombie 20%", values.get(io.github.maltenn.skyblockultimate.api.value.ValueKey.of(
                "sbu.alert.line", String.class)).orElseThrow());
    }

    @Test
    void deathAndSilentContextReset() {
        var died = listen("died");
        read(tag(1, "Me's Tank Zombie 2.1M❤"));
        read();
        assertTrue(died.isEmpty());
        now = now.plusSeconds(1);
        read();
        assertEquals(1, died.size());
        assertEquals(true, died.getFirst().get("valuable"));
        assertTrue(game.alerts().contains("chat [SBU] Tank Zombie died (2.1M max health)"));
        read(tank(100));
        read();
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "crimson_isle", null));
        now = now.plusSeconds(2);
        read();
        assertEquals(1L, values.get(DEATHS).orElseThrow());
        assertEquals(1, died.size());
    }

    @Test
    void compactStillDispatches() {
        var spawned = listen("spawned");
        var gone = listen("gone");
        var filter = game.services().chatFilter();
        assertTrue(filter.decide(SPAWN).replacement().isEmpty());
        settings.set(COMPACT_CHAT, true);
        var decision = filter.decide(SPAWN);
        assertEquals("Summoned Tank Zombie · 249 mana", decision.replacement().orElseThrow());
        assertEquals(SPAWN, decision.hover().orElseThrow());
        chat(SPAWN.replace("249", "1,249"));
        assertEquals(1249L, values.get(MANA).orElseThrow());
        assertEquals("Tank Zombie", spawned.getFirst().get("name"));
        read(tank(100));
        assertTrue(filter.decide(DESPAWN).hide());
        chat(DESPAWN);
        read();
        now = now.plusSeconds(1);
        read();
        assertEquals("despawned", gone.getFirst().get("reason"));
        read(tank(100));
        read();
        now = now.plusSeconds(1);
        assertTrue(filter.decide(RECALL).hide());
        chat(RECALL);
        read();
        assertEquals("recalled", gone.getLast().get("reason"));
        assertEquals(0L, values.get(DEATHS).orElseThrow());
        settings.set(COMPACT_CHAT, false);
        assertFalse(filter.decide(RECALL).hide());
    }

    @Test
    void bodyAndShortTags() {
        read(tank(100), new SeenEntity(20, SeenEntity.MOB, "Zombie", 1, 64, 0, 1, 2));
        assertTrue(game.services().worldShapes().shapes().stream().anyMatch(Shape.Outline.class::isInstance));
        SafeMarks.check(game, 0x55FF55, Tone.SUCCESS);
        read(tank(50), new SeenEntity(20, SeenEntity.MOB, "Zombie", 1, 64, 0, 1, 2));
        SafeMarks.check(game, 0xFFAA00, Tone.WARNING, "Hurt");
        read(tank(10), new SeenEntity(20, SeenEntity.MOB, "Zombie", 1, 64, 0, 1, 2));
        SafeMarks.check(game, 0xFF5555, Tone.DANGER, "Nearly dead");
        read(tank(100), new SeenEntity(20, SeenEntity.MOB, "Zombie", 1, 64, 0, 1, 2));
        var text = game.services().nameTagText();
        var hp = new Span(" 100/100❤", 5, true);
        var tag = new Tag(1, "Me's Tank Zombie 100/100❤", List.of(new Span("Me's Tank Zombie", 4, false), hp));
        assertTrue(text.edit(tag).isEmpty());
        settings.set(SHORT_TAGS, true);
        assertEquals(List.of(new Span("Tank Zombie", 4, false), hp), text.edit(tag).orElseThrow().spans());
        read();
        assertTrue(text.edit(tag).isEmpty());
    }

    @Test
    void nearbyDeathLabelsHead() {
        chat(SPAWN);
        read(tag(1, "[Lv5] Zombie 100/200❤"), new SeenEntity(2, SeenEntity.MOB, "Zombie", 1, 64, 0, 1, 2));
        read(new SeenEntity(3, SeenEntity.HEAD, "texture:abc", 1, 64, 0, 1, 2, 10L));
        assertEquals(1L, values.get(SOULS).orElseThrow());
        assertTrue(game.services().worldShapes().shapes().stream().anyMatch(s ->
                s instanceof Shape.Label label && label.text().equals("Soul · [Lv5] Zombie · 200❤")));
    }

    @Test
    void soulsAreKnownWithoutASpawnMessageAndOwnEntriesStillCount() {
        var known = new SeenEntity(3, SeenEntity.HEAD,
                "texture:5af4035ec0dc1691778d5e95840170227eb9e3e2943bea853929ce923c5989ad", 1, 64, 0, 0, 0, 10L);
        read(tag(1, "[Lv5] Zombie 100/200❤"), new SeenEntity(2, SeenEntity.MOB, "Zombie", 1, 64, 0, 1, 2));
        read(known);
        assertTrue(soul("Soul · [Lv5] Zombie · 200❤"));
        assertEquals(Element.EMPTY, content(values)); // a label in the world, no card
        var listed = new SeenEntity(4, SeenEntity.HEAD, "texture:abc", 9, 64, 0, 0, 0, 900L);
        read(known, listed);
        assertEquals(1L, values.get(SOULS).orElseThrow());
        settings.set(SOUL_TEXTURES, "ABC, def");
        read(known, listed);
        assertEquals(2L, values.get(SOULS).orElseThrow());
        game.warp("mini1", "hub", "Apple", "691d6a3b-23ea-4541-80b5-771facc73b16");
        read(known);
        assertTrue(soul("Soul"));
        settings.set(SOUL_LABELS, false);
        read(known);
        assertEquals(0L, values.get(SOULS).orElseThrow());
        assertEquals(List.of(), game.said());
    }

    private boolean soul(String text) {
        return game.services().worldShapes().shapes().stream().anyMatch(s ->
                s instanceof Shape.Label label && label.text().equals(text));
    }

    @Test
    void tagsHideWhenAsked() {
        read(tank(100));
        var tag = new Tag(1, "Me's Tank Zombie 100/100❤", List.of(new Span("Me's Tank Zombie 100/100❤", 4, false)));
        settings.set(HIDE_TAGS, true);
        read(tank(100));
        assertTrue(game.services().nameTagText().edit(tag).orElseThrow().hidden());
    }
}
