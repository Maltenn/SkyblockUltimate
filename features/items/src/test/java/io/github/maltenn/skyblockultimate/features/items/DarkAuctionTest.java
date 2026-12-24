package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.DarkAuction.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.ItemGained;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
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

class DarkAuctionTest {
    private static final Id ID = Id.of("items.dark_auction");
    private static final String FIRST = DarkAuctionPatterns.LOT.examples().getFirst();
    private static final String BOOK = DarkAuctionPatterns.LOT.examples().get(1);
    private static final String ENDER = DarkAuctionPatterns.LOT.examples().getLast();
    private static final String SALE = DarkAuctionPatterns.SOLD.examples().getFirst();
    private static final String NONE = DarkAuctionPatterns.UNSOLD.examples().getFirst();
    private final List<Map<String, Object>> lots = new ArrayList<>();
    private final List<Map<String, Object>> results = new ArrayList<>();
    private final List<Map<String, Object>> wins = new ArrayList<>();
    private final List<String> lines = new ArrayList<>();
    private Instant now = Instant.parse("2026-12-21T18:55:00Z");
    private ReplayHarness game;
    private Values values;

    @BeforeEach
    void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().iterator().next();
        game = ReplayHarness.withServices(folder, () -> now, new ModuleDescriptor(module.id(), module.dependsOn(),
                module.features().stream().filter(f -> f.id().equals(ID)).toList()));
        game.prices().name("ENDER_ARTIFACT", "Ender Artifact").lowestBin("ENDER_ARTIFACT", 26000000);
        values = game.session().values();
        values.observe(ValueKey.of("sbu.alert.line", String.class), line -> line.ifPresent(lines::add));
        var triggers = game.services().triggers();
        triggers.listen(Id.of("items.dark_auction_lot"), lots::add);
        triggers.listen(Id.of("items.dark_auction_result"), results::add);
        triggers.listen(Id.of("items.dark_auction_won"), wins::add);
        visit("dark_auction");
    }

    @AfterEach
    void healthy() { assertTrue(game.errors().isEmpty(), game.errors().toString()); }

    private void visit(String mode) { game.accept(new Facts.Location("mini1", "SKYBLOCK", null, mode, null)); }
    private void chat(String text) { game.accept(new Facts.Chat(GameText.of(text), false)); }
    private void profile(int id) {
        chat("You are playing on profile: " + (id == 1 ? "Apple" : "Banana"));
        chat("Profile ID: 00000000-0000-0000-0000-00000000000" + id);
    }
    private void gain() {
        game.kernel().events().post(new ItemGained("ENDER_ARTIFACT", "ENDER_ARTIFACT", "Ender Artifact", 1));
    }
    private void board(String... lines) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(lines).stream().map(GameText::of).toList()));
    }
    private <T> T get(ValueKey<T> key) { return values.get(key).orElseThrow(); }
    private String history() { return game.services().trackers().tracker(ID).label("history").orElse(""); }

    @Test
    void fiveLots() {
        game.kernel().settings().set(DarkAuction.WIN_LINE, true);
        profile(1);
        assertTrue(values.get(CARD).isEmpty());
        var widget = game.hud().widget(ID);
        String preview = widget.content().apply(widget.previewReader()).toString();
        for (String word : List.of("Starting bid", "Usual bid", "Market value", "no bids", "Spent")) assertTrue(preview.contains(word));
        var filter = game.services().chatFilter();
        chat(FIRST);
        assertEquals(50000L, get(START));
        assertEquals(Map.of("item", "Nether Artifact", "start", 50000L), lots.getFirst());
        assertEquals(" (Nether Artifact)", filter.decide(NONE).inserts().getFirst().spans().getFirst().text());
        chat(NONE);
        chat(BOOK);
        chat(DarkAuctionPatterns.SOLD.examples().getLast());
        chat(ENDER);
        assertEquals("Ender Artifact", get(ITEM));
        assertEquals(26000000L, get(VALUE));
        assertTrue(get(CARD).draw(false).toString().contains("26M coins"));
        chat(SALE);
        chat(SALE);
        var insert = filter.decide(SALE).inserts().getFirst();
        assertEquals(SALE.length(), insert.at());
        assertEquals(" (Ender Artifact)", insert.spans().getFirst().text());
        gain();
        gain();
        chat(BOOK);
        chat(NONE);
        chat(ENDER);
        chat(SALE);
        assertEquals(5, lots.size());
        assertEquals(5, results.size());
        assertEquals(false, results.getFirst().get("sold"));
        assertEquals(25950000L, results.getLast().get("bid"));
        assertEquals(3L, get(SOLD));
        assertEquals(1L, get(WINS_TOTAL));
        assertEquals(25950000L, get(SPENT_TOTAL));
        assertEquals("Ender Artifact", get(LAST_ITEM));
        assertEquals(25950000L, get(LAST_BID));
        assertTrue(values.get(ITEM).isEmpty());
        assertEquals(1, wins.size());
        assertEquals(1, lines.size());
        assertTrue(lines.getFirst().contains("Won Ender Artifact"));
        String details = get(CARD).draw(true).toString();
        assertTrue(details.indexOf("Ender Artifact") < details.indexOf("Nether Artifact"));
        assertTrue(details.contains("Spent") && details.contains("no bids"));
        assertTrue(details.contains(Tone.SUCCESS.text().toString()));
        String data = history() + lots + results + wins + details;
        for (var key : values.published()) {
            if (key.value().startsWith("items.dark_auction")) data += values.get(key);
        }
        assertFalse(data.contains("qtLuna") || data.contains("LOMENJUICE"));
        now = now.plusSeconds(181);
        game.ticks(3601);
        assertTrue(values.get(CARD).isEmpty());
    }

    @Test
    void leaveReturnAndReset() {
        game.kernel().settings().set(DarkAuction.WIN_LINE, true);
        profile(1);
        for (int i = 0; i < 3; i++) {
            chat(ENDER);
            chat(SALE);
            if (i == 2) gain();
            now = now.plusSeconds(15);
        }
        visit("hub");
        assertTrue(values.get(CARD).isEmpty());
        chat(ENDER);
        chat(SALE);
        assertEquals(3, results.size());
        assertTrue(game.services().chatFilter().decide(SALE).keeps());
        visit("dark_auction");
        profile(1);
        game.kernel().events().post(EquipCatchTest.snapshot("ENDER_ARTIFACT", "Ender Artifact", "ACCESSORY"));
        gain();
        assertEquals(1, wins.size());
        assertEquals(1, lines.size());
        assertTrue(values.get(CARD).isEmpty());
        chat(ENDER);
        assertEquals(25950000L, get(USUAL));
        assertEquals(1L, get(WINS_TOTAL));
        assertTrue(get(CARD).results().isEmpty());
        chat(SALE);
        assertEquals(25950000L, results.getLast().get("usual"));
        chat(ENDER);
        game.kernel().settings().set(RESET_HISTORY, true);
        assertFalse(game.kernel().settings().get(RESET_HISTORY));
        assertTrue(history().isEmpty());
        assertTrue(values.get(USUAL).isEmpty());
        assertEquals(0L, get(WINS_TOTAL));
        assertEquals(0L, get(SPENT_TOTAL));
    }

    @Test
    void pendingAndProfileSwitch() {
        chat(FIRST);
        chat(SALE);
        now = now.plusSeconds(121);
        chat(ENDER);
        chat(SALE);
        gain();
        assertTrue(history().isEmpty());
        profile(1);
        assertEquals(1L, get(WINS_TOTAL));
        assertEquals(List.of("Ender Artifact"), List.copyOf(DarkAuctionCodec.decode(history()).rows.keySet()));
        chat(BOOK);
        profile(2);
        assertTrue(values.get(CARD).isEmpty());
        assertEquals(0L, get(WINS_TOTAL));
        chat(SALE);
        gain();
        assertTrue(history().isEmpty());
        assertEquals(1, wins.size());
        profile(1);
        assertEquals(1L, get(WINS_TOTAL));
    }

    @Test
    void sidebarAndLatePurse() {
        profile(1);
        board("Purse: 30,000,000", "Current Item:", "Travel Scroll to Sirius");
        assertEquals("Travel Scroll to Sirius", get(ITEM));
        assertTrue(values.get(START).isEmpty());
        chat(SALE);
        assertTrue(wins.isEmpty());
        board("Purse: 4,050,000", "Current Item:", "Travel Scroll to Sirius");
        assertEquals(1, wins.size());
        assertEquals(1, lots.size());
        assertTrue(values.get(ITEM).isEmpty());
    }

    /** The sidebar can name the lot before Sirius does. That is one lot, not two. */
    @Test
    void sidebarThenAnnouncementIsOneLot() {
        profile(1);
        board("Purse: 30,000,000", "Current Item:", "Nether Artifact");
        chat(FIRST);
        assertEquals(1, lots.size());
        assertEquals(50000L, get(START));
        chat(NONE);
        chat(ENDER);
        assertEquals(2, lots.size());
    }
}
