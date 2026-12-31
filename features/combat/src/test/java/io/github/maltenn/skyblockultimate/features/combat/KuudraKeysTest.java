package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.KuudraKeys.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.core.ui.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class KuudraKeysTest {
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private final List<Map<String, Object>> ready = new ArrayList<>(), missing = new ArrayList<>(), price = new ArrayList<>();
    private static final ValueKey<String> LINE = ValueKey.of("sbu.alert.line", String.class);

    @BeforeEach
    void setup(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new)).showNotices();
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        game.services().triggers().listen(Id.of("combat.kuudra_keys_ready"), ready::add);
        game.services().triggers().listen(Id.of("combat.kuudra_key_missing"), missing::add);
        game.services().triggers().listen(Id.of("combat.kuudra_key_price"), price::add);
        game.prices().bazaar(KeyFaction.BARBARIAN.id, 100, 90).lowestBin(KeyTier.STAR, 20);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("crimson_isle");
    }

    @AfterEach
    void noErrors() { assertEquals(List.of(), game.errors()); }

    private void location(String island) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, island, null));
    }

    private void snapshot(String... ids) {
        var slots = new HashMap<Integer, SkyblockItem>();
        for (String id : ids) slots.put(slots.size(), new SkyblockItem(id, Optional.empty(), id, List.of(), 1,
                Optional.empty(), "", false, Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(),
                Optional.empty(), Map.of()));
        game.kernel().events().post(new InventorySnapshot(slots));
    }

    private void shop(String coins) {
        game.accept(new Facts.MenuOpened(1, GameText.of("Barbarian Shop"), 54));
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(10, "minecraft:stone", "KUUDRA_TIER_KEY", 1,
                GameText.of("Kuudra Key"), List.of(GameText.of("Cost"), GameText.of(coins + " Coins"),
                GameText.of("Enchanted Red Sand x3"), GameText.of("Nether Star x2"), GameText.EMPTY)))));
    }

    private String panel() {
        var panels = game.services().menuPanels();
        var menu = game.kernel().services().get(SkyblockState.class).menu();
        panels.update(new MenuContents(menu, List.of()), Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
        var text = new StringBuilder();
        panels.drawList().replay(new Painter() {
            public void text(String s, float x, float y, TextStyle style, int color, TextShadow shadow) { text.append(s); }
            public void fillRect(float x, float y, float w, float h, float radius, int color) {}
            public void strokeRect(float x, float y, float w, float h, float line, float radius, int color) {}
            public void item(String id, float x, float y, float size) {}
            public void pushClip(float x, float y, float w, float h) {}
            public void popClip() {}
            public void pushTransform(float x, float y, float scale) {}
            public void popTransform() {}
        });
        return text.toString();
    }

    private void cleared() {
        for (var key : List.of(FACTION, REPUTATION, TIER, HELD, HELD_TOTAL, AFFORDABLE, BEST_TIER, MISSING,
                MISSING_COST, KEY_COST, REP_SHORT, CARD)) assertTrue(values.get(key).isEmpty(), key.toString());
        assertFalse(panel().contains("Kuudra keys"));
    }

    @Test
    void shopStockAndSettings() {
        snapshot();
        shop("154,000");
        assertEquals("barbarian", values.get(FACTION).orElseThrow());
        assertEquals(154340d, values.get(KEY_COST).orElseThrow());
        assertEquals(-1L, price.getFirst().get("previous"));
        assertTrue(panel().contains("Kuudra keys"), this::panel);
        settings.set(PANEL, false);
        assertFalse(panel().contains("Kuudra keys"));
        settings.set(PANEL, true);
        shop("150,000");
        assertEquals(154000L, price.getLast().get("previous"));
        assertTrue(values.get(CARD).isEmpty(), "never ran Kuudra: visiting the Isle needs no keys");
        settings.set(TARGET, "basic");
        assertTrue(values.get(CARD).isPresent());
        values.publish(SkyblockValues.PURSE).set(300000L);
        snapshot(KeyTier.STAR, KeyTier.STAR);
        assertEquals(0, values.get(AFFORDABLE).orElseThrow());
        values.publish(SackStock.STOCK).set(new SackStock(List.of(
                new SackStock.Entry("Enchanted Red Sand", Optional.of(KeyFaction.BARBARIAN.id), 6, true, 0))));
        assertEquals(1, values.get(AFFORDABLE).orElseThrow());
        snapshot(KeyTier.BASIC.id, KeyTier.HOT.id, KeyTier.STAR, KeyTier.STAR);
        assertEquals(1, ready.size());
        assertEquals(2, values.get(HELD_TOTAL).orElseThrow());
        assertTrue(values.get(CARD).isEmpty());
        settings.set(KEEP, 2L);
        assertTrue(values.get(CARD).isPresent());
        settings.set(KEEP, 0L);
        assertTrue(values.get(CARD).isEmpty());
        settings.set(Setting.toggle("combat.kuudra_keys.enabled", true), false);
        game.kernel().features().refresh();
        cleared();
    }

    @Test
    void profilesAndTab() {
        var profile = values.publish(SkyblockValues.PROFILE_ID);
        profile.set("first");
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of(GameText.of("Info"),
                GameText.of("Mage Reputation:"), GameText.of(" 19,130"), GameText.of(" 635"))));
        assertEquals("mage", values.get(FACTION).orElseThrow());
        assertEquals(19130, values.get(REPUTATION).orElseThrow());
        assertEquals(5, values.get(TIER).orElseThrow());
        settings.set(TARGET, "basic");
        shop("154,000");
        game.accept(new Facts.MenuClosed(1));
        location("hub");
        cleared();
        location("crimson_isle");
        assertEquals(19130, values.get(REPUTATION).orElseThrow());
        profile.set("second");
        assertTrue(values.get(FACTION).isEmpty());
        profile.set("first");
        assertEquals(19130, values.get(REPUTATION).orElseThrow());
        shop("150,000");
        assertEquals(154000L, price.getLast().get("previous"));
    }

    private void tier(String server) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/14/26 " + server),
                GameText.of(" ⏣ Kuudra's Hollow (T3)"))));
    }

    @Test
    void onceOnEachServer() {
        location("kuudra");
        tier("m1A");
        assertTrue(missing.isEmpty());
        snapshot();
        assertEquals("No Burning key · paid chest stays shut", values.get(LINE).orElseThrow());
        assertEquals("Burning", missing.getFirst().get("tier_name"));
        snapshot("STONE");
        assertEquals(1, missing.size());
        game.accept(new Facts.Location("mini2A", "SKYBLOCK", null, "kuudra", null));
        tier("m2A");
        assertEquals(1, missing.size());
        snapshot();
        assertEquals(2, missing.size());
    }

    @Test
    void waitsForTierAndHonorsWarningToggle() {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/14/26 m9A"))));
        location("kuudra");
        settings.set(RUN_WARNING, false);
        snapshot();
        assertTrue(missing.isEmpty());
        tier("m1A");
        assertEquals(1, missing.size());
        assertTrue(values.get(LINE).isEmpty());
    }

    @Test
    void lateProfileAndManualTargetDoNotChangeRunCheck() {
        settings.set(TARGET, "hot");
        settings.set(SOUND, true);
        location("kuudra");
        snapshot(KeyTier.HOT.id);
        tier("m1A");
        assertEquals(1, missing.size());
        assertTrue(values.get(CARD).orElseThrow().toString().contains("Burning"));
        assertTrue(game.alerts().contains("sound PING"));
        values.publish(SkyblockValues.PROFILE_ID).set("first");
        snapshot();
        assertEquals(1, missing.size());
        location("hub");
        settings.set(TARGET, "auto");
        location("crimson_isle");
        assertEquals(3, values.get(TIER).orElseThrow());
    }

    @Test
    void valuationChangesClearBothCosts() {
        snapshot();
        shop("100,000");
        assertEquals(340d, values.get(MISSING_COST).orElseThrow());
        game.prices().valuation(io.github.maltenn.skyblockultimate.api.price.Valuation.NPC);
        game.kernel().events().post(new io.github.maltenn.skyblockultimate.api.price.PricesUpdated(
                io.github.maltenn.skyblockultimate.api.price.PricesUpdated.Source.VALUATION));
        assertTrue(values.get(MISSING_COST).isEmpty());
        assertTrue(values.get(KEY_COST).isEmpty());
        assertFalse(panel().contains("Buy rest"));
    }

    @Test
    void correctKeySuppressesWarning() {
        location("kuudra");
        snapshot(KeyTier.BURNING.id);
        tier("m1A");
        snapshot();
        assertTrue(missing.isEmpty());
        assertTrue(values.get(LINE).isEmpty());
    }

    /** A purse change that changes nothing shown is skipped, so what follows must still use the newest purse. */
    @Test
    void everyPurseChangeThatShowsArrives() {
        var purse = values.publish(SkyblockValues.PURSE);
        purse.set(50_000_000L);
        settings.set(TARGET, "basic");
        snapshot(KeyTier.STAR, KeyTier.STAR, KeyFaction.BARBARIAN.id, KeyFaction.BARBARIAN.id, KeyFaction.BARBARIAN.id);
        shop("154,000");
        assertEquals(1L, values.get(AFFORDABLE).orElseThrow());
        assertFalse(panel().contains("coins"), this::panel);
        // The shop lists every tier, also those that are not the chosen one.
        settings.set(TARGET, "hot");
        purse.set(100_000L);
        assertTrue(panel().contains("Needs 54k coins"), this::panel);
        purse.set(99_000L);
        assertTrue(panel().contains("Needs 55k coins"), this::panel);
        settings.set(TARGET, "basic");
        game.accept(new Facts.MenuClosed(1));
        purse.set(900_000L);
        assertEquals(1L, values.get(AFFORDABLE).orElseThrow());
        int before = ready.size();
        purse.set(153_999L);
        assertEquals(0L, values.get(AFFORDABLE).orElseThrow());
        assertEquals("1 coins", values.get(MISSING).orElseThrow());
        purse.set(153_000L);
        assertEquals("1k coins", values.get(MISSING).orElseThrow());
        assertTrue(values.get(CARD).orElseThrow().toString().contains(Ui.itemRow(Ui.COIN, "Coins short", "1k", Tone.WARNING).toString()));
        purse.set(154_000L);
        assertEquals(1L, values.get(AFFORDABLE).orElseThrow());
        assertEquals(before + 1, ready.size());
        purse.set(153_000L);
        settings.set(TARGET, "hot");
        assertTrue(values.get(MISSING).orElseThrow().contains("247k coins"), () -> values.get(MISSING).orElseThrow());
        purse.clear();
        assertTrue(values.get(MISSING).orElseThrow().contains("Purse unknown"));
    }
}
