package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Calls, the Forge alert, the daily bonus and the Commissions menu, with every mining feature running. */
class CommissionCallsTest {
    private static final String ONE = "00000000-0000-0000-0000-000000000001";
    private static final String TWO = "00000000-0000-0000-0000-000000000002";
    private static final String HAND_IN = "title Goblin Slayer done · /call mismyla";
    private static final Vec3 FAR = new Vec3(-120, 100, 180);
    private static final Vec3 KING = new Vec3(129.5, 196, 196.5);

    /** 16:00 at Hypixel. */
    private Instant now = Instant.parse("2026-12-16T21:00:00Z");
    private Vec3 feet = FAR;
    private ReplayHarness game;
    private Values values;
    private Settings settings;

    @BeforeEach void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new)).showNotices();
        values = game.session().values();
        settings = game.kernel().settings();
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.of(feet); }
        });
        game.warp("mini1", "mining_3", "Apple", ONE);
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    private void wait(int seconds) {
        now = now.plusSeconds(seconds);
        game.ticks(20);
    }

    private void tab(String... rows) {
        var all = new ArrayList<>(List.of("               Info", "Area: Dwarven Mines", " Server: mini1"));
        all.addAll(Arrays.asList(rows));
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, all.stream().map(GameText::of).toList()));
    }

    private void chat(String text) { game.accept(new Facts.Chat(GameText.of(text), false)); }

    private void complete(String name) {
        chat(name + " Commission Complete! Visit the King to claim your rewards!");
    }

    private void finish() {
        tab("Commissions:", " Goblin Slayer: 90%");
        tab("Commissions:", " Goblin Slayer: DONE");
    }

    private static SlotItem head(int slot, String name, String... lore) {
        return new SlotItem(slot, "minecraft:player_head", null, 1, GameText.of(name),
                Arrays.stream(lore).map(GameText::of).toList());
    }

    private void menu(String title, SlotItem... items) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(1, List.of(items)));
    }

    /** As recorded on 2026-12-17. */
    private void phone(String... contacts) {
        var items = new ArrayList<SlotItem>();
        for (String name : contacts) {
            items.add(head(19 + items.size(), name, "Access Commissions remotely.", "", "Right-click to manage!",
                    "Left-click to call!"));
        }
        menu("Abiphone XIII Jade", items.toArray(SlotItem[]::new));
        game.accept(new Facts.MenuClosed(1));
    }

    private long said(String alert) { return game.alerts().stream().filter(alert::equals).count(); }

    private String call() { return values.get(CallKey.CALL).orElse(""); }

    @Test void nobodyIsNamedWithoutTheContact() {
        finish();
        assertEquals(1, said("title Goblin Slayer done"));
        assertEquals("", call());
        menu("Contacts Directory", head(19, "Queen Mismyla", "Requirement", "Give her a Royal Pigeon"));
        assertEquals("", call(), "listed is not owned");
    }

    @Test void aFinishedCommissionIsOneCallAway() {
        phone("Queen Mismyla");
        assertEquals("", call(), "nothing to hand in yet");
        finish();
        assertEquals(1, said(HAND_IN));
        assertEquals("mismyla", call());
        assertEquals("Commission done", values.get(CallKey.WHY).orElseThrow());
        assertNotEquals(Optional.of(true), values.get(CommissionRoute.RETURNING), "no walk while a call is quicker");
        tab("Commissions:", " Mithril Miner: 0%");
        assertEquals("", call());
    }

    @Test void besideTheKingYouWalk() {
        phone("Queen Mismyla");
        feet = KING;
        finish();
        assertEquals(1, said("title Goblin Slayer done"));
        assertEquals(0, said(HAND_IN));
        assertEquals(Optional.of(true), values.get(CommissionRoute.RETURNING));
        assertEquals("mismyla", call(), "the key still works");
    }

    @Test void aRoyalPigeonNeedsNoHint() {
        phone("Queen Mismyla");
        var pigeon = new SkyblockItem("ROYAL_PIGEON", Optional.empty(), "Royal Pigeon", List.of(), 1, Optional.empty(), "",
                false, Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
        game.kernel().events().post(new InventorySnapshot(Map.of(3, pigeon)));
        finish();
        assertEquals(0, said(HAND_IN));
        assertEquals(1, said("title Goblin Slayer done"));
    }

    @Test void contactsStayWithTheirProfileAcrossWarps() {
        phone("Queen Mismyla");
        game.warp("mini2", "mining_3", "Apple", ONE);
        tab("Commissions:", " Goblin Slayer: DONE");
        assertEquals("mismyla", call(), "a commission from before the warp still counts");
        assertEquals(0, said(HAND_IN), "but it is no news");
        game.warp("shaft", "mineshaft", "Apple", ONE);
        tab("Commissions:", " Goblin Slayer: DONE");
        assertEquals("", call(), "no calls from a mineshaft");
        game.warp("mini3", "mining_3", "Pear", TWO);
        tab("Commissions:", " Goblin Slayer: DONE");
        assertEquals("", call());
    }

    @Test void aBadSignalCanBeRedialled() {
        List<String> lines = new ArrayList<>();
        var line = ValueKey.of("sbu.alert.line", String.class);
        values.observe(line, ignored -> values.get(line).ifPresent(lines::add));
        for (String words : CallPatterns.BAD_SIGNAL.examples()) {
            chat(words);
            assertEquals("fred", call(), words);
            menu("The Forge");
            assertEquals("", call(), "the call went through");
            game.accept(new Facts.MenuClosed(1));
        }
        assertEquals("Bad signal · /call fred again", lines.getFirst());
        chat("[NPC] Fred: ✆ Hello there!");
        assertEquals("", call());
        chat(CallPatterns.BAD_SIGNAL.examples().getFirst());
        wait(61);
        assertEquals("", call());
        settings.set(CallKey.REDIAL, false);
        chat(CallPatterns.BAD_SIGNAL.examples().getFirst());
        assertEquals("", call());
    }

    @Test void forgeItemsShareOneAlertThatNamesFred() {
        tab("Forges:", " 1) Refined Diamond: Ready!", " 2) Refined Diamond: Ready!", " 3) Titanium Drill: Ready!");
        assertEquals(1, said("title 2x Refined Diamond, Titanium Drill ready"));
        assertEquals("forge", values.get(Forge.WARP).orElseThrow());
        phone("Fred");
        assertEquals("fred", call());
        tab("Forges:", " 1) Refined Mithril: Ready!");
        assertEquals(1, said("title Refined Mithril ready · /call fred"));
        settings.set(Forge.GO, "warp");
        tab("Forges:", " 1) Refined Titanium: Ready!");
        assertEquals(1, said("title Refined Titanium ready · /warp forge"));
        tab("Forges:", " 1) EMPTY", " 2) EMPTY", " 3) EMPTY");
        assertTrue(values.get(Forge.WARP).isEmpty());
        assertEquals("", call());
    }

    @Test void atTheForgeNoCommandIsNamed() {
        settings.set(Forge.GO, "warp");
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("12/16/26 m1A"), GameText.of("⏣ The Forge"))));
        tab("Forges:", " 1) Refined Diamond: Ready!");
        assertEquals(1, said("title Refined Diamond ready"));
        assertTrue(values.get(Forge.WARP).isEmpty());
    }

    @Test void theForgeWaitsForTheEndOfADungeon() {
        tab("Forges:", " 1) Refined Diamond: 1m 30s");
        game.warp("m1", "dungeon", "Apple", ONE);
        wait(100);
        assertEquals(1L, values.get(Forge.READY).orElseThrow());
        assertEquals(0, said("title Refined Diamond ready"));
        assertTrue(values.get(Forge.WARP).isEmpty(), "the key must not end the run");
        game.warp("hub1", "hub", "Apple", ONE);
        wait(20);
        assertEquals(1, said("title Refined Diamond ready"));
        game.warp("hub2", "hub", "Apple", ONE);
        wait(20);
        assertEquals(1, said("title Refined Diamond ready"));
    }

    @Test void theWarpKeyDoesNotLeaveAMineshaft() {
        settings.set(Forge.GO, "warp");
        tab("Forges:", " 1) Refined Diamond: 1m 30s");
        game.warp("shaft", "mineshaft", "Apple", ONE);
        wait(100);
        assertEquals(1, said("title Refined Diamond ready"), "no command that would end the visit");
        assertTrue(values.get(Forge.WARP).isEmpty(), "there is no way back into a mineshaft");
        game.warp("mini2", "mining_3", "Apple", ONE);
        wait(20);
        assertEquals("forge", values.get(Forge.WARP).orElseThrow());
    }

    @Test void theCallKeyNeedsNoCommissionTracker() {
        settings.set(Setting.toggle("mining.commissions.enabled", true), false);
        game.kernel().features().refresh();
        phone("Queen Mismyla");
        finish();
        assertEquals("mismyla", call());
        tab("Commissions:", " Mithril Miner: 0%");
        assertEquals("", call());
    }

    @Test void oneReminderIfThePlayerAsksForIt() {
        String again = "title Still in the Forge: Refined Diamond";
        tab("Forges:", " 1) Refined Diamond: Ready!");
        wait(4000);
        assertEquals(0, said(again), "off by default");
        settings.set(Forge.REMIND, 30L);
        wait(1);
        assertEquals(1, said(again));
        game.warp("hub1", "hub", "Apple", ONE);
        wait(4000);
        assertEquals(1, said(again));
    }

    @Test void aLateAlertIsNotFollowedByTheReminder() {
        settings.set(Forge.REMIND, 30L);
        tab("Forges:", " 1) Refined Diamond: 1m 30s");
        game.warp("m1", "dungeon", "Apple", ONE);
        wait(3600);
        game.warp("hub1", "hub", "Apple", ONE);
        wait(20);
        wait(20);
        assertEquals(1, said("title Refined Diamond ready"));
        assertEquals(0, said("title Still in the Forge: Refined Diamond"));
        wait(1800);
        assertEquals(1, said("title Still in the Forge: Refined Diamond"));
    }

    @Test void longListsAreCut() {
        assertEquals("A", Forge.items(List.of("A")));
        assertEquals("2x A, B +3 more", Forge.items(List.of("A", "B", "A", "C", "C", "D")));
    }

    @Test void fourCommissionsADayUntilMidnightAtHypixel() {
        var full = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("mining.daily_commissions_full"), full::add);
        complete("CITRINE GEMSTONE COLLECTOR");
        assertEquals(1L, values.get(DailyCommissions.COUNT).orElseThrow());
        assertEquals(Optional.of(true), values.get(DailyCommissions.PARTIAL), "there may have been some before the mod");
        assertEquals(8 * 3600L, values.get(DailyCommissions.RESET).orElseThrow());
        game.warp("ch1", "crystal_hollows", "Apple", ONE);
        complete("2X MITHRIL POWDER COLLECTOR");
        complete("RAMPART'S QUARRY TITANIUM");
        assertEquals(1L, values.get(DailyCommissions.LEFT).orElseThrow());
        assertTrue(full.isEmpty());
        complete("GOBLIN SLAYER");
        complete("GOBLIN SLAYER");
        assertEquals(1, full.size());
        assertEquals(0L, values.get(DailyCommissions.LEFT).orElseThrow());
        game.warp("mini3", "mining_3", "Pear", TWO);
        assertEquals(0L, values.get(DailyCommissions.COUNT).orElseThrow());
        game.warp("mini4", "mining_3", "Apple", ONE);
        assertEquals(4L, values.get(DailyCommissions.COUNT).orElseThrow());
        wait(8 * 3600);
        assertEquals(4L, values.get(DailyCommissions.LEFT).orElseThrow());
        assertEquals(Optional.of(false), values.get(DailyCommissions.PARTIAL));
    }

    @Test void aPlayerWhoTypesTheLineCountsNothing() {
        chat("[MVP+] Sample: GOBLIN SLAYER Commission Complete! Visit the King to claim your rewards!");
        chat("Party > Sample: GOBLIN SLAYER Commission Complete! Visit the King to claim your rewards!");
        assertEquals(0L, values.get(DailyCommissions.COUNT).orElseThrow());
    }

    @Test void aDayWithoutCommissionsIsStillCountedWhole() {
        assertEquals(Optional.of(true), values.get(DailyCommissions.PARTIAL));
        wait(24 * 3600);
        game.warp("mini2", "mining_3", "Apple", ONE);
        assertEquals(Optional.of(false), values.get(DailyCommissions.PARTIAL));
    }

    @Test void theCardShowsTheBonusBesideCommissionsOnly() {
        tab("Commissions:", " Goblin Slayer: 40%");
        assertFalse(card().contains("Daily bonus"), "a day joined halfway says nothing before the first one");
        complete("GOBLIN SLAYER");
        assertTrue(card().contains("Daily bonus at least 1/4 · resets in 8h"), card());
        for (int i = 0; i < 3; i++) complete("GOBLIN SLAYER");
        assertFalse(card().contains("Daily bonus"), "used up");
        wait(8 * 3600);
        assertTrue(card().contains("Daily bonus 0/4 · resets in 1d"), card());
    }

    private String card() { return MiningTest.plain(MiningHud.content(values)); }

    @Test void damagedDaysAreIgnored() {
        assertTrue(BonusDay.restore("").isEmpty());
        assertTrue(BonusDay.restore("2026-12-16|x|true").isEmpty());
        assertTrue(BonusDay.restore("2026-12-16|-1|true").isEmpty());
        assertTrue(BonusDay.restore("2026-99-16|1|true").isEmpty());
        assertEquals("2026-12-16|2|false", BonusDay.restore("2026-12-16|2|false").orElseThrow().save());
    }

    private static SlotItem book(int slot, String... lore) {
        return new SlotItem(slot, "minecraft:writable_book", null, 1, GameText.of("Commission #" + slot),
                Arrays.stream(lore).map(GameText::of).toList());
    }

    private String mark(int slot) {
        var menu = game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
        return game.services().slotOverlays().menuSlotDecoration(menu.item(slot).orElseThrow(), menu)
                .map(d -> d.outline().isPresent() ? "claim" : d.text().orElse("")).orElse("");
    }

    @Test void theMenuShowsWhatToClaim() {
        var items = new SlotItem[] {
                book(11, "Goblin Slayer", "", "COMPLETED", "", "Click to claim rewards!"),
                book(12, "Mithril Miner", "", "0%"),
                book(13, "Titanium Miner", "Gain +15% powder", "", "64.5%", ""),
                book(14, "Raffle", "Gain +15% more powder"),
                head(15, "Commission Milestones", "40%")};
        menu("Commissions", items);
        assertEquals(List.of("claim", "0%", "64%", "", ""),
                List.of(mark(11), mark(12), mark(13), mark(14), mark(15)));
        game.accept(new Facts.MenuClosed(1));
        menu("Your Commissions Log", items);
        assertEquals("", mark(11));
    }
}
