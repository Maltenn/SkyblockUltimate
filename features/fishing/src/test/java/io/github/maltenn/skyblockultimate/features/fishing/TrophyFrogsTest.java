package io.github.maltenn.skyblockultimate.features.fishing;

import static io.github.maltenn.skyblockultimate.features.fishing.TrophyFrogs.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.Values;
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

class TrophyFrogsTest {
    private static final String LINE = "TROPHY FROG! You caught a Common Frog BRONZE.";
    @TempDir Path folder;
    private Instant now = Instant.parse("2026-12-16T12:00:00Z");
    private ReplayHarness game;
    private Values values;

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "galatea", null));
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

    private void profile(int id) {
        chat("You are playing on profile: " + (id == 1 ? "Apple" : "Banana"));
        chat("Profile ID: 00000000-0000-0000-0000-00000000000" + id);
    }

    @Test
    void pityCountsCatchesAndNotFrogsFoundInTheBag() {
        game.kernel().events().post(new InventorySnapshot(Map.of(5, stack("COMMON_FROG_SILVER", "Common Frog", 1))));
        assertEquals(101L, values.get(PITY_LEFT).orElseThrow());
        now = now.plusSeconds(600);
        game.ticks(20);
        chat(LINE);
        assertEquals("Common Frog Gold within 100", values.get(PITY).orElseThrow());
        assertTrue(game.services().chatFilter().decide(LINE).inserts().getFirst().hover().orElseThrow()
                .endsWith("\nGold within 99 · Diamond within 299 catches"));
        game.warp("mini2", "galatea", "Apple", "00000000-0000-0000-0000-000000000001");
        assertEquals(100L, values.get(PITY_LEFT).orElseThrow());
        profile(2);
        assertTrue(values.get(PITY_LEFT).isEmpty());
    }

    @Test
    void anOldSaveDoesNotKnowWhichTiersCameFromTheBag() {
        var saved = game.services().trackers().tracker(TrophyFrogs.TRACKER);
        saved.replace("bullfrog.bronze", 9);
        saved.replace("bullfrog.silver", 1);
        saved.removeLabel("unseen");
        profile(2);
        profile(1);
        assertEquals(43L, values.get(PITY_LEFT).orElseThrow(), "ten counted, two of them perhaps never caught");
        assertEquals(2, saved.total("bullfrog.unseen"));
        saved.replace("bullfrog.unseen", 0);
        profile(2);
        profile(1);
        assertEquals(41L, values.get(PITY_LEFT).orElseThrow(), "only once");
    }

    @Test
    void aDoubleCatchIsOneTowardsACertainTier() {
        String line = "TROPHY FROG! You caught Reality Hopper BRONZE x2!";
        assertTrue(game.services().chatFilter().decide(line).inserts().getFirst().hover().orElseThrow()
                .endsWith("\nGold within 50 · Diamond within 150 catches"));
        chat(line);
        assertEquals(50L, values.get(PITY_LEFT).orElseThrow());
        game.warp("mini2", "galatea", "Apple", "00000000-0000-0000-0000-000000000001");
        assertEquals(50L, values.get(PITY_LEFT).orElseThrow());
    }

    private List<Map<String, Object>> listen(String name) {
        List<Map<String, Object>> events = new ArrayList<>();
        game.services().triggers().listen(Id.of("trophy_frog." + name), events::add);
        return events;
    }

    private static SlotItem slot(int index, String name, String... lore) {
        return new SlotItem(index, "minecraft:player_head", null, 1, GameText.of(name),
                List.of(lore).stream().map(GameText::of).toList());
    }

    private static SkyblockItem stack(String id, String name, int count) {
        return new SkyblockItem(id, Optional.empty(), name, List.of(), count, Optional.empty(), "", false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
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
        assertEquals(true, first.getFirst().get("new_frog"));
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
    void doubleCatchCountsTwice() {
        // Feesh TrophyCatchPublisher.kt example.
        String line = "TROPHY FROG! You caught Reality Hopper BRONZE x2!";
        assertTrue(game.services().chatFilter().decide(line).inserts().getFirst().spans().getFirst().text().startsWith(" (#2"));
        chat(line);
        assertEquals(2L, values.get(TOTAL).orElseThrow());
        assertEquals(1L, values.get(CELLS).orElseThrow());
    }

    @Test
    void alertsAndSignals() {
        game.kernel().settings().set(NEW_TIER_ALERT, true);
        var events = listen("new_tier");
        chat(LINE);
        assertEquals(List.of("title New frog: Common Frog", "sound RARE"), game.alerts());
        assertEquals("chat", events.getFirst().get("source"));
        chat("NEW DISCOVERY: Common Frog BRONZE");
        chat("NEW DISCOVERY: Blobfish DIAMOND");
        chat(LINE.replace("Common", "Unknown"));
        assertEquals(1L, values.get(TOTAL).orElseThrow());
        chat("NEW DISCOVERY: Common Frog GOLD");
        chat(LINE.replace("BRONZE", "GOLD"));
        assertEquals("discovery", events.getLast().get("source"));
        assertEquals(false, events.getLast().get("new_frog"));
        assertEquals(2L, values.get(TOTAL).orElseThrow());
        assertEquals(3, game.alerts().size());
        assertEquals("chat [SBU] New tier: Common Frog GOLD (2/48)", game.alerts().getLast());
        chat(LINE.replace("BRONZE", "DIAMOND"));
        chat(LINE.replace("BRONZE", "DIAMOND"));
        assertEquals(3, game.alerts().stream().filter("sound RARE"::equals).count());
    }

    @Test
    void inventoryBeforeChatStillDisplaysAndCountsOneCatch() {
        var snapshot = new InventorySnapshot(Map.of(0, stack("COMMON_FROG_BRONZE", "Common Frog", 1)));
        game.kernel().events().post(snapshot);
        chat("NEW DISCOVERY: Common Frog BRONZE");
        game.kernel().settings().set(CATCH_LINE, "compact");
        var filter = game.services().chatFilter();
        assertEquals(" (#1 · new)", filter.decide(LINE).inserts().getFirst().spans().getFirst().text());
        chat(LINE);
        assertEquals(1L, values.get(TOTAL).orElseThrow());
        assertTrue(filter.decide(LINE).hide());
        chat(LINE);
        game.kernel().events().post(snapshot);
        assertEquals(2L, values.get(TOTAL).orElseThrow());
    }

    @Test
    void inventoryAndProfiles() {
        var events = listen("new_tier");
        var snapshot = new InventorySnapshot(Map.of(5, stack("COMMON_FROG_SILVER", "Common Frog", 7)));
        game.kernel().events().post(snapshot);
        game.kernel().events().post(snapshot);
        assertEquals("item", events.getFirst().get("source"));
        assertEquals(1, events.size());
        assertEquals(1L, values.get(TOTAL).orElseThrow());
        profile(2);
        assertEquals(0L, values.get(TOTAL).orElseThrow());
        chat(LINE);
        profile(1);
        assertEquals("200000000000", values.get(TIER_MASKS).orElseThrow());
        assertFalse(values.get(RECENT).orElseThrow());
    }

    private static SlotItem row(int index, String name) {
        return slot(index, name, "Bronze ✔ (1,204)", "Silver ✖", "Gold ✔ (1)", "Diamond ✖");
    }

    @Test
    void menuReplacesOnlyCompleteVisibleRowsAndRequiresThreeForUnknownTitle() {
        var events = listen("synced");
        chat(LINE);
        game.accept(new Facts.MenuOpened(1, GameText.of("Trophy Frogs"), 54));
        var common = row(10, "Common Frog");
        var hidden = new SlotItem(11, "minecraft:gray_dye", null, 1, GameText.of("Tree Frog"),
                List.of("Bronze ✔ (2)", "Silver ✖", "Gold ✖", "Diamond ✖").stream().map(GameText::of).toList());
        game.accept(new Facts.MenuContents(1, List.of(common, hidden, slot(12, "Cave Frog", "Gold ✔ (1)"))));
        assertEquals(1205L, values.get(TOTAL).orElseThrow());
        now = now.plusSeconds(120);
        var two = List.of(common, row(12, "Cave Frog"));
        game.accept(new Facts.MenuContents(1, two));
        assertEquals(2L, values.get(SYNCED_MINUTES).orElseThrow());
        assertEquals(1, events.size());
        game.accept(new Facts.MenuClosed(1));
        game.accept(new Facts.MenuOpened(2, GameText.of("Collection"), 54));
        game.accept(new Facts.MenuContents(2, List.of(common, row(13, "Bullfrog"))));
        assertEquals(2L, values.get(FOUND).orElseThrow());
        game.accept(new Facts.MenuContents(2, List.of(common, row(13, "Bullfrog"), row(14, "Tree Frog"))));
        assertEquals(4L, values.get(FOUND).orElseThrow());
        assertEquals(2, events.size());
        game.accept(new Facts.MenuClosed(2));
    }

    @Test
    void activeIslandOrRecentAndToggle() {
        assertEquals(Element.EMPTY, content(values));
        String fish = "TROPHY FISH! You caught Blobfish BRONZE!";
        chat(fish);
        assertTrue(content(values).toString().contains("Common Frog"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "torrhus_canyon", null));
        assertNotEquals(Element.EMPTY, content(values));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        assertEquals(Element.EMPTY, content(values));
        chat(LINE);
        assertNotEquals(Element.EMPTY, content(values));
        game.kernel().settings().set(HUD, false);
        assertEquals(Element.EMPTY, content(values));
        now = now.plusSeconds(600);
        game.ticks(20);
        assertFalse(values.get(RECENT).orElseThrow());
    }

    @Test
    void aFrogTellsItsLotusAndCoins() {
        var frogs = stack("COMMON_FROG_SILVER", "Common Frog", 7);
        var tips = game.services().tooltips();
        assertEquals("Ribery: 16 Lotus", tips.lines(frogs).getFirst().text());
        game.prices().bazaar("LOTUS", 1200, 1000).npc("LOTUS", 5);
        assertEquals("Ribery: 16 Lotus (~16k)", tips.lines(frogs).getFirst().text());
        assertEquals("Ribery: 112 Lotus (~112k)", tips.lines(frogs, true).getFirst().text());
        game.prices().valuation(io.github.maltenn.skyblockultimate.api.price.Valuation.NPC);
        assertEquals("Ribery: 16 Lotus (~80)", tips.lines(frogs).getFirst().text());
        assertTrue(tips.lines(stack("BLOBFISH_SILVER", "Blobfish", 1)).stream()
                .noneMatch(line -> line.text().contains("Lotus")));
        game.kernel().events().post(new InventorySnapshot(Map.of(5, frogs)));
        assertEquals(112L, values.get(HELD_LOTUS).orElseThrow());
        chat("TROPHY FISH! You caught Blobfish BRONZE!");
        assertTrue(content(values).toString().contains("112 Lotus"));
        game.kernel().events().post(new InventorySnapshot(Map.of()));
        assertFalse(content(values).toString().contains("Lotus"));
        game.kernel().settings().set(LOTUS_TOOLTIP, false);
        assertTrue(tips.lines(frogs).isEmpty());
    }

    @Test
    void completeOnce() {
        var events = listen("complete");
        for (var frog : FrogCatalog.all()) for (var tier : TrophyTier.values()) {
            chat("TROPHY FROG! You caught " + frog.name() + " " + tier + "!");
        }
        chat(LINE);
        assertEquals(48L, values.get(CELLS).orElseThrow());
        assertEquals(1, events.size());
        assertEquals(1, game.alerts().stream().filter("sound LEVEL_UP"::equals).count());
    }

    @Test
    void doubleCatchAfterItsDiscoveryLineStillCountsTwo() {
        chat("NEW DISCOVERY: Reality Hopper BRONZE");
        chat("TROPHY FROG! You caught Reality Hopper BRONZE x2!");
        assertEquals(2L, values.get(TOTAL).orElseThrow());
    }

    @Test
    void anotherDiamondIsNotCalledANewFrog() {
        String diamond = LINE.replace("BRONZE", "DIAMOND");
        chat(diamond);
        now = now.plusSeconds(60);
        game.ticks(1200);
        chat(diamond);
        var titles = game.alerts().stream().filter(alert -> alert.startsWith("title ")).toList();
        assertEquals(List.of("title New frog: Common Frog", "title Common Frog DIAMOND"), titles);
    }

    @Test
    void frogsSeenBeforeTheProfileIdGoToTheRightProfile() {
        var snapshot = new InventorySnapshot(Map.of(5, stack("COMMON_FROG_SILVER", "Common Frog", 1)));
        // A profile switch is a new connection. The inventory is there before the profile lines.
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini2B", "SKYBLOCK", null, "galatea", null));
        game.kernel().events().post(snapshot);
        assertEquals(List.of(), game.alerts());
        profile(2);
        game.kernel().events().post(snapshot); // the client sends it again once the profile is known
        assertEquals(1L, values.get(TOTAL).orElseThrow());
        profile(1);
        assertEquals(0L, values.get(TOTAL).orElseThrow());
    }
}
