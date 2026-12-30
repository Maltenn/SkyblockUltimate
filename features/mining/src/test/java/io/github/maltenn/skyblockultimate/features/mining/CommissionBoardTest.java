package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Activity;
import io.github.maltenn.skyblockultimate.api.skyblock.Doing;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The next commission counts from the tick the menu shows it, not from the tab list's next beat. */
class CommissionBoardTest {
    private ReplayHarness game;
    private long now;
    private int finished;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.services().triggers().listen(Id.of("mining.commission_done"), ignored -> finished++);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini12B", "SKYBLOCK", null, MiningTab.DWARVEN_MINES, null));
        tab("Umber Collector: 90.5%", "Glacite Collector: 20%");
    }

    @AfterEach
    void check() {
        assertEquals(List.of(), game.errors());
    }

    private void tab(String... lines) {
        var entries = new ArrayList<>(List.of("               Info", "Area: Dwarven Mines", "Commissions:"));
        for (String line : lines) entries.add(" " + line);
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, entries.stream().map(GameText::of).toList()));
    }

    /** The lore as the game writes it: intro, name, task, rewards, progress. */
    private static SlotItem book(int slot, String name, String... end) {
        var lore = Stream.concat(Stream.of("Commissions are tasks given directly", "by the king which give bountiful",
                "rewards.", "", name, "Collect 1,000 of it.", "", "Rewards", "- 500 Glacite Powder", ""), Stream.of(end));
        return new SlotItem(slot, "minecraft:writable_book", null, 1, GameText.of("Commission #1 NEW"),
                lore.map(GameText::of).toList());
    }

    private static SlotItem open(int slot, String name, int percent) {
        return book(slot, name, "Progress", "                     " + percent + "%");
    }

    private void menu(SlotItem... items) {
        game.accept(new Facts.MenuOpened(1, GameText.of("Commissions"), 36));
        contents(items);
    }

    private void contents(SlotItem... items) {
        game.accept(new Facts.MenuContents(1, List.of(items)));
    }

    private void complete(String name) {
        game.accept(new Facts.Chat(GameText.of(name + " Commission Complete! Visit the King to claim your rewards!"), false));
    }

    private void pass(long millis) {
        now += millis;
        game.ticks(20);
    }

    private String targets() {
        return game.session().values().get(CommissionTarget.TARGETS).orElse("");
    }

    private long done() {
        return game.session().values().get(Commissions.DONE).orElse(0L);
    }

    @Test
    void chatEndsACommissionAtOnceAndItCountsOnce() {
        complete("UMBER COLLECTOR");
        assertEquals("Glacite Collector: Glacite", targets());
        assertEquals(1, done());
        // A beat that was already on its way.
        tab("Umber Collector: 99%", "Glacite Collector: 21%");
        assertEquals(1, done());
        tab("Umber Collector: DONE", "Glacite Collector: 21%");
        pass(CommissionBoard.HOLD);
        assertEquals("Glacite Collector: Glacite", targets());
        assertEquals(1, finished);
    }

    private boolean busy() {
        return game.kernel().services().get(Doing.class).now().equals(java.util.Optional.of(Activity.COMMISSIONS));
    }

    /** Being in the mines is no sign of it, and neither is a list of commissions that stands still. */
    @Test
    void workingAtOneIsDoingCommissions() {
        game.kernel().services().get(Doing.class).follow();
        pass(60_000);
        assertFalse(busy());
        tab("Umber Collector: 92%", "Glacite Collector: 20%");
        assertTrue(busy());
    }

    @Test
    void theMenuIsASignTooButProgressBesideAFinishedOneLeftLyingIsNot() {
        var doing = game.kernel().services().get(Doing.class);
        doing.follow();
        tab("Umber Collector: DONE", "Glacite Collector: 20%");
        assertTrue(busy());
        pass(25 * 60_000);
        assertFalse(busy());
        tab("Umber Collector: DONE", "Glacite Collector: 22%");
        assertFalse(busy());
        menu(open(11, "Glacite Collector", 22));
        assertTrue(busy());
    }

    /** On joining a mineshaft, as recorded on 2026-12-30: the chat line comes 0.15 to 0.8 s before the first tab list. */
    @Test
    void oneThatIsDoneBeforeTheFirstListIsSaidOnce() {
        game.warp("mini34C", MiningTab.MINESHAFT, "Mango", "00000000-0000-0000-0000-000000000000");
        complete("MINESHAFT EXPLORER");
        assertEquals(1, finished);
        assertTrue(game.said().getLast().contains("Mineshaft Explorer done"), game.said().toString());
        tab("Mineshaft Explorer: DONE", "Scrap Collector: 0%");
        tab("Mineshaft Explorer: DONE", "Scrap Collector: 5%");
        assertEquals(1, finished);
        // Claimed, given again and done again: that is another one.
        tab("Mineshaft Explorer: 0%", "Scrap Collector: 5%");
        tab("Mineshaft Explorer: DONE", "Scrap Collector: 5%");
        assertEquals(2, finished);
    }

    @Test
    void aListFromBeforeDoesNotSayItAgain() {
        game.warp("mini34C", MiningTab.MINESHAFT, "Mango", "00000000-0000-0000-0000-000000000000");
        complete("SCRAP COLLECTOR");
        tab("Scrap Collector: 95%", "Corpse Looter: 0%");
        tab("Scrap Collector: DONE", "Corpse Looter: 0%");
        assertEquals(1, finished);
    }

    @Test
    void theMenuShowsTheNextOneBeforeTheTabList() {
        tab("Umber Collector: DONE", "Glacite Collector: 20%");
        menu(book(11, "Umber Collector", "COMPLETED", "", "Click to claim rewards!"), open(12, "Glacite Collector", 20));
        assertEquals(1, done());
        // While the clicked book is away nothing changes.
        contents(open(12, "Glacite Collector", 20));
        assertEquals(1, done());
        contents(open(11, "Tungsten Collector", 0), open(12, "Glacite Collector", 20));
        assertEquals("Tungsten Collector: Tungsten\nGlacite Collector: Glacite", targets());
        assertEquals(0, done());
        game.accept(new Facts.MenuClosed(1));
        tab("Tungsten Collector: 0%", "Glacite Collector: 20%");
        tab("Tungsten Collector: 3%", "Glacite Collector: 20%");
        assertTrue(game.session().values().get(Commissions.LIST).orElse("").startsWith("Tungsten Collector: 3%"));
    }

    @Test
    void theSameOneAgainIsOpenAgain() {
        tab("Umber Collector: DONE", "Glacite Collector: 20%");
        menu(open(11, "Umber Collector", 0), open(12, "Glacite Collector", 20));
        assertEquals("Umber Collector: Umber\nGlacite Collector: Glacite", targets());
        assertEquals(0, done());
    }

    @Test
    void anotherIslandsPageAndUnknownBooksAreLeftAlone() {
        String before = targets();
        menu(open(11, "Goblin Slayer", 0), open(12, "Mithril Miner", 50));
        assertEquals(before, targets());
        contents(open(11, "Tungsten Collector", 0), book(12, "Glacite Collector", "Something new"));
        assertEquals(before, targets());
    }

    @Test
    void theTabListHasTheLastWord() {
        menu(open(11, "Tungsten Collector", 0), open(12, "Glacite Collector", 20));
        assertTrue(targets().contains("Tungsten"));
        pass(CommissionBoard.HOLD);
        assertTrue(targets().contains("Umber"));
        menu(open(11, "Tungsten Collector", 0), open(12, "Glacite Collector", 20));
        assertTrue(targets().contains("Tungsten"));
        tab("Ruby Gemstone Collector: 5%");
        assertEquals("Ruby Gemstone Collector: Ruby", targets());
    }

    @Test
    void itGoesOnWhenTheFirstFeatureThatAskedIsOff() {
        var settings = game.kernel().services().get(Settings.class);
        menu(open(11, "Tungsten Collector", 0), open(12, "Glacite Collector", 20));
        for (String id : List.of("commissions", "call", "area_walls", "commission_route")) {
            settings.set(Setting.toggle("mining." + id + ".enabled", true), false);
        }
        game.kernel().features().refresh();
        pass(1000);
        assertTrue(game.session().values().get(Commissions.LIST).isEmpty(), "switched off");
        assertTrue(targets().contains("Glacite"));
        complete("GLACITE COLLECTOR");
        assertFalse(targets().contains("Glacite"));
    }

    @Test
    void oneFeatureAloneEndsWithoutHandingItOnToItself() {
        var settings = game.kernel().services().get(Settings.class);
        var readers = List.of("call", "area_walls", "commission_route", "commission_target", "hollows_veins", "tunnel_gems",
                "commissions");
        for (String id : readers) {
            settings.set(Setting.toggle("mining." + id + ".enabled", true), false);
            game.kernel().features().refresh();
            game.ticks(3);
        }
        settings.set(Setting.toggle("mining.commissions.enabled", true), true);
        game.kernel().features().refresh();
        assertTrue(game.session().values().get(Commissions.LIST).orElse("").startsWith("Umber Collector"));
        settings.set(Setting.toggle("mining.commissions.enabled", true), false);
        game.kernel().features().refresh();
        game.ticks(3);
        assertEquals(List.of(), game.errors());
    }
}
