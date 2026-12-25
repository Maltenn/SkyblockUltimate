package io.github.maltenn.skyblockultimate.features.fishing;

import static io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues.*;
import static io.github.maltenn.skyblockultimate.features.fishing.RodKindTest.item;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.EquipmentSnapshot;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.Recording;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Gear that stops trophies, and Fishing Speed over the island's cap. */
class ReadyGearTest {
    private static final String PROFILE = "791d6a3b-23ea-4541-80b5-771facc73b16";
    private static final Path LIVE = Path.of("../../testkit/src/test/resources/recordings/live/2026-12-14-menus.jsonl.gz");
    private static final SkyblockItem TREASURE_ROD = item("HELLFIRE_ROD", "LEGENDARY FISHING ROD", "\u0DAE Treasure Hook");
    private static final SkyblockItem PLAIN_ROD = item("HELLFIRE_ROD", "LEGENDARY FISHING ROD", "\u0DAE Hook NONE");
    private Instant now = Instant.parse("2026-12-24T12:00:00Z");
    private int server;
    private ReplayHarness game;
    private Values values;
    private ValuePublisher<SkyblockItem> held;
    private ValuePublisher<Long> hook;
    private ValuePublisher<String> liquid;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        values = game.kernel().services().get(Values.class);
        held = values.publish(HELD_ITEM);
        hook = values.publish(BOBBER_TENTHS);
        liquid = values.publish(BOBBER_LIQUID);
        warp("crimson_isle");
        held.set(TREASURE_ROD);
        game.kernel().settings().set(ReadyCheck.CHAT, true);
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void warp(String island) {
        hook.clear();
        liquid.clear();
        game.warp("mini" + ++server + "A", island, "Apple", PROFILE);
    }

    private void cast(String kind) {
        hook.clear();
        liquid.clear();
        now = now.plusSeconds(6);
        hook.set(0L);
        liquid.set(kind);
    }

    private void chat(String line) {
        game.accept(new Facts.Chat(GameText.of(line), false));
    }

    private long said(String text) {
        return game.alerts().stream().filter(line -> line.startsWith("chat ") && line.contains(text)).count();
    }

    private void tab(String... lines) {
        var entries = new java.util.ArrayList<>(List.of(GameText.of("Info"), GameText.of("Stats:")));
        Arrays.stream(lines).map(GameText::of).forEach(entries::add);
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, entries));
    }

    private void stats(String speed, String... caps) {
        game.accept(new Facts.MenuOpened(1, GameText.of("Your Stats Breakdown"), 54));
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(10, "minecraft:fishing_rod", null, 1,
                GameText.of("\uE00C Fishing Speed " + speed), Arrays.stream(caps).map(GameText::of).toList()))));
        game.accept(new Facts.MenuClosed(1));
    }

    @Test
    void aTreasureHookIsOnlyWrongWhileHuntingTrophies() {
        cast("lava");
        assertEquals(0, said("no trophies"), "the hook is on purpose");
        held.set(PLAIN_ROD);
        chat("\uE02A TROPHY FISH! You caught a Lavahorse BRONZE!");
        cast("lava");
        assertEquals(0, said("no trophies"));
        held.set(TREASURE_ROD);
        cast("water");
        assertEquals(0, said("no trophies"), "no trophy fish in water");
        cast("lava");
        assertEquals(1, said("Treasure Hook: no trophies"));
        assertTrue(game.hovers().contains("Use a rod with another hook"), game.hovers().toString());
        assertFalse(values.get(ReadyCheck.READY).orElseThrow());
        assertEquals("trophy", values.get(ReadyCheck.ISSUES).orElseThrow());
        cast("lava");
        warp("hub");
        cast("water");
        warp("crimson_isle");
        cast("lava");
        assertEquals(1, said("no trophies"), "said once, also after a warp");
        held.set(PLAIN_ROD);
        chat("\uE02A TROPHY FISH! You caught a Lavahorse BRONZE!");
        now = now.plusSeconds(1);
        held.set(TREASURE_ROD);
        cast("lava");
        assertEquals(2, said("no trophies"), "put back on after a trophy");
    }

    @Test
    void hunterArmorCatchesNoSeaCreatures() {
        held.set(PLAIN_ROD);
        var helmet = values.publish(ARMOR_HELMET);
        var boots = values.publish(ARMOR_BOOTS);
        helmet.set(item("SILVER_HUNTER_HELMET", "", "Tiered Bonus: Peace Treaty (0/2)"));
        boots.set(item("SILVER_HUNTER_BOOTS", "", "Tiered Bonus: Peace Treaty (0/2)"));
        cast("lava");
        warp("lotus_atoll");
        cast("water");
        assertEquals(0, said("no sea creatures"), "the right armor for trophies");
        warp("hub");
        cast("water");
        assertEquals(1, said("Hunter Armor: no sea creatures"));
        assertTrue(game.hovers().contains("Take off all but one piece of Hunter Armor"), game.hovers().toString());
        assertEquals("peace_treaty", values.get(ReadyCheck.ISSUES).orElseThrow());
        cast("water");
        warp("backwater_bayou");
        cast("water");
        assertEquals(1, said("no sea creatures"), "said once, also after a warp");
        warp("crimson_isle");
        chat("\uE02A TROPHY FISH! You caught a Lavahorse BRONZE!");
        warp("hub");
        cast("water");
        assertEquals(2, said("no sea creatures"), "after more trophies it is worth a word again");
        boots.set(item("BRONZE_HUNTER_BOOTS", "", "Tiered Bonus: Peace Treaty (0/2)"));
        now = now.plusSeconds(13 * 3600);
        cast("water");
        assertTrue(values.get(ReadyCheck.READY).orElseThrow(), "one piece of each set");
        boots.set(item("SILVER_HUNTER_BOOTS", "", "Tiered Bonus: Peace Treaty (0/2)"));
        game.kernel().settings().set(ReadyCheck.HUNTER_ARMOR, false);
        cast("water");
        assertEquals(2, said("no sea creatures"));
    }

    @Test
    void anOldHuntIsOver() {
        chat("\uE02A TROPHY FISH! You caught a Lavahorse BRONZE!");
        now = now.plusSeconds(4 * 3600);
        cast("lava");
        assertEquals(0, said("no trophies"));
    }

    @Test
    void hunterArmorMeansTrophies() {
        values.publish(ARMOR_HELMET).set(item("GOLD_HUNTER_HELMET", ""));
        cast("lava");
        assertEquals(0, said("no trophies"), "one piece is no set");
        values.publish(ARMOR_BOOTS).set(item("SILVER_HUNTER_BOOTS", ""));
        cast("lava");
        assertEquals(1, said("no trophies"));
        game.kernel().settings().set(ReadyCheck.TROPHY, false);
        now = now.plusSeconds(13 * 3600);
        cast("lava");
        assertEquals(1, said("no trophies"));
    }

    @Test
    void frogsAndTheNecklace() {
        held.set(PLAIN_ROD);
        var worn = values.publish(EquipmentSnapshot.KEY);
        chat("TROPHY FROG! You caught a Bullfrog BRONZE!");
        worn.set(new EquipmentSnapshot(Map.of("necklace", "TERA_SHELL_NECKLACE"), false));
        warp("lotus_atoll");
        cast("water");
        assertEquals(1, said("Tera Shell Necklace: no trophies"));
        // A frog all the same: the necklace came off without us seeing it.
        now = now.plusSeconds(1);
        chat("TROPHY FROG! You caught a Bullfrog BRONZE!");
        cast("water");
        assertEquals(1, said("no trophies"));
        assertTrue(values.get(ReadyCheck.READY).orElseThrow());
        worn.set(new EquipmentSnapshot(Map.of("necklace", ""), false));
        worn.set(new EquipmentSnapshot(Map.of("necklace", "TERA_SHELL_NECKLACE"), false));
        cast("water");
        assertEquals(2, said("no trophies"));
        // Another necklace by right click: chat knows it, the last menu does not.
        values.publish(ValueKey.of("items.equipment_necklace", String.class)).set("Itchy Thunderbolt Necklace");
        now = now.plusSeconds(13 * 3600);
        chat("TROPHY FROG! You caught a Bullfrog BRONZE!");
        now = now.plusSeconds(1);
        cast("water");
        assertEquals(2, said("no trophies"));
    }

    @Test
    void theSpeedTipKnowsTrophyHunters() {
        held.set(PLAIN_ROD);
        chat("\uE02A TROPHY FISH! You caught a Lavahorse BRONZE!");
        tab(" Fishing Speed: \uE00C430");
        cast("lava");
        assertEquals(1, said("Fishing Speed 430, the cap here is 350"));
        assertTrue(game.hovers().stream().anyMatch(text -> text.endsWith("for Trophy Chance")), game.hovers().toString());
    }

    @Test
    void anotherPetVoidsTheMenuReading() {
        held.set(PLAIN_ROD);
        warp("hub");
        var pet = values.publish(ValueKey.of("pet.name", String.class));
        pet.set("Flying Fish");
        stats("180");
        pet.set("Megalodon");
        cast("water");
        assertEquals(0, said("Fishing Speed"));
        stats("175");
        cast("water");
        assertEquals(1, said("Fishing Speed 175"));
    }

    @Test
    void speedOverTheCapFromTheTabList() {
        held.set(PLAIN_ROD);
        tab(" Speed: \uE022400", " Fishing Speed: \uE00C340");
        cast("lava");
        assertEquals(0, said("Fishing Speed"), "Crimson Isle counts 350");
        warp("hub");
        tab(" Fishing Speed: \uE00C176");
        cast("water");
        assertEquals(1, said("Fishing tip · Fishing Speed 176, the cap here is 100"));
        assertTrue(values.get(ReadyCheck.READY).orElseThrow(), "a tip is no issue");
        assertTrue(game.hovers().stream().anyMatch(text -> text.startsWith("76 does nothing here")), game.hovers().toString());
        cast("water");
        warp("hub");
        tab(" Fishing Speed: \uE00C180");
        cast("water");
        assertEquals(1, said("Fishing Speed"));
        tab(" Fishing Speed: \uE00C250");
        cast("water");
        assertEquals(2, said("Fishing Speed"), "much more goes to waste now");
    }

    @Test
    void nothingWithoutAReadingOrJustOverTheCap() {
        held.set(PLAIN_ROD);
        warp("hub");
        cast("water");
        tab(" Fishing Speed: \uE00C165");
        cast("water");
        tab(" Speed: \uE022400");
        cast("water");
        game.kernel().settings().set(ReadyCheck.WASTED_SPEED, false);
        tab(" Fishing Speed: \uE00C300");
        cast("water");
        assertEquals(0, said("Fishing Speed"));
    }

    @Test
    void theMenuCountsOnlyForTheSameGear() {
        held.set(PLAIN_ROD);
        warp("hub");
        stats("180");
        held.set(item("ROD_OF_THE_SEA", "FISHING ROD"));
        cast("water");
        assertEquals(0, said("Fishing Speed"), "another rod");
        held.set(PLAIN_ROD);
        now = now.plusSeconds(700);
        cast("water");
        assertEquals(0, said("Fishing Speed"), "an old reading");
        held.set(item("SKYBLOCK_MENU", ""));
        stats("173");
        held.set(PLAIN_ROD);
        warp("hub");
        cast("water");
        assertEquals(1, said("Fishing Speed 173"), "read without the rod it is only too low, and it outlives a warp");
    }

    @Test
    void theMenuCorrectsTheCaps() {
        held.set(PLAIN_ROD);
        warp("hub");
        stats("230", "Flat: +230\uE00C", "The Hub cap: 150\uE00C", "The Park cap: 120\uE00C", "The cap is 400\uE00C everywhere else!");
        cast("water");
        assertEquals(1, said("Fishing Speed 230, the cap here is 150"));
        warp("foraging_1");
        cast("water");
        assertEquals(1, said("the cap here is 120"));
        warp("crimson_isle");
        cast("lava");
        assertEquals(2, said("Fishing Speed"));
    }

    @Test
    void liveStatsMenu() {
        var facts = Recording.read(LIVE).facts().stream().filter(fact -> fact.tick() >= 2980 && fact.tick() <= 2996
                && (fact.fact() instanceof Facts.MenuOpened || fact.fact() instanceof Facts.MenuContents)).toList();
        game.play(new Recording(facts));
        var saved = game.kernel().services().get(Trackers.class).tracker(Id.of("fishing_ready"));
        assertEquals(Optional.of("backwater_bayou=200,crimson_isle=350,else=300,hub=100,lotus_atoll=250"),
                saved.label("speed_caps"));
        assertTrue(saved.label("speed_read").orElseThrow().startsWith("76|"));
    }
}
