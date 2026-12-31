package io.github.maltenn.skyblockultimate.features.fishing;

import static io.github.maltenn.skyblockultimate.features.fishing.TrophyCollectionFeature.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TrophyCollectionFeatureTest {
    private static final String LINE = "TROPHY FISH! You caught a Moldfin BRONZE.";
    @TempDir Path folder;
    private Instant now = Instant.parse("2026-12-16T12:00:00Z");
    private ReplayHarness game;
    private Values values;

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "crimson_isle", null));
        profile(1);
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void chat(String line) {
        game.accept(new Facts.Chat(GameText.of(line), false));
    }

    @Test
    void aDamagedSyncTimeReadsAsNeverSynced() {
        game.services().trackers().tracker(TRACKER).setLabel("synced_at", "yesterday");
        chat(LINE);
        game.ticks(1200);
        assertFalse(values.get(SYNCED).orElseThrow());
    }

    private List<String> underOdgers(String fish) {
        var menu = new Menu("unknown", "Trophy Fishing", Optional.empty(), 54, List.of());
        var icon = new MenuItem(10, "minecraft:player_head", Optional.empty(), 1, fish, List.of("Bronze ✖", "Silver ✖", "Gold ✖", "Diamond ✖"));
        return game.services().tooltips().menuLines(menu, icon).stream().map(line -> line.line().text()).toList();
    }

    @Test
    void pityIsKeptPerProfileAcrossWarps() {
        for (int i = 0; i < 3; i++) chat(LINE);
        assertEquals("Moldfin Gold within 98", values.get(PITY).orElseThrow());
        chat(LINE.replace("BRONZE", "GOLD"));
        chat(LINE);
        assertEquals("Moldfin", values.get(PITY_FISH).orElseThrow());
        assertEquals(100L, values.get(PITY_GOLD_LEFT).orElseThrow());
        assertEquals(596L, values.get(PITY_DIAMOND_LEFT).orElseThrow());
        assertTrue(content(values).toString().contains("Gold within 100 · Diamond within 596"));
        assertEquals(List.of("Gold within 100 · Diamond within 596 catches"), underOdgers("Moldfin"));
        assertEquals(List.of(), underOdgers("Close"));
        game.warp("mini2", "crimson_isle", "Apple", "00000000-0000-0000-0000-000000000001");
        assertEquals("Moldfin", values.get(PITY_FISH).orElseThrow());
        assertEquals(100L, values.get(PITY_GOLD_LEFT).orElseThrow());
        profile(2);
        assertTrue(values.get(PITY_FISH).isEmpty());
        assertTrue(values.get(PITY_GOLD_LEFT).isEmpty());
        assertTrue(values.get(PITY).isEmpty());
        chat(LINE);
        assertEquals(100L, values.get(PITY_GOLD_LEFT).orElseThrow());
        assertEquals(600L, values.get(PITY_DIAMOND_LEFT).orElseThrow());
        profile(1);
        assertEquals(596L, values.get(PITY_DIAMOND_LEFT).orElseThrow());
    }

    @Test
    void theChatLineTellsWhatIsLeftAfterItsOwnCatch() {
        var filter = game.services().chatFilter();
        chat(LINE);
        assertTrue(filter.decide(LINE).inserts().getFirst().hover().orElseThrow()
                .endsWith("\nGold within 99 · Diamond within 599 catches"));
        chat(LINE);
        String gold = LINE.replace("BRONZE", "GOLD");
        assertTrue(filter.decide(gold).inserts().getFirst().hover().orElseThrow()
                .endsWith("\nGold within 101 · Diamond within 598 catches"));
    }

    @Test
    void countsFromAnOlderVersionStartWithWhatIsSure() {
        var saved = game.services().trackers().tracker(TRACKER);
        saved.replace("moldfin.bronze", 40);
        saved.replace("vanille.bronze", 40);
        saved.replace("vanille.gold", 1);
        saved.removeLabel("since");
        profile(2);
        profile(1);
        chat(LINE);
        assertEquals(60L, values.get(PITY_GOLD_LEFT).orElseThrow(), "never caught, so all 41 count");
        chat("TROPHY FISH! You caught a Vanille BRONZE.");
        assertEquals(100L, values.get(PITY_GOLD_LEFT).orElseThrow(), "nobody knows when the Gold came");
        assertEquals(559L, values.get(PITY_DIAMOND_LEFT).orElseThrow());
    }

    @Test
    void whenTheGoldCameIsRememberedUntilOdgerIsRead() {
        var saved = game.services().trackers().tracker(TRACKER);
        assertEquals("v2", saved.label("since").orElseThrow());
        chat(LINE.replace("BRONZE", "GOLD"));
        chat(LINE);
        assertEquals(1, saved.total("moldfin.gold_fresh"));
        assertEquals(0, saved.total("moldfin.diamond_fresh"));
        // A warp is a restart: the mod still knows that older catches may come to light.
        game.warp("mini2", "crimson_isle", "Apple", "00000000-0000-0000-0000-000000000001");
        odger("Moldfin", 91, 0, 1, 0);
        assertEquals(1, saved.total("moldfin.gold_since"));
        assertEquals(0, saved.total("moldfin.gold_fresh"));
        odger("Moldfin", 91, 0, 1, 0);
        odger("Moldfin", 94, 0, 1, 0);
        assertEquals(4, saved.total("moldfin.gold_since"));
    }

    @Test
    void odgerUnchangedStillEndsTheDoubtAboutTheGold() {
        var saved = game.services().trackers().tracker(TRACKER);
        chat(LINE.replace("BRONZE", "GOLD"));
        odger("Moldfin", 0, 0, 1, 0);
        assertEquals(0, saved.total("moldfin.gold_fresh"));
        odger("Moldfin", 7, 0, 1, 0);
        assertEquals(7, saved.total("moldfin.gold_since"));
    }

    @Test
    void aSaveWithAGoldAddsNothingFromTheFirstReading() {
        var saved = game.services().trackers().tracker(TRACKER);
        saved.replace("moldfin.bronze", 5);
        saved.replace("moldfin.gold", 1);
        saved.replace("moldfin.gold_since", 40);
        saved.setLabel("since", "v1");
        profile(2);
        profile(1);
        odger("Moldfin", 95, 0, 1, 0);
        assertEquals(0, saved.total("moldfin.gold_since"), "nobody knows when the Gold came");
        assertEquals(96, saved.total("moldfin.diamond_since"));
    }

    @Test
    void aDoubleCatchAndTwoLinesAtOnceCountCarefully() {
        var filter = game.services().chatFilter();
        String twice = "\uE02A TROPHY FISH! You caught Mana Ray BRONZE x2!";
        assertTrue(filter.decide(twice).inserts().getFirst().hover().orElseThrow()
                .endsWith("\nGold within 100 · Diamond within 600 catches"));
        chat(twice);
        assertEquals(100L, values.get(PITY_GOLD_LEFT).orElseThrow());
        for (int i = 0; i < 9; i++) chat(LINE);
        filter.decide(LINE.replace("BRONZE", "GOLD"));
        assertTrue(filter.decide(LINE).inserts().getFirst().hover().orElseThrow()
                .endsWith("\nGold within 100 · Diamond within 590 catches"), "the Gold on screen counts already");
    }

    private void odger(String fish, long... tiers) {
        List<String> lore = new ArrayList<>();
        for (var tier : TrophyTier.values()) {
            long n = tiers[tier.ordinal()];
            lore.add(TrophyPity.name(tier) + (n == 0 ? " ✖" : " ✔ (" + n + ")"));
        }
        game.accept(new Facts.MenuOpened(1, GameText.of("Trophy Fishing"), 54));
        game.accept(new Facts.MenuContents(1, List.of(slot(10, fish, lore.toArray(String[]::new)))));
        game.accept(new Facts.MenuClosed(1));
    }

    private void profile(int id) {
        chat("You are playing on profile: " + (id == 1 ? "Apple" : "Banana"));
        chat("Profile ID: 00000000-0000-0000-0000-00000000000" + id);
    }

    private List<Map<String, Object>> listen(String name) {
        List<Map<String, Object>> events = new ArrayList<>();
        game.services().triggers().listen(Id.of("trophy." + name), events::add);
        return events;
    }

    @Test
    void filterUsesThePostCatchCountEvenWhenCompactHidesDuplicates() {
        var first = listen("new_tier");
        var duplicate = listen("duplicate");
        var filter = game.services().chatFilter();
        assertEquals(" (#1 · new)", filter.decide(LINE).inserts().getFirst().spans().getFirst().text());
        assertEquals(" (#2 · duplicate)", filter.decide(LINE).inserts().getFirst().spans().getFirst().text());
        chat(LINE);
        assertEquals(1L, values.get(CELLS).orElseThrow());
        assertEquals(true, first.getFirst().get("new_fish"));
        chat(LINE);
        assertEquals(2L, duplicate.getFirst().get("count"));
        game.kernel().settings().set(CATCH_LINE, "compact");
        assertTrue(filter.decide(LINE).hide());
        chat(LINE);
        game.kernel().settings().set(CATCH_LINE, "off");
        assertTrue(filter.decide(LINE).keeps());
        chat(LINE);
        assertEquals(4L, values.get(TOTAL).orElseThrow());
        assertEquals(1, first.size());
        assertEquals(3, duplicate.size());
        assertEquals(1L, values.get(SESSION_NEW).orElseThrow());
        game.services().trackers().tracker(TRACKER).resetSession();
        game.ticks(20);
        assertEquals(0L, values.get(SESSION_NEW).orElseThrow());
        assertEquals(4L, values.get(TOTAL).orElseThrow());
    }

    @Test
    void doubleCatchCountsBothFish() {
        var first = listen("new_tier");
        String line = "\uE02A TROPHY FISH! You caught Mana Ray BRONZE x2!";
        assertEquals(" (#2 · new)", game.services().chatFilter().decide(line).inserts().getFirst().spans().getFirst().text());
        chat(line);
        assertEquals(2L, values.get(TOTAL).orElseThrow());
        assertEquals(1L, values.get(CELLS).orElseThrow());
        assertEquals(1, first.size());
    }

    @Test
    void fifteenthSpeciesAlertsExactlyOnce() {
        var ready = listen("rank_ready");
        TrophyCatalog.all().stream().filter(f -> !f.name().contains("-")).limit(16).forEach(f ->
                chat("TROPHY FISH! You caught " + (f.name().startsWith("O") ? "an " : "a ") + f.name() + " BRONZE."));
        assertEquals(List.of(Map.of("rank", "novice", "progress", 15L, "goal", 15L)), ready);
        assertTrue(game.alerts().contains("title Novice ready at Odger"));
        assertEquals(16, game.alerts().stream().filter(a -> a.startsWith("title ")).count(), "one notice for a catch");
        assertEquals("adept", values.get(NEXT_RANK).orElseThrow());
    }

    private static SlotItem slot(int index, String name, String... lore) {
        return new SlotItem(index, "minecraft:player_head", null, 1, GameText.of(name),
                List.of(lore).stream().map(GameText::of).toList());
    }

    @Test
    void oneNoticeForANewTierAndForEveryDiamond() {
        chat(LINE);
        chat(LINE);
        chat("TROPHY FISH! You caught a Moldfin DIAMOND.");
        chat("TROPHY FISH! You caught a Moldfin DIAMOND.");
        var said = List.of("title New: Moldfin BRONZE", "sound LEVEL_UP", "title New: Moldfin DIAMOND", "sound RARE",
                "title Moldfin DIAMOND", "sound RARE");
        assertEquals(said, game.alerts());
        game.kernel().settings().set(CATCH_ALERT, false);
        chat("TROPHY FISH! You caught a Moldfin GOLD.");
        assertEquals(said, game.alerts());
    }

    @Test
    void correctedRowsAndRankComparisonDoNotPretendACatchOccurred() {
        var ready = listen("rank_ready");
        var synced = listen("synced");
        chat(LINE);
        List<SlotItem> items = new ArrayList<>();
        for (var fish : TrophyCatalog.all()) {
            items.add(slot(items.size(), fish.name(), "Bronze ✔ (3)", "Silver ✖", "Gold ✖", "Diamond ✖"));
        }
        items.add(slot(20, "Adept Trophy Fisher", "Caught 14 / 18"));
        game.accept(new Facts.MenuOpened(1, GameText.of("Trophy Fish"), 54));
        game.accept(new Facts.MenuContents(1, List.copyOf(items)));
        assertTrue(values.get(SYNCED).orElseThrow());
        assertEquals(54L, values.get(TOTAL).orElseThrow());
        assertEquals("novice", values.get(RANK).orElseThrow());
        assertTrue(values.get(MISMATCH).orElseThrow());
        assertTrue(content(values).toString().contains("14/18"));
        items.set(0, slot(0, "Blobfish", "Bronze ✔ (2)", "Silver ✖", "Gold ✖", "Diamond ✖"));
        game.accept(new Facts.MenuContents(1, items));
        game.accept(new Facts.MenuClosed(1));
        assertEquals(53L, values.get(TOTAL).orElseThrow());
        assertEquals(List.of(Map.of("changed", 18)), synced);
        assertTrue(ready.isEmpty());
        now = now.plusSeconds(8 * 86400);
        game.ticks(1200);
        assertTrue(values.get(STALE).orElseThrow());
        profile(2);
        assertEquals(0L, values.get(CELLS).orElseThrow());
        assertFalse(values.get(SYNCED).orElseThrow());
        profile(1);
        assertEquals(53L, values.get(TOTAL).orElseThrow());
        assertTrue(values.get(SYNCED).orElseThrow());
    }

    @Test
    void masterAndAllCellsAreSeparateAndCompletionFiresOnce() {
        var complete = listen("complete");
        var ready = listen("rank_ready");
        List<SlotItem> items = new ArrayList<>();
        for (var fish : TrophyCatalog.all()) {
            items.add(slot(items.size(), fish.name(), "Bronze ✔ (1)", "Silver ✔ (1)",
                    fish.key().equals("moldfin") ? "Gold ✖" : "Gold ✔ (1)", "Diamond ✔ (1)"));
        }
        game.accept(new Facts.MenuOpened(1, GameText.of("Trophy Fishing"), 54));
        game.accept(new Facts.MenuContents(1, items));
        game.accept(new Facts.MenuClosed(1));
        assertEquals("master", values.get(RANK).orElseThrow());
        assertTrue(values.get(NEXT_RANK).isEmpty());
        assertEquals(71L, values.get(CELLS).orElseThrow());
        assertTrue(complete.isEmpty());
        chat("TROPHY FISH! You caught a Moldfin GOLD.");
        chat("TROPHY FISH! You caught a Moldfin GOLD.");
        assertEquals(1, complete.size());
        assertTrue(game.alerts().contains("sound RARE"));
        assertTrue(ready.isEmpty());
    }

    @Test
    void seedsLegacyOnceOnActivation() {
        var trackers = game.services().trackers();

        var legacy = trackers.tracker(FishingTracker.TROPHY_TRACKER);
        var own = trackers.tracker(TRACKER);
        own.removeLabel("seeded");
        legacy.add("steaming-hot_flounder.gold", 6);
        profile(2);
        profile(1);

        assertEquals(6L, values.get(TOTAL).orElseThrow());
        assertEquals(6, own.total("steaming_hot_flounder.gold"));
        legacy.add("steaming-hot_flounder.gold", 12);
        profile(2);
        profile(1);
        assertEquals(6L, values.get(TOTAL).orElseThrow());
    }

    private static SkyblockItem stack(String id, String name, int count) {
        return new SkyblockItem(id, Optional.empty(), name, List.of(), count, Optional.empty(), "", false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
    }

    @Test
    void heldFishFollowSlotChangesAndProfiles() {
        var blob = stack("BLOBFISH_BRONZE", "Blobfish", 3);
        var other = stack("DIAMOND", "Diamond", 5);
        game.kernel().events().post(new InventorySnapshot(Map.of(0, blob, 1, other)));
        assertEquals(3L, values.get(DUPLICATES_HELD).orElseThrow());
        game.kernel().events().post(new InventorySnapshot(Map.of(0, other, 1, blob)));
        assertEquals(3L, values.get(DUPLICATES_HELD).orElseThrow());
        game.kernel().events().post(new InventorySnapshot(Map.of(0, other, 1, stack("BLOBFISH_BRONZE", "Blobfish", 4))));
        assertEquals(4L, values.get(DUPLICATES_HELD).orElseThrow());
        game.kernel().events().post(new InventorySnapshot(Map.of(0, other)));
        assertEquals(0L, values.get(DUPLICATES_HELD).orElseThrow());
        game.kernel().events().post(new InventorySnapshot(Map.of(1, blob)));
        profile(2);
        assertEquals(0L, values.get(DUPLICATES_HELD).orElseThrow());
        game.kernel().events().post(new InventorySnapshot(Map.of(1, blob)));
        assertEquals(3L, values.get(DUPLICATES_HELD).orElseThrow());
    }

    @Test
    void excludesBaitAndProfitableSalesFromFilletTotals() {
        var bait = stack("UNKNOWN", "Obfuscated 1 BRONZE", 2);
        var blob = stack("BLOBFISH_BRONZE", "Blobfish", 3);
        var mold = stack("MOLDFIN_SILVER", "Moldfin", 4);
        var snapshot = new InventorySnapshot(Map.of(0, bait, 9, blob, 35, mold));
        game.kernel().events().post(snapshot);
        assertEquals(7L, values.get(DUPLICATES_HELD).orElseThrow());
        assertEquals(2L, values.get(KEEP_HELD).orElseThrow());
        assertEquals(204L, values.get(FILLET_MAGMAFISH).orElseThrow());
        assertTrue(values.get(FILLET_COINS).isEmpty());
        game.prices().bazaar("MAGMA_FISH", 11, 10).lowestBin("MOLDFIN_SILVER", 577).lowestBin("BLOBFISH_BRONZE", 48);
        game.kernel().events().post(snapshot);
        assertEquals(4L, values.get(SELL_HELD).orElseThrow());
        assertEquals(3L, values.get(DUPLICATES_HELD).orElseThrow());
        assertEquals(120L, values.get(FILLET_COINS).orElseThrow());
        var tips = game.services().tooltips();
        assertEquals(tips.lines(bait), tips.lines(stack("OBFUSCATED_FISH_1_BRONZE", "Unknown", 2)));
        assertEquals(tips.lines(bait), tips.lines(stack("UNKNOWN", "Obfuscated-1 BRONZE", 2)));
        assertTrue(tips.lines(bait).getLast().text().contains("bait for Obfuscated 2"));
        assertTrue(tips.lines(mold, true).getFirst().text().contains("192 Magmafish"));
        assertTrue(tips.lines(mold).getLast().text().contains("AH"));
        var marks = game.services().slotOverlays();
        var menu = Optional.of(new Menu("unknown", "Trophy Fishing", Optional.empty(), 54, List.of()));
        assertTrue(marks.decoration(bait, Optional.empty()).isEmpty());
        assertTrue(marks.decoration(bait, menu).isPresent());
        assertTrue(marks.decoration(mold, menu).isPresent());
        assertTrue(marks.decoration(blob, menu).isEmpty());
        game.kernel().settings().set(KEEP_BAIT, false);
        assertEquals(0L, values.get(KEEP_HELD).orElseThrow());
    }

    @Test
    void oneAbsurdListingIsNoReasonToSell() {
        game.prices().bazaar("MAGMA_FISH", 11, 10).lowestBin("MOLDFIN_SILVER", 90e6).averageBin("MOLDFIN_SILVER", 400, 400);
        game.kernel().events().post(new InventorySnapshot(Map.of(1, dear)));
        assertEquals(0L, values.get(SELL_HELD).orElse(0L));
        assertEquals(4L, values.get(DUPLICATES_HELD).orElseThrow());
    }

    @Test
    void hudShowsNextStepsOnlyWhileFishingOnCrimson() {
        assertEquals(Element.EMPTY, content(values));
        chat(LINE);
        String tree = content(values).toString();
        for (String part : List.of("Trophy", "1/72", "Novice", "1/15", "Bar[", "Sulphur Skitter",
                "Blobfish", "Obfuscated 1", "Open Odger's Trophy Fish to sync")) {
            assertTrue(tree.contains(part), part);
        }
        game.kernel().settings().set(HUD, false);
        assertEquals(Element.EMPTY, content(values));
        game.kernel().settings().set(HUD, true);
        game.accept(new Facts.Location("mini1B", "SKYBLOCK", null, "hub", null));
        assertEquals(Element.EMPTY, content(values));
    }

    private static final Optional<Menu> ODGER =
            Optional.of(new Menu("unknown", "Trophy Fishing", Optional.empty(), 54, List.of()));
    // 48 Magmafish each, so its lowest BIN of 577 is just over the 20% margin at 10 coins a Magmafish.
    private final SkyblockItem dear = stack("MOLDFIN_SILVER", "Moldfin", 4);
    // 4 Magmafish each: 48 is exactly the margin, which is not enough.
    private final SkyblockItem cheap = stack("BLOBFISH_BRONZE", "Blobfish", 3);
    private final SkyblockItem unlisted = stack("GUSHER_BRONZE", "Gusher", 2);
    private final SkyblockItem bait = stack("OBFUSCATED_FISH_1_BRONZE", "Obfuscated 1", 2);

    private void hold() {
        game.kernel().events().post(new InventorySnapshot(Map.of(0, bait, 1, dear, 2, cheap, 3, unlisted)));
    }

    private void marketPrices() {
        game.prices().bazaar("MAGMA_FISH", 11, 10).lowestBin("MOLDFIN_SILVER", 577).lowestBin("BLOBFISH_BRONZE", 48);
    }

    private void valuation(Valuation next) {
        game.prices().valuation(next);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.VALUATION));
        // Slot marks are asked again once a second.
        for (int i = 0; i < 20; i++) game.services().slotOverlays().tick();
    }

    private boolean marked(SkyblockItem item) {
        return game.services().slotOverlays().decoration(item, ODGER).isPresent();
    }

    private List<String> tips(SkyblockItem item) {
        return game.services().tooltips().lines(item).stream().map(TooltipLine::text).toList();
    }

    /** The text of the panel beside Odger's menu, asked again as the game does each second. */
    private String panel() {
        var panels = game.services().menuPanels();
        panels.refresh();
        panels.update(new MenuContents(ODGER, List.of()), Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
        var canvas = new TextCanvas(200, 100);
        panels.drawList().replay(canvas);
        return canvas.toString();
    }

    /** Odger ranks and bait: the same whatever anything is worth. */
    private void baitIsKept() {
        assertTrue(marked(bait));
        assertEquals(2L, values.get(KEEP_HELD).orElseThrow());
        assertTrue(tips(bait).getLast().contains("bait for Obfuscated 2"));
    }

    private void marketAdvice() {
        assertEquals(List.of("Fillet: 48 Magmafish (~480)", "Sells for more on AH (~577)"), tips(dear));
        assertEquals(List.of("Fillet: 4 Magmafish (~40)", "Duplicate \u00B7 fillet"), tips(cheap));
        assertTrue(marked(dear));
        assertFalse(marked(cheap));
        assertFalse(marked(unlisted));
        assertEquals("Duplicate \u00B7 fillet", tips(unlisted).getLast());
        assertTrue(tips(unlisted).getFirst().contains("(~"));
        assertEquals(4L, values.get(SELL_HELD).orElseThrow());
        assertEquals(5L, values.get(DUPLICATES_HELD).orElseThrow());
        assertEquals(values.get(FILLET_MAGMAFISH).orElseThrow() * 10, values.get(FILLET_COINS).orElseThrow());
        assertTrue(panel().contains("4 to auction"));
        baitIsKept();
    }

    /** Nothing to sell; one Magmafish is worth {@code npc}, or an unknown amount when that is 0. */
    private void npcAdvice(int npc) {
        assertEquals(List.of("Fillet: 48 Magmafish" + (npc == 0 ? "" : " (~" + 48 * npc + ")"),
                "Duplicate \u00B7 fillet"), tips(dear));
        for (var fish : List.of(dear, cheap, unlisted)) {
            assertFalse(marked(fish), fish.name());
            assertEquals("Duplicate \u00B7 fillet", tips(fish).getLast());
            assertEquals(npc != 0, tips(fish).getFirst().contains("(~"), fish.name());
        }
        assertEquals(0L, values.get(SELL_HELD).orElseThrow());
        assertEquals(9L, values.get(DUPLICATES_HELD).orElseThrow());
        assertEquals(npc == 0 ? Optional.empty() : Optional.of(values.get(FILLET_MAGMAFISH).orElseThrow() * npc),
                values.get(FILLET_COINS));
        String panel = panel();
        assertTrue(panel.contains("9 fish"), panel);
        assertFalse(panel.contains("to sell on AH"), panel);
        assertEquals(npc != 0, panel.contains("(~"), panel);
        baitIsKept();
    }

    @Test
    void marketAdviceComparesTheAuctionHouseWithTheBazaar() {
        marketPrices();
        game.prices().npc("MAGMA_FISH", 2);
        hold();
        marketAdvice();
    }

    @Test
    void npcAdviceNeverSellsAndUsesTheNpcPrice() {
        marketPrices();
        game.prices().npc("MAGMA_FISH", 2);
        valuation(Valuation.NPC);
        hold();
        npcAdvice(2);
    }

    @Test
    void aMissingNpcPriceIsUnknownNotZeroAndNotTheMarket() {
        marketPrices();
        valuation(Valuation.NPC);
        hold();
        npcAdvice(0);
        game.prices().npc("MAGMA_FISH", 0);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.NPC));
        npcAdvice(0);
    }

    @Test
    void aSwitchDuringPlayChangesHeldFishWithoutANewReading() {
        marketPrices();
        game.prices().npc("MAGMA_FISH", 2);
        hold();
        marketAdvice();
        valuation(Valuation.NPC);
        npcAdvice(2);
        valuation(Valuation.MARKET);
        marketAdvice();
    }

    @Test
    void aWarpKeepsNpcAdvice() {
        marketPrices();
        game.prices().npc("MAGMA_FISH", 2);
        valuation(Valuation.NPC);
        hold();
        game.warp("mini2", "crimson_isle", "Apple", "00000000-0000-0000-0000-000000000001");
        hold();
        npcAdvice(2);
    }

    @Test
    void repeatedSilverCanBeHiddenTooAndTheCountTellsTheTiers() {
        String silver = LINE.replace("BRONZE", "SILVER");
        chat(LINE);
        var filter = game.services().chatFilter();
        var insert = filter.decide(silver).inserts().getFirst();
        assertEquals(silver.length(), insert.at());
        String hover = insert.hover().orElseThrow();
        assertTrue(hover.startsWith("Moldfin\nDiamond: 0\nGold: 0\nSilver: 1\nBronze: 1\nFillet: "), hover);
        chat(silver);
        game.kernel().settings().set(CATCH_LINE, "compact");
        assertFalse(filter.decide(silver).hide());
        chat(silver);
        game.kernel().settings().set(CATCH_LINE, "silver");
        assertTrue(filter.decide(silver).hide());
        assertTrue(filter.decide(LINE).hide());
        assertFalse(filter.decide(LINE.replace("BRONZE", "GOLD")).hide());
    }

    @Test
    void odgerIsMarkedOnceTheFishingIsOver() {
        var bobber = values.publish(io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues.BOBBER_TENTHS);
        bobber.set(5L);
        game.kernel().events().post(new InventorySnapshot(Map.of(0, stack("BLOBFISH_BRONZE", "Blobfish", 3))));
        now = now.plusSeconds(60);
        game.ticks(20);
        assertEquals(List.of(), game.services().worldShapes().shapes());
        bobber.clear();
        now = now.plusSeconds(29);
        game.ticks(20);
        assertEquals(List.of(), game.services().worldShapes().shapes());
        now = now.plusSeconds(1);
        game.ticks(20);
        assertEquals(2, game.services().worldShapes().shapes().size());
        game.kernel().events().post(new InventorySnapshot(Map.of()));
        game.ticks(20);
        assertEquals(List.of(), game.services().worldShapes().shapes());
    }

    @Test
    void aTierKnownFromOdgerIsNotAnnouncedAsNew() {
        List<SlotItem> items = new ArrayList<>();
        for (var fish : TrophyCatalog.all()) {
            items.add(slot(items.size(), fish.name(), "Bronze ✔ (3)", "Silver ✖", "Gold ✖", "Diamond ✖"));
        }
        game.accept(new Facts.MenuOpened(1, GameText.of("Trophy Fish"), 54));
        game.accept(new Facts.MenuContents(1, List.copyOf(items)));
        game.accept(new Facts.MenuClosed(1));
        List<Map<String, Object>> caught = new ArrayList<>();
        game.services().triggers().listen(Id.of("fishing.trophy"), caught::add);
        chat(LINE);
        assertEquals(false, caught.getFirst().get("first"));
        assertFalse(game.alerts().contains("title New: Moldfin BRONZE"), game.alerts().toString());
        chat(LINE.replace("BRONZE", "SILVER"));
        assertEquals(true, caught.getLast().get("first"));
        assertTrue(game.alerts().contains("title New: Moldfin SILVER"), game.alerts().toString());
    }

    @Test
    void aSyncFromBeforeTheUpdateAlsoCounts() {
        game.services().trackers().tracker(TRACKER).replace("moldfin.gold", 2);
        profile(2);
        profile(1);
        chat(LINE.replace("BRONZE", "GOLD"));
        assertFalse(game.alerts().contains("title New: Moldfin GOLD"), game.alerts().toString());
    }

    @Test
    void everyGoldTrophyFishOnlyOnRequest() {
        String gold = LINE.replace("BRONZE", "GOLD");
        chat(gold);
        int before = game.alerts().size();
        chat(gold);
        assertEquals(before, game.alerts().size());
        game.kernel().settings().set(TrophyCollectionFeature.GOLD_ALERT, true);
        chat(gold);
        assertTrue(game.alerts().contains("title Moldfin GOLD"), game.alerts().toString());
    }
}
