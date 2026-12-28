package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import static io.github.maltenn.skyblockultimate.features.garden.RareCrops.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.BlockBroken;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RareCropsTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("garden.rare_crops.enabled", true);
    private Instant now = Instant.parse("2026-12-17T10:00:00Z");
    private ReplayHarness game;
    private Values values;

    @BeforeEach void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        game = ReplayHarness.withServices(folder, () -> now, new ModuleDescriptor(module.id(), module.dependsOn(),
                module.features().stream().filter(f -> f.id().equals(Id.of("garden.crop_fever"))
                        || f.id().equals(Id.of("garden.rare_crops"))).toList()));
        values = game.session().values();
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "garden", null));
        game.accept(new Facts.Chat(GameText.of("Profile ID: 12345678-1234-1234-1234-123456789ab1"), false));
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    private List<Map<String, Object>> listen(String name) {
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("garden." + name), events::add);
        return events;
    }

    private void chat(String text) { game.accept(new Facts.Chat(GameText.of(text), false)); }
    private void begin() { chat(FarmEventPatterns.START.examples().getFirst()); }

    private void wheat() {
        game.kernel().events().post(new BlockBroken("minecraft:wheat", new Vec3(0, 70, 0), now.toEpochMilli()));
    }

    @Test void cropsAndBonusesShareChatWithFever() {
        var crops = listen("rare_crop");
        var bonuses = listen("bonus_drop");
        var fever = listen("fever_drop");
        assertTrue(values.get(BREAKS).isEmpty());
        wheat();
        chat("RARE CROP! Cropie (+97)");
        assertEquals(List.of(Map.of("item", "Cropie", "very", false, "donated", false, "bonus", 97.0,
                "session", 1L, "total", 1L, "breaks_since", -1L, "seconds_since", -1L)), crops);
        assertTrue(game.alerts().isEmpty());
        wheat();
        game.kernel().events().post(new BlockBroken("minecraft:stone", new Vec3(0, 70, 0), now.toEpochMilli()));
        assertEquals(1L, values.get(BREAKS).orElseThrow());
        now = now.plusSeconds(61);
        game.ticks(20);
        assertEquals(1L, values.get(MINUTES).orElseThrow());
        assertTrue(values.get(PANEL).isEmpty());
        game.kernel().settings().set(ALWAYS, true);
        assertTrue(values.get(PANEL).isPresent());
        chat("RARE CROP! Cropie (+1,234.5\uE02B) (automatically donated)");
        assertEquals(true, crops.getLast().get("donated"));
        assertEquals(1234.5, crops.getLast().get("bonus"));
        assertEquals(61L, crops.getLast().get("seconds_since"));
        assertEquals(1L, crops.getLast().get("breaks_since"));
        assertEquals("Cropie", values.get(LAST).orElseThrow());
        assertEquals(2L, values.get(SESSION).orElseThrow());
        chat(FarmEventPatterns.DROP.examples().getFirst());
        assertEquals(List.of(Map.of("tier", "Rare", "item", "Enchanted Melon Slice", "amount", 48L,
                "session", 1L, "total", 1L, "breaks_since", -1L)), bonuses);
        begin();
        for (String line : FarmEventPatterns.DROP.examples()) chat(line);
        assertEquals(5, fever.size());
        assertEquals(5, bonuses.size());
        assertEquals(5L, values.get(BONUS_TOTAL).orElseThrow());
        assertEquals(5L, values.get(BONUS_SESSION).orElseThrow());
        String card = RareCropCard.render(values.get(PANEL).orElseThrow()).toString();
        for (String word : List.of("Cropie", "×2", "2 all time", "Crazy rare drops", "Pray to RNGesus",
                "Avg per Cropie")) assertTrue(card.contains(word), word);
        assertFalse(card.contains("Since last"), "it just dropped");
        game.kernel().settings().set(TIERS, false);
        assertTrue(values.get(PANEL).orElseThrow().tiers().isEmpty());
        game.services().triggers().fire(Id.of("garden.rare_crops_reset"), Map.of());
        assertEquals(0L, values.get(SESSION).orElseThrow());
        assertEquals(2L, values.get(TOTAL).orElseThrow());
        assertEquals(0L, values.get(BONUS_SESSION).orElseThrow());
        assertEquals(5L, values.get(BONUS_TOTAL).orElseThrow());
    }

    @Test void alertsAndRowsChangeImmediately() {
        var crops = listen("rare_crop");
        chat("VERY RARE CROP! Burrowing Spores");
        assertEquals(true, crops.getFirst().get("very"));
        assertEquals(0.0, crops.getFirst().get("bonus"));
        assertEquals(List.of("title Burrowing Spores", "sound PING"), game.alerts());
        game.kernel().settings().set(ALERT, "all");
        chat("RARE CROP! Fermento");
        game.kernel().settings().set(ALERT, "off");
        chat("VERY RARE CROP! Burrowing Spores");
        assertEquals(3, crops.size());
        assertEquals(List.of("title Burrowing Spores", "sound PING", "title Fermento", "sound PING"), game.alerts());
        game.kernel().settings().set(ROWS, 1L);
        assertEquals(1, values.get(PANEL).orElseThrow().crops().size());
    }

    @Test void unknownIdCannotCreditPreviousProfile() {
        chat("You are playing on profile: Banana");
        chat("RARE CROP! Cropie (+97)");
        chat("You are playing on profile: Apple (Co-op)");
        assertTrue(values.get(TOTAL).isEmpty());
        assertEquals(0L, values.get(SESSION).orElseThrow());
        wheat();
        chat("RARE CROP! Squash");
        assertEquals(1L, values.get(SESSION).orElseThrow());
        assertFalse(RareCropCard.render(values.get(PANEL).orElseThrow()).toString().contains("all time"));
        chat("Profile ID: 12345678-1234-1234-1234-123456789ab1");
        assertEquals(1L, values.get(TOTAL).orElseThrow());
        assertEquals(0L, values.get(BREAKS).orElseThrow());
        assertEquals("Cropie", values.get(LAST).orElseThrow());
    }

    @Test void profilesScopeAndDisable() {
        chat("RARE CROP! Cropie (+97)");
        wheat();
        chat("Profile ID: 12345678-1234-1234-1234-123456789ab2");
        assertEquals(0L, values.get(TOTAL).orElseThrow());
        assertTrue(values.get(LAST).isEmpty());
        assertTrue(values.get(PANEL).isEmpty());
        chat("RARE CROP! Squash");
        chat("Profile ID: 12345678-1234-1234-1234-123456789ab1");
        assertEquals("Cropie", values.get(LAST).orElseThrow());
        assertEquals(1L, values.get(BREAKS).orElseThrow());
        assertEquals(0L, values.get(SESSION).orElseThrow());
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "hub", null));
        wheat();
        chat("RARE CROP! Squash");
        assertTrue(values.get(TOTAL).isEmpty());
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "garden", null));
        assertEquals(1L, values.get(TOTAL).orElseThrow());
        assertEquals(1L, values.get(BREAKS).orElseThrow());
        game.kernel().settings().set(ENABLED, false);
        game.kernel().features().refresh();
        assertTrue(values.get(TOTAL).isEmpty());
        assertTrue(values.get(LAST).isEmpty());
        assertTrue(values.get(PANEL).isEmpty());
    }

    @Test void hiddenLinesStillCount() {
        String line = "RARE CROP! Cropie (+97)";
        assertTrue(game.services().chatFilter().decide(line).keeps());
        game.kernel().settings().set(CHAT, true);
        assertTrue(game.services().chatFilter().decide(line).hide());
        assertTrue(game.services().chatFilter().decide("Party > Me: " + line).keeps());
        chat(line);
        assertEquals(1L, values.get(SESSION).orElseThrow());
    }

    @Test void whatTheWornArmorShouldGive() {
        var four = List.of("MELON_HELMET", "MELON_CHESTPLATE", "FERMENTO_LEGGINGS", "HELIANTHUS_BOOTS");
        assertEquals(36, RareCropOdds.expected("Wheat", 20, four).orElseThrow().perHour(), 1e-6);
        assertEquals("Squash", RareCropOdds.expected("Melon", 20, four).orElseThrow().drop());
        assertTrue(RareCropOdds.expected("Wheat", 20, List.of("MELON_BOOTS")).isEmpty(), "one piece gives nothing");
        assertTrue(RareCropOdds.expected("Wheat", 0, four).isEmpty());
        assertTrue(RareCropCard.render(RareCropCard.PREVIEW, 36).toString().contains("~36"));
    }

    private static SkyblockItem worn(String id, String... lore) {
        return ItemReader.read(ItemReader.parseJson("{\"id\":\"" + id + "\"}"), id, List.of(lore), 1).orElseThrow();
    }

    @Test void theArmorsOwnCountWins() {
        var squash = worn("SQUASH_HELMET", "Tiered Bonus: Mento Fermento (2/4)", "Farming Sugar Cane, Cacti,",
                "Mushrooms, and Nether Warts has a", "0.005% chance of dropping a", "Fermento. Inside the Greenhouse");
        var feast = worn("FERMENTO_BOOTS", "Tiered Bonus: Feast (3/4)", "Farming Wild Rose, Sunflower, and",
                "Moonflower have a 0.003% chance of", "dropping a Helianthus. Also combines the Tiered",
                "Bonuses of wearing 3 pieces of the", "Tater Armor, Cropie Armor, and");
        // By ids alone the two would count as two pieces of Squash.
        assertEquals(0.006 / 100 * 20 * 3600,
                RareCropOdds.printed("Cactus", 20, List.of(squash, feast)).orElseThrow().perHour(), 1e-6);
        assertEquals(0.003 / 100 * 20 * 3600,
                RareCropOdds.printed("Wild Rose", 20, List.of(feast)).orElseThrow().perHour(), 1e-6);
        assertEquals(0.005 / 100 * 20 * 3600,
                RareCropOdds.printed("Cactus", 20, List.of(squash)).orElseThrow().perHour(), 1e-6);
        assertEquals(36, RareCropOdds.printed("Wheat", 20, List.of(worn("MELON_HELMET"), worn("MELON_CHESTPLATE"),
                worn("MELON_LEGGINGS"), worn("MELON_BOOTS"))).orElseThrow().perHour(), 1e-6, "no count printed");
    }
}
