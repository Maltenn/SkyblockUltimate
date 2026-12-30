package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import static io.github.maltenn.skyblockultimate.features.combat.DamageNumbers.*;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.NameTagText.*;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;

class DamageNumbersTest {
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private Settings settings;
    private Values values;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        settings = game.kernel().services().get(Settings.class);
        values = game.kernel().services().get(Values.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("hub");
    }

    private void location(String island) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, island, null));
    }

    private void profile(int id) {
        game.accept(new Facts.Chat(GameText.of("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b1" + id), false));
    }

    private void read(int first, String... names) {
        List<SeenEntity> tags = new ArrayList<>();
        for (String name : names) {
            tags.add(new SeenEntity(first++, SeenEntity.NAME_TAG, name, 2, 65, 0, 0.5, 2));
        }
        game.accept(new Facts.Entities("Me", 0, 64, 0, tags));
    }

    private Optional<Edit> edit(int id, String text) {
        return game.services().nameTagText().edit(new Tag(id, text, List.of(new Span(text, 1, false))));
    }

    @Test
    void drawsAndMergesWithoutChangingCounts() {
        assertEquals(List.of(new Span("1.23M", 1, false)), edit(1, "1,234,567").orElseThrow().spans());
        assertTrue(edit(2, "999").isEmpty());
        assertTrue(edit(3, "[Lv90] Zombie 2,000/2,000❤").isEmpty());
        settings.set(COMPACT, false);
        assertTrue(edit(1, "1,234,567").isEmpty());
        settings.set(MERGE, true);
        read(1, "1000", "2000", "3000");
        assertTrue(edit(1, "1000").orElseThrow().hidden());
        assertTrue(edit(2, "2000").orElseThrow().hidden());
        assertEquals("6k ×3", edit(3, "3000").orElseThrow().spans().getFirst().text());
        assertEquals(3L, values.get(HITS).orElseThrow());
        assertEquals(6000L, values.get(SESSION).orElseThrow());
        settings.set(MERGE, false);
        assertTrue(edit(1, "1000").isEmpty());
    }

    @Test
    void delayedProfileAndRecords() {
        List<Map<String, Object>> big = new ArrayList<>();
        List<Map<String, Object>> records = new ArrayList<>();
        game.services().triggers().listen(Id.of("combat.damage_big_hit"), big::add);
        game.services().triggers().listen(Id.of("combat.damage_best"), records::add);
        settings.set(BIG_HIT, 2000L);
        read(1, "1000");
        assertTrue(values.get(BEST).isEmpty());
        profile(6);
        assertEquals(1000L, values.get(BEST).orElseThrow());
        assertTrue(records.isEmpty());
        read(1, "1000", "✯2000✯");
        assertEquals(2000L, values.get(LAST).orElseThrow());
        read(1, "1000", "✯2000✯");
        assertTrue(values.get(LAST).isEmpty());
        assertEquals(List.of(Map.of("amount", 2000L, "crit", true)), big);
        assertEquals(List.of(Map.of("amount", 2000L, "previous", 1000L)), records);
        profile(7);
        assertTrue(values.get(BEST).isEmpty());
        read(3, "1200");
        profile(6);
        assertEquals(2000L, values.get(BEST).orElseThrow());
        assertEquals(1, records.size());
    }

    @Test
    void cardAndWindow() {
        assertEquals(Ui.hint("Hit a mob to see your damage"), content(values));
        profile(6);
        read(1, "✧1000✧", "✧1000✧", "✧1000✧", "1000", "2000");
        assertEquals(Ui.card(Ui.header("Damage/s", Ui.value("1.2k")), List.of(
                Ui.row("Crit hits", "60%"), Ui.row("Biggest hit", "2k", Tone.NEUTRAL),
                Ui.row("Best hit ever", "2k"))), content(values));
        now = now.plusSeconds(5);
        read(1);
        assertTrue(values.get(DPS).isEmpty());
        assertTrue(values.get(CRIT_PERCENT).isEmpty());
        assertTrue(values.get(HITS).isEmpty());
        read(8, "123");
        assertTrue(values.get(DPS).isPresent());
        location("dungeon");
        assertTrue(values.get(DPS).isEmpty());
        assertEquals(6123L, values.get(SESSION).orElseThrow());
        assertEquals(2000L, values.get(BIGGEST).orElseThrow());
    }

    @Test
    void hidesOnRequest() {
        assertFalse(edit(1, "1,234,567").orElseThrow().hidden());
        settings.set(HIDE, "fight");
        assertFalse(edit(1, "1,234,567").orElseThrow().hidden());
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(
                new SeenEntity(20, SeenEntity.MOB, null, 5, 64, 0, 0.6, 2.9),
                new SeenEntity(21, SeenEntity.NAME_TAG, "☠ Voidgloom Seraph 2M❤", 5, 67.4, 0, 0.5, 2),
                new SeenEntity(23, SeenEntity.NAME_TAG, "Spawned by: Me", 5, 66.8, 0, 0.5, 2),
                new SeenEntity(24, SeenEntity.NAME_TAG, "1,234,567", 5, 65, 0, 0.5, 2))));
        assertTrue(edit(24, "1,234,567").orElseThrow().hidden());
        assertTrue(edit(25, "[Lv90] Zombie 2,000/2,000❤").isEmpty());
        for (String mob : List.of("Minos Inquisitor", "Exalted Minos Inquisitor", "King Minos", "Manticore", "Sphinx")) {
            rareAt(mob, 5);
            assertTrue(edit(1, "1,234,567").orElseThrow().hidden(), mob);
            rareAt(mob, 14);
            assertFalse(edit(1, "1,234,567").orElseThrow().hidden(), mob);
        }
        rareAt("Minos Champion", 5);
        assertFalse(edit(1, "1,234,567").orElseThrow().hidden());
        settings.set(HIDE, "always");
        read(1, "5000");
        assertTrue(edit(1, "5000").orElseThrow().hidden());
    }

    private void rareAt(String name, double x) {
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(
                new SeenEntity(30, SeenEntity.MOB, null, x, 64, 0, 0.6, 2.7),
                new SeenEntity(31, SeenEntity.NAME_TAG, "[Lv750] " + name + " 40M/40M❤", x, 66.8, 0, 0.5, 2))));
    }

    private void chat(String text) {
        game.accept(new Facts.Chat(GameText.of(text), false));
    }

    @Test
    void abilityHitsWithAverageAndBest() {
        chat("Your Spirit Sceptre hit 1 enemy for 40,000.4 damage.");
        assertEquals(Ui.card(Ui.header("Ability hit"), List.of(Ui.row("Spirit Sceptre", "40k · 1 mob", Tone.NEUTRAL))),
                content(values));
        chat("Your Implosion hit 2 enemies for 9,000,000 damage.");
        chat("Your Spirit Sceptre hit 3 enemies for 20,000 damage.");
        assertEquals(Ui.card(Ui.header("Ability hit"), List.of(Ui.row("Spirit Sceptre", "20k · 3 mobs", Tone.NEUTRAL),
                Ui.row("Average / best", "30k / 40k", Tone.NEUTRAL))), content(values));
        read(1, "2000");
        assertTrue(content(values).toString().contains("Damage/s") && content(values).toString().contains("Spirit Sceptre"));
        game.ticks(100);
        assertTrue(values.get(AbilityHits.ABILITY).isEmpty());
        chat("Alex: Your Implosion hit 3 enemies for 5 damage.");
        assertTrue(values.get(AbilityHits.ABILITY).isEmpty());
    }

    @Test
    void abilityTotalsLastOverAWarpUntilTheReset() {
        chat("Your Implosion hit 2 enemies for 1,000 damage.");
        game.warp("mini2B", "combat_3", "Apple", "691d6a3b-23ea-4541-80b5-771facc73b16");
        assertTrue(values.get(AbilityHits.ABILITY).isEmpty());
        chat("Your Implosion hit 2 enemies for 3,000 damage.");
        assertEquals(2000L, values.get(AbilityHits.AVERAGE).orElseThrow());
        assertEquals(3000L, values.get(AbilityHits.BEST).orElseThrow());
        game.services().trackers().tracker(Id.of("combat_damage")).resetSession();
        assertTrue(values.get(AbilityHits.ABILITY).isEmpty());
        chat("Your Implosion hit 2 enemies for 500 damage.");
        assertTrue(values.get(AbilityHits.BEST).isEmpty());
        assertEquals(500L, values.get(AbilityHits.DAMAGE).orElseThrow());
    }

    private List<String> moments() {
        return game.services().moments().waiting().stream().map(each -> each.label() + " " + each.after()).toList();
    }

    @Test
    void aNewBestHitIsShownAtMostTwiceAMinute() {
        now = Instant.ofEpochSecond(1_000_000);
        profile(6);
        read(1, "1000");
        assertEquals(List.of(), moments(), "the first hit ever beats nothing");
        read(2, "900", "2,500,000");
        assertEquals(List.of("Your best hit 2.5M"), moments());
        now = now.plusSeconds(29);
        read(4, "3,000,000");
        assertEquals(1, moments().size());
        assertEquals(3_000_000L, values.get(BEST).orElseThrow());
        now = now.plusSeconds(2);
        read(5, "2,900,000");
        read(6, "4,000,000");
        assertEquals(List.of("Your best hit 2.5M", "Your best hit 4M"), moments());
    }

    @Test
    void eachWorksWithTheOtherOff() {
        now = Instant.ofEpochSecond(1_000_000);
        var damage = io.github.maltenn.skyblockultimate.api.setting.Setting.toggle("combat.damage.enabled", true);
        var best = io.github.maltenn.skyblockultimate.api.setting.Setting.toggle("combat.best_hit.enabled", true);
        profile(6);
        settings.set(damage, false);
        game.kernel().features().refresh();
        game.ticks(3);
        read(1, "1000");
        read(2, "2000");
        assertEquals(1, moments().size());
        settings.set(damage, true);
        settings.set(best, false);
        game.kernel().features().refresh();
        game.ticks(3);
        now = now.plusSeconds(60);
        read(3, "5000");
        assertEquals(1, moments().size());
        assertEquals(5000L, values.get(BEST).orElseThrow());
        assertEquals(8000L, values.get(SESSION).orElseThrow(), "the session goes on while one of them is on");
        assertEquals(List.of(), game.errors());
    }
}
