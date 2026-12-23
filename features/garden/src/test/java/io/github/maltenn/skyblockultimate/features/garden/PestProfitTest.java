package io.github.maltenn.skyblockultimate.features.garden;

import static io.github.maltenn.skyblockultimate.features.garden.PestProfit.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.ItemGained;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.PurseChanged;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Decision;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.Values;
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

class PestProfitTest {
    private static final String LOOT = PestLootPatterns.LOOT.examples().getFirst();
    private static final String RARE = PestLootPatterns.RARE.examples().getFirst();
    private static final String SPRAY = "SPRAYONATOR! You sprayed Plot - 7 with 3 Plant Matter!";
    private static final String PROFILE = "Profile ID: 12345678-1234-1234-1234-123456789ab";
    private final List<Map<String, Object>> kills = new ArrayList<>();
    private final List<Map<String, Object>> drops = new ArrayList<>();
    private final List<Map<String, Object>> valuable = new ArrayList<>();
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private Tracker tracker;
    private Settings settings;
    private Values values;

    @BeforeEach void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        game = ReplayHarness.withServices(folder, () -> now, new ModuleDescriptor(module.id(), module.dependsOn(),
                module.features().stream().filter(f -> f.id().equals(Id.of("garden.pest_profit"))).toList()));
        settings = game.kernel().settings();
        settings.set(ALERT_VALUE, 1_000_000L);
        values = game.session().values();
        tracker = game.kernel().services().get(Trackers.class).tracker(Id.of("garden_pest_profit"));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "garden", null));
        chat(PROFILE + "1");
        game.prices().bazaar("ENCHANTED_POTATO", 700, 640).name("ENCHANTED_POTATO", "Enchanted Potato")
                .bazaar("WART", 160000, 150000).name("WART", "Mutant Nether Wart")
                .bazaar("PLANT_MATTER", 2000, 1000);
        game.services().triggers().listen(Id.of("garden.pest_kill"), kills::add);
        game.services().triggers().listen(Id.of("garden.pest_drop"), drops::add);
        game.services().triggers().listen(Id.of("garden.pest_valuable_drop"), valuable::add);
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    private void chat(String line) { game.accept(new Facts.Chat(GameText.of(line), false)); }
    private void purse(long amount) { game.kernel().events().post(new PurseChanged(0, amount)); }
    private void bits(String amount) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/14/26 m1A"),
                GameText.of(" Late Winter 14th"), GameText.of("Purse: 1,000"), GameText.of("Bits: " + amount))));
    }

    @Test void loot() {
        chat(LOOT);
        assertEquals(4480L, values.get(PROFIT_SESSION).orElseThrow());
        assertEquals(1L, values.get(KILLS_SESSION).orElseThrow());
        assertEquals("Locust +4.5k", values.get(LAST_KILL).orElseThrow());
        assertEquals(Map.of("pest", "locust", "value", 4480L), kills.getFirst());
        assertTrue(values.get(PROFIT_BY_PEST).orElseThrow().startsWith("Locust +4.5k (1)"));
        assertEquals("Enchanted Potato", tracker.label("name_ENCHANTED_POTATO").orElseThrow());
    }

    @Test void fieldMouse() {
        for (int i = 1; i <= 6; i++) {
            game.prices().name("ID" + i, "Item " + i).npc("ID" + i, i);
            chat("You received 1x Item " + i + " for killing a Field Mouse!");
        }
        assertEquals(1, kills.size());
        assertEquals(21, tracker.session("profit_field_mouse"));
    }

    @Test void rareAndAlert() {
        chat(LOOT);
        chat(RARE);
        assertEquals(1354480, tracker.session("profit_locust"));
        assertEquals(true, drops.getLast().get("rare"));
        assertEquals(1, valuable.size());
        assertEquals(List.of("title Mutant Nether Wart x9 1.4M", "sound RARE"), game.alerts());
        settings.set(ALERT_VALUE, 2_000_000L);
        chat(RARE);
        assertEquals(2, game.alerts().size());
    }

    @Test void beforeKillUsesOriginalPriceAndOrphanExpires() {
        chat(RARE);
        game.prices().bazaar("WART", 100, 100);
        now = now.plusMillis(500);
        chat(LOOT);
        assertEquals(1354480, tracker.session("profit_locust"));
        now = now.plusSeconds(4);
        chat(RARE);
        now = now.plusSeconds(4);
        game.ticks(20);
        assertEquals(900, tracker.session("profit_unknown"));
        assertEquals("unknown", drops.getLast().get("pest"));
    }

    @Test void petCorrectedOnlyOnce() {
        game.prices().lowestBin("SLUG;3", 1e6).lowestBin("SLUG;4", 5e6);
        chat(LOOT);
        chat("PET DROP! Slug (+78)");
        assertEquals("Slug ~1M", values.get(LAST_DROP).orElseThrow());
        for (String key : List.of("SLUG;4", "SLUG;3")) {
            game.kernel().events().post(new ItemGained("PET", key, "Slug", 1));
        }
        assertEquals("Slug 5M", values.get(TOP_DROP).orElseThrow());
        assertEquals(5004480, tracker.session("profit_locust"));
        assertEquals(1, tracker.session("item_SLUG"));
        assertEquals(1, valuable.size());
    }

    @Test void silentBook() {
        String key = "ENCHANTMENT_PESTERMINATOR_1";
        game.prices().lowestBin(key, 3100000).name(key, "Pesterminator I");
        var book = new ItemGained("ENCHANTED_BOOK", key, "Enchanted Book", 1);
        game.kernel().events().post(book);
        chat(LOOT);
        game.kernel().events().post(book);
        now = now.plusSeconds(10);
        game.kernel().events().post(book);
        assertEquals(3104480, tracker.session("profit_locust"));
        assertEquals("Pesterminator I 3.1M", values.get(TOP_DROP).orElseThrow());
    }

    @Test void coins() {
        chat(LOOT);
        purse(500);
        purse(20000);
        purse(4000);
        purse(4000);
        chat(LOOT);
        now = now.plusSeconds(3);
        purse(4000);
        chat(LOOT);
        game.accept(new Facts.MenuOpened(1, GameText.of("SkyBlock Menu"), 54));
        purse(4000);
        assertEquals(4000L, values.get(COINS_SESSION).orElseThrow());
    }

    @Test void measuredBits() {
        bits("1,000");
        chat(LOOT);
        bits("1,010");
        assertEquals(10L, values.get(BITS_SESSION).orElseThrow());
        assertEquals(4480, tracker.session("profit"));
        settings.set(BITS_VALUE, 700.0);
        bits("1,020");
        assertEquals(11480, tracker.session("profit"));
    }

    @Test void sprays() {
        chat(SPRAY);
        assertEquals(6000L, values.get(SPRAY_COST).orElseThrow());
        assertEquals(-6000, tracker.session("profit"));
        settings.set(SPRAYS, false);
        chat(SPRAY);
        assertEquals(-6000, tracker.session("profit"));
        assertEquals("CHEESE_FUEL", SprayTable.idForMaterial("tasty cheese").orElseThrow());
    }

    @Test void filterOnlyChangesDisplay() {
        var filter = game.services().chatFilter();
        assertEquals(Decision.replace("+7x Enchanted Potato · Locust · 4.5k"), filter.decide(LOOT));
        settings.set(CHAT, "keep");
        assertEquals(Decision.KEEP, filter.decide(LOOT));
        settings.set(CHAT, "hide");
        assertEquals(Decision.HIDE, filter.decide(LOOT));
        assertEquals(Decision.KEEP, filter.decide(RARE));
        assertEquals(Decision.KEEP, filter.decide("hello"));
        chat(LOOT);
        assertEquals(4480, tracker.session("profit"));
    }

    @Test void farmingBetweenKills() {
        var crop = values.publish(FarmingRate.CROP);
        crop.set("Potato");
        chat(LOOT);
        for (int i = 0; i < 300; i++) {
            now = now.plusSeconds(1);
            game.ticks(20);
        }
        chat(LOOT);
        assertEquals(300, tracker.session("active_seconds"));
        assertEquals(107520L, values.get(PROFIT_PER_HOUR).orElseThrow());
    }

    @Test void unpriced() {
        chat("You received 1x New Item for killing a Gnome!");
        assertEquals(1, tracker.session("item_NEW_ITEM"));
        assertTrue(values.get(PROFIT_UNPRICED).orElseThrow());
        assertTrue(content(values).toString().contains("~+0"));
    }

    @Test void resetAndProfile() {
        chat(LOOT);
        game.services().triggers().fire(Id.of("garden.pest_profit_reset"), Map.of());
        assertEquals(0L, values.get(PROFIT_SESSION).orElseThrow());
        assertTrue(values.get(PROFIT_PER_KILL).isEmpty());
        assertEquals(4480L, values.get(PROFIT_TOTAL).orElseThrow());
        chat(PROFILE + "2");
        assertEquals(0L, values.get(PROFIT_TOTAL).orElseThrow());
    }

    @Test void sharedPriceAndNonBazaarFallback() {
        settings.set(FarmingRate.PRICE_SOURCE, "sell_order");
        chat(LOOT);
        assertEquals(4900, tracker.session("profit"));
        game.prices().name("VINYL", "DynaMITES Vinyl").npc("VINYL", 1).lowestBin("VINYL", 20000);
        chat("RARE DROP! DynaMITES Vinyl (+130)");
        assertEquals(24900, tracker.session("profit"));
    }

    @Test void activityAndUnpricedSpray() {
        var alive = values.publish(Pests.ALIVE);
        alive.set(1L);
        game.ticks(20);
        assertEquals(1, tracker.session("active_seconds"));
        chat("SPRAYONATOR! You sprayed Plot - 6 with Compost!");
        assertEquals(1, tracker.session("spray_count"));
        assertTrue(values.get(PROFIT_UNPRICED).orElseThrow());
    }

    @Test void leavingGardenSettlesPendingAndKeepsSessionBest() {
        chat(RARE);
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "hub", null));
        assertEquals(1350000, tracker.session("profit_unknown"));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "garden", null));
        chat(LOOT);
        assertEquals("Mutant Nether Wart x9 1.4M", values.get(TOP_DROP).orElseThrow());
    }

    @Test void card() {
        assertEquals(Element.EMPTY, content(values));
        for (String pest : List.of("Locust", "Slug", "Mite", "Fly")) chat(LOOT.replace("Locust", pest));
        String card = content(values).toString();
        for (String text : List.of("Fly", "Locust", "Mite", "Session profit", "Profit per kill")) assertTrue(card.contains(text));
        assertFalse(card.contains("Profit/h"), "no rate before it is measured");
        assertFalse(card.contains("Slug"));
        assertFalse(card.contains("Spray cost"));
        chat(SPRAY);
        assertTrue(content(values).toString().contains("Spray cost"));
        assertFalse(content(values).toString().contains("Mite"));
    }
}
