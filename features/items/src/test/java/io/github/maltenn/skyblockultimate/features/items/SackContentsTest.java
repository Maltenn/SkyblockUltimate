package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.SackContents.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.CommandCompletions;
import io.github.maltenn.skyblockultimate.api.command.CompletionQuery;
import io.github.maltenn.skyblockultimate.api.command.CompletionSource;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SackContentsTest {
    @TempDir Path folder;
    private ReplayHarness game;
    private Values values;
    private long now = 10000;
    private final Map<String, CompletionSource> commands = new HashMap<>();
    private final List<Map<String, Object>> reads = new ArrayList<>();
    private final List<Map<String, Object>> fills = new ArrayList<>();

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new)).showNotices();
        game.kernel().services().register(CommandCompletions.class, (command, source) -> {
            commands.put(command, source);
            return () -> commands.remove(command);
        });
        game.prices().name("COAL", "Coal").bazaar("COAL", 6, 4).npc("COAL", 2);
        values = game.session().values();
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        game.services().triggers().listen(Id.of("items.sack_read"), reads::add);
        game.services().triggers().listen(Id.of("items.sack_full"), fills::add);
        profile(1);
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void chat(String line, String... hover) {
        game.accept(new Facts.Chat(GameText.of(line), false, List.of(hover)));
    }

    private void profile(int id) {
        chat("You are playing on profile: " + (id == 1 ? "Apple" : "Pear"));
        chat("Profile ID: 00000000-0000-0000-0000-00000000000" + id);
    }

    private SlotItem icon(int slot, String id, String name, String... lore) {
        return new SlotItem(slot, "minecraft:coal", id, 1, GameText.of(name),
                List.of(lore).stream().map(GameText::of).toList());
    }

    private void open(String title, SlotItem... items) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(1, List.of(items)));
    }

    private void mining(int coal) {
        open("Mining Sack", icon(11, "COAL", "Coal", "Stored: " + coal + "/20.1k"),
                icon(12, "IRON", "Iron", "Stored: 0/20.1k"));
    }

    private void hub() {
        open("Sacks", icon(11, null, "Large Mining Sack"), icon(12, null, "Fishing Sack"));
    }

    private String draw(int slot, boolean shift) {
        var menu = game.kernel().services().get(SkyblockState.class).menu();
        var panels = game.services().menuPanels();
        var layout = new ElementLayout(new FixedWidthMeasurer());
        var canvas = new TextCanvas(120, 60);
        if (slot < 0) {
            panels.update(new MenuContents(menu, List.of()), Themes.MODERN, layout);
            panels.drawList().replay(canvas);
        } else {
            var current = menu.orElseThrow();
            panels.hover(current, current.item(slot).orElseThrow(), shift, Themes.MODERN, layout);
            panels.hoverDrawList().replay(canvas);
        }
        return canvas.toString();
    }

    private List<String> tips(String id) {
        var item = ItemReader.read(ItemReader.parseJson("{\"id\":\"" + id + "\"}"), id, List.of(), 1).orElseThrow();
        return game.services().tooltips().lines(item).stream().map(TooltipLine::text)
                .filter(s -> s.startsWith("In sacks")).toList();
    }

    private void enabled(boolean enabled) {
        game.kernel().settings().set(Setting.toggle("items.sack_contents.enabled", true), enabled);
        game.kernel().features().refresh();
        game.ticks(2);
    }

    @Test
    void sharedSummaryAndRateLimit() {
        mining(20156);
        assertEquals(List.of(Map.of("sack", "Mining Sack", "items", 1L, "value", 80624L, "full", 0L)), reads);
        assertEquals(1L, values.get(NEAR_FULL).orElseThrow());
        hub();
        // The next summary reports nothing from before this reading.
        now += 33_000;
        game.kernel().settings().set(FULL_SOUND, true);
        var before = values.get(SackStock.STOCK).orElseThrow();
        String add = "[Sacks] +4 items. (Last 30s.)";
        String detail = "+4 Coal (Large Mining Sack)";
        chat(add, detail);
        assertEquals(16.0, values.get(SackChanges.LAST_NET).orElseThrow());
        assertEquals(List.of(20156L, 20160L), List.of(before, values.get(SackStock.STOCK).orElseThrow())
                .stream().map(s -> s.forItem("COAL").orElseThrow().amount()).toList());
        assertEquals(20160L, values.get(ITEMS).orElseThrow());
        assertEquals(1L, values.get(FULL).orElseThrow());
        assertEquals(List.of(Map.of("item", "Coal", "item_id", "COAL", "sack", "Mining Sack",
                "capacity", 20160L, "amount", 20160L)), fills);
        assertEquals("Coal sack full · 20,160", values.get(ValueKey.of("sbu.alert.line", String.class)).orElseThrow());
        now += 1000;
        chat("[Sacks] -4 items. (Last 30s.)", "-4 Coal (Mining Sack)");
        chat(add, detail);
        assertEquals(2, fills.size());
        assertEquals(1, game.alerts().stream().filter("sound PING"::equals).count());
        assertEquals(1L, values.get(ValueKey.of("sbu.alert.line_count", Long.class)).orElseThrow());
        now++;
        chat(add, "+2 Coal (Mining Sack)\nand 2 other items");
        chat(add);
        assertEquals(6L, values.get(UNACCOUNTED).orElseThrow());
        assertTrue(tips("COAL").getFirst().contains("~"));
        assertTrue(draw(-1, false).contains("6 changes missed"));
        mining(20160);
        assertEquals(2, fills.size());
    }

    @Test
    void cardsTooltipCompletionAndOff() {
        mining(1204);
        assertTrue(draw(11, false).isBlank());
        assertTrue(tips("COAL").isEmpty());
        hub();
        assertTrue(draw(11, false).contains("1,204"));
        assertTrue(draw(12, false).contains("Open it once to remember it"));
        assertTrue(draw(-1, false).contains("Mining Sack"));
        assertTrue(draw(-1, false).contains("Fishing Sack"));
        game.kernel().settings().set(REQUIRE_SHIFT, true);
        assertTrue(draw(11, false).isBlank());
        assertTrue(draw(11, true).contains("Mining Sack"));
        assertEquals(List.of("In sacks: 1,204 (6% full)"), tips("COAL"));
        assertTrue(tips("IRON").isEmpty());
        var source = commands.get("gfs");
        var query = new CompletionQuery("gfs", 0, "", List.of());
        var list = source.candidates(query);
        assertEquals("Coal", list.getFirst().text());
        assertEquals(2, list.getFirst().boost());
        assertEquals("1,204 · 6% full · Mining Sack", list.getFirst().tooltip().orElseThrow());
        assertTrue(list.getLast().dim());
        assertEquals(-1, list.getLast().boost());
        assertEquals("1204", source.candidates(new CompletionQuery("gfs", 1, "", List.of("coal"))).getFirst().text());
        assertTrue(values.get(SackCard.KEY).isPresent());
        enabled(false);
        assertFalse(commands.containsKey("gfs"));
        assertTrue(draw(11, true).isBlank());
        assertFalse(draw(-1, false).contains("Mining Sack"));
        assertTrue(values.get(SackCard.KEY).isEmpty());
        assertTrue(tips("COAL").isEmpty());
    }

    @Test
    void profilesRestartAndForget() {
        mining(42);
        hub();
        assertTrue(draw(11, false).contains("42"));
        profile(2);
        assertTrue(values.get(VALUE).isEmpty());
        assertFalse(draw(11, false).contains("42"));
        profile(1);
        assertEquals(42L, values.get(ITEMS).orElseThrow());
        now++;
        chat("[Sacks] +2 items. (Last 30s.)");
        game.services().flush();
        enabled(false);
        enabled(true);
        assertEquals(42L, values.get(ITEMS).orElseThrow());
        healthy();
        start();
        assertEquals(42L, values.get(ITEMS).orElseThrow());
        assertTrue(tips("COAL").getFirst().contains("~"));
        assertEquals(0L, values.get(UNACCOUNTED).orElseThrow());
        game.services().triggers().fire(Id.of("items.sacks_forget"), Map.of());
        assertTrue(values.get(VALUE).isEmpty());
        profile(2);
        profile(1);
        assertTrue(values.get(ITEMS).isEmpty());
    }

    @Test
    void chatOnlyThenMenuResolvesTheNameAndReplacesTheEstimate() {
        chat("[Sacks] +17 items. (Last 30s.)", "+17 Blue Ore (Large Mining Sack)");
        assertEquals(0L, values.get(KNOWN).orElseThrow());
        assertEquals(1L, values.get(UNPRICED).orElseThrow());
        var names = new CompletionQuery("gfs", 0, "", List.of());
        assertTrue(commands.get("gfs").candidates(names).getFirst().tooltip().orElseThrow().contains("17+"));
        game.prices().npc("BLUE", 2);
        open("Mining Sack", icon(11, "BLUE", "Blue Ore", "Stored: 20/2,240"));
        assertEquals(20L, values.get(ITEMS).orElseThrow());
        assertEquals(40.0, values.get(VALUE).orElseThrow());
        assertEquals(1L, values.get(KNOWN).orElseThrow());
        hub();
        // The next summary reports nothing from before this reading.
        now += 33_000;
        chat("[Sacks] +3 items. (Last 30s.)", "+3 Blue Ore (Mining Sack)");
        assertTrue(tips("BLUE").getFirst().contains("In sacks: 23"));
        assertEquals(46.0, values.get(VALUE).orElseThrow());
        game.kernel().settings().set(TOOLTIP, false);
        game.kernel().settings().set(GFS, false);
        assertTrue(tips("BLUE").isEmpty());
        assertTrue(commands.get("gfs").candidates(names).isEmpty());
    }

    @Test
    void repricesAndFiltersWithoutReadingAgain() {
        mining(100);
        var settings = game.kernel().settings();
        assertEquals(400.0, values.get(VALUE).orElseThrow());
        settings.set(PRICE, "sell_order");
        assertEquals(600.0, values.get(VALUE).orElseThrow());
        settings.set(PRICE, "npc");
        assertEquals(200.0, values.get(VALUE).orElseThrow());
        settings.set(PRICE, "insta_sell");
        assertEquals(400.0, values.get(VALUE).orElseThrow());
        settings.set(FILTER, ">450");
        assertEquals(0.0, values.get(FILTERED).orElseThrow());
        now += 3600000;
        game.prices().bazaar("COAL", 6, 5);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        assertEquals(500.0, values.get(FILTERED).orElseThrow());
        assertEquals(1.0, values.get(OLDEST).orElseThrow());
        assertEquals(1, reads.size());
    }

    @Test
    void npcValuation() {
        game.prices().valuation(Valuation.NPC);
        mining(100);
        assertEquals(200, values.get(VALUE).orElseThrow());
        assertTrue(values.get(SackCard.KEY).orElseThrow().coins().contains("NPC"));
        game.prices().npc("COAL", 0);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.NPC));
        assertTrue(values.get(VALUE).isEmpty());
        assertEquals("no price", values.get(SackCard.KEY).orElseThrow().coins());
        game.kernel().settings().set(PRICE, "sell_order");
        assertEquals(600, values.get(VALUE).orElseThrow());
        assertFalse(values.get(SackCard.KEY).orElseThrow().coins().contains("NPC"));
    }

    /** One message can fill two sacks, and the second line would hide the first. */
    @Test
    void twoSacksFilledTogetherShareTheLine() {
        game.prices().name("IRON", "Iron");
        List<String> lines = new ArrayList<>();
        values.observe(ValueKey.of("sbu.alert.line", String.class), line -> line.ifPresent(lines::add));
        open("Mining Sack", icon(11, "COAL", "Coal", "Stored: 20156/20.1k"),
                icon(12, "IRON", "Iron", "Stored: 20156/20.1k"));
        hub();
        now += 33_000;
        chat("[Sacks] +8 items. (Last 30s.)", "+4 Coal (Large Mining Sack)", "+4 Iron (Large Mining Sack)");
        assertEquals(2, fills.size());
        assertEquals(List.of("Coal, Iron sacks full"), lines);
    }

    /** Thirty features ask what lies in the sacks: the counts are not Sack contents' own. */
    @Test
    void theCountsGoOnForOthersWithoutAWord() {
        enabled(false);
        mining(20156);
        hub();
        now += 33_000;
        chat("[Sacks] +4 items. (Last 30s.)", "+4 Coal (Large Mining Sack)");
        var stock = values.get(SackStock.STOCK).orElseThrow().forItem("COAL").orElseThrow();
        assertEquals(20160L, stock.amount());
        assertTrue(stock.exact());
        assertTrue(values.get(ITEMS).isEmpty());
        assertTrue(values.get(SackCard.KEY).isEmpty());
        assertEquals(List.of(), reads);
        assertEquals(List.of(), fills);
        assertEquals(List.of(), game.said().stream().filter(line -> line.contains("full")).toList());
        assertEquals(List.of(), tips("COAL"));
        assertEquals("", draw(-1, false).strip());
        assertFalse(commands.containsKey("gfs"));
        // Back on, it knows what was counted meanwhile.
        enabled(true);
        assertEquals(20160L, values.get(ITEMS).orElseThrow());
        assertEquals(List.of("In sacks: 20,160 (100% full)"), tips("COAL"));
    }
}
