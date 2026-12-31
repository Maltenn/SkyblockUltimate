package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Symbols;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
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

class BitsStatusTest {
    private static final String EAT = "You consumed a Booster Cookie! +4d";
    @TempDir Path folder;
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private Values values;
    private int window;
    private final List<String> lines = new ArrayList<>();
    private final List<Map<String, Object>> earned = new ArrayList<>();
    private final List<String> events = new ArrayList<>();
    private final List<Map<String, Object>> gains = new ArrayList<>();

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new)).showNotices();
        values = game.session().values();
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        values.observe(ValueKey.of("sbu.alert.line", String.class), line -> line.ifPresent(lines::add));
        game.services().triggers().listenAll((id, fields) -> {
            if (id.value().startsWith("bits.")) events.add(id.value());
            if (id.equals(Id.of("bits.gained"))) earned.add(fields);
            if (id.equals(Id.of("bits.pool_gained"))) gains.add(fields);
        });
        profile("Apple", 1);
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void chat(String text) {
        game.accept(new Facts.Chat(GameText.of(text), false));
    }

    private void profile(String name, int id) {
        chat("You are playing on profile: " + name);
        chat("Profile ID: 00000000-0000-0000-0000-00000000000" + id);
    }

    private void sidebar(long amount) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("Bits: " + amount))));
    }

    private SlotItem button(int slot, String name, String... lines) {
        return new SlotItem(slot, "minecraft:diamond", null, 1, GameText.of(name),
                List.of(lines).stream().map(GameText::of).toList());
    }

    private void menu(String title, SlotItem... items) {
        game.accept(new Facts.MenuOpened(++window, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(window, List.of(items)));
    }

    private void pool(long amount) {
        menu("SkyBlock Menu", button(1, "Booster Cookie", "Bits Available: " + amount, "Duration: 4d"));
    }

    private void cookie(String state) {
        game.accept(new Facts.TabList(GameText.of(""), GameText.of("Cookie Buff\n" + state), List.of(GameText.of("Info"))));
        game.ticks(21);
    }

    private long count() {
        return values.get(BitsStatus.AVAILABLE).orElseThrow();
    }

    private long fired(String name) {
        return events.stream().filter(("bits." + name)::equals).count();
    }

    private void row(String text, Tone tone) {
        assertEquals(Ui.itemRow(Symbols.of("Bits").orElseThrow(), "Bits left to earn", text, tone), BitsStatus.left(values));
    }

    @Test
    void gainReportsRemainingPoolAndSession() {
        pool(4850);
        sidebar(100);
        assertTrue(lines.isEmpty());
        assertTrue(earned.isEmpty());
        assertTrue(values.get(BitsStatus.LAST_GAIN).isEmpty());
        sidebar(350);
        assertEquals(List.of("+250 Bits · ~4.6k left to earn"), lines);
        assertEquals(List.of(Map.of("amount", 250L, "available", 4600L)), earned);
        assertEquals(250L, values.get(BitsStatus.LAST_GAIN).orElseThrow());
        assertEquals(250L, values.get(BitsStatus.EARNED_SESSION).orElseThrow());
        assertTrue(game.alerts().isEmpty());
    }

    @Test
    void smallGainsAccumulateAcrossSpendingEvenWithoutBuffData() {
        sidebar(10000);
        sidebar(10040);
        sidebar(500);
        sidebar(540);
        assertTrue(lines.isEmpty());
        sidebar(580);
        assertEquals(List.of("+120 Bits"), lines);
        assertEquals(List.of(Map.of("amount", 40L), Map.of("amount", 40L), Map.of("amount", 40L)), earned);
        assertTrue(values.get(BitsStatus.EARNED_SESSION).isEmpty());
    }

    @Test
    void onlyTheBalanceCountsAndLargeJumpsRebase() {
        game.kernel().settings().set(BitsStatus.GAIN_MIN, 0L);
        sidebar(499);
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("Bits: 500 (+25)"))));
        sidebar(5500);
        sidebar(10501);
        sidebar(10503);
        assertEquals(List.of("+1 Bits", "+5000 Bits", "+2 Bits"), lines);
        assertEquals(3, fired("gained"));
    }

    @Test
    void unknownBuffLeavesExactPoolAloneAndExpiredBuffIsSilent() {
        menu("Community Shop", button(1, "Bits", "Bits Available: 800"));
        sidebar(0);
        sidebar(200);
        cookie("Not active!");
        sidebar(400);
        assertEquals(List.of("+200 Bits · 800 left to earn"), lines);
        assertEquals(1, fired("gained"));
        assertEquals(800, count());
    }

    @Test
    void emptyNoticeReplacesLineAndClearsPending() {
        pool(120);
        sidebar(0);
        sidebar(60);
        sidebar(120);
        assertTrue(game.alerts().contains("title No Bits left to earn"));
        assertTrue(lines.isEmpty());
        pool(1000);
        sidebar(180);
        assertTrue(lines.isEmpty());
        assertEquals(3, fired("gained"));
    }

    @Test
    void disabledLineStillFiresWithoutSavingGains() {
        game.kernel().settings().set(BitsStatus.GAIN_LINE, false);
        sidebar(0);
        sidebar(250);
        game.kernel().settings().set(BitsStatus.GAIN_LINE, true);
        sidebar(300);
        assertTrue(lines.isEmpty());
        assertEquals(2, fired("gained"));
    }

    @Test
    void warpKeepsSumButRebasesBothUnchangedAndHigherBalances() {
        sidebar(100);
        sidebar(160);
        game.warp("mini2", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        sidebar(160);
        game.warp("mini3", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        sidebar(410);
        assertTrue(lines.isEmpty());
        assertEquals(1, fired("gained"));
        assertTrue(values.get(BitsStatus.LAST_GAIN).isEmpty());
        sidebar(470);
        assertEquals(List.of("+120 Bits"), lines);
        assertEquals(2, fired("gained"));
    }

    @Test
    void switchingProfileAndDisablingEachForgetPendingGains() {
        sidebar(0);
        sidebar(60);
        profile("Banana", 2);
        sidebar(500);
        sidebar(560);
        assertTrue(lines.isEmpty());
        var enabled = Setting.toggle("everyday.bits.enabled", true);
        game.kernel().settings().set(enabled, false);
        game.kernel().features().refresh();
        assertTrue(values.get(BitsStatus.LAST_GAIN).isEmpty());
        game.kernel().settings().set(enabled, true);
        game.kernel().features().refresh();
        sidebar(560);
        sidebar(620);
        assertTrue(lines.isEmpty());
        sidebar(660);
        assertEquals(List.of("+100 Bits"), lines);
    }

    @Test
    void patternsAndMenus() {
        for (var pattern : BitsPatterns.ALL) {
            for (String line : pattern.examples()) assertTrue(pattern.compiled().matcher(line).matches());
        }
        assertEquals(Element.EMPTY, BitsStatus.content(values));
        menu("SkyBlock Menu", button(1, "Booster Cookie", "Bits Available: 19,176", "Duration: 140d 8h 35m 36s"));
        assertEquals(19176, count());
        assertTrue(values.get(BitsStatus.EARNING).orElseThrow());
        menu("Community Shop", button(1, "Bits", "Bits Available: 20,000", "Bits Purse: 283,149"),
                button(2, "Fame Rank", "Your rank: Attaché"));
        assertEquals(20000, count());
        assertEquals("Attaché", values.get(BitsStatus.RANK).orElseThrow());
        assertEquals(9120, values.get(BitsStatus.PER_COOKIE).orElseThrow());
        assertEquals(List.of(Map.of("source", "menu", "amount", 824L)), gains);
        menu("Booster Cookie", button(2, "Bits", "Bits Available: 12,000"), button(3, "Fame Rank", "Fame Rank: Citizen"));
        assertEquals(12000, count());
        assertEquals("Citizen", values.get(BitsStatus.RANK).orElseThrow());
        assertTrue(values.get(BitsStatus.EXACT).orElseThrow());
        // Live recording 2026-12-14: the menu's own number is 20 % above the table for this rank.
        menu("Booster Cookie", button(11, "Bits", "Bits Purse: 16,278", "", "Bits Available: 12,000/995,328",
                "Eligible to farm while you have", "the cookie buff.", "", "Bits Multiplier: 2.592x",
                "Per Cookie: +12,442 bits available"),
                button(15, "Fame Rank", "Your rank: Councilor", "Bits Multiplier: 2.592x"));
        assertEquals(12000, count());
        assertEquals(12442, values.get(BitsStatus.PER_COOKIE).orElseThrow());
        menu("Booster Cookie", button(2, "Bits", "Bits Available: 12,000"), button(3, "Fame Rank", "Fame Rank: Citizen"));
        assertEquals(5760, values.get(BitsStatus.PER_COOKIE).orElseThrow());
        menu("Unknown", button(1, "Other"));
        assertEquals(12000, count());
        assertEquals(0, fired("empty"));
        menu("SkyBlock Menu", button(1, "Other"));
        assertEquals(12000, count(), "the place of the cookie is still empty");
        menu("SkyBlock Menu", button(1, "Other"), button(51, ""));
        assertEquals(0, count());
        assertEquals(false, values.get(BitsStatus.EARNING).orElseThrow());
    }

    @Test
    void sidebarUsesBuffAndFiltersSpendingAndResyncs() {
        menu("Community Shop", button(1, "Bits", "Bits Available: 5,000"));
        sidebar(500);
        sidebar(700);
        assertEquals(5000, count());
        cookie("4 days");
        sidebar(600);
        sidebar(5601);
        assertEquals(5000, count());
        sidebar(5801);
        row("~4.8k", Tone.NEUTRAL);
        pool(4800);
        row("4.8k", Tone.NEUTRAL);
        assertEquals(200, game.services().trackers().tracker(Id.of("everyday.bits")).total("earned"));
    }

    @Test
    void cookieAndFameAndCalibration() {
        pool(1000);
        chat(EAT);
        assertEquals(5800, count());
        sidebar(50);
        sidebar(150);
        pool(6200);
        assertEquals(5300, values.get(BitsStatus.PER_COOKIE).orElseThrow());
        chat(EAT);
        assertEquals(11500, count());
        pool(25000);
        assertEquals(5300, values.get(BitsStatus.PER_COOKIE).orElseThrow());
        chat("  FAME RANK UP Settler");
        chat("You gained 17,664 Bits Available compounded from all your previously eaten cookies!");
        assertEquals(42664, count());
        assertEquals(5280, values.get(BitsStatus.PER_COOKIE).orElseThrow());
        assertEquals(false, values.get(BitsStatus.EXACT).orElseThrow());
        assertTrue(gains.contains(Map.of("amount", 17664L, "source", "fame_rank")));
        assertTrue(gains.contains(Map.of("amount", 5300L, "source", "cookie")));
    }

    @Test
    void onlineRateExpiresAndDrainIsOnce() {
        pool(2600);
        sidebar(0);
        sidebar(100);
        assertTrue(values.get(BitsStatus.RATE).isEmpty());
        assertTrue(values.get(BitsStatus.HOURS).isEmpty());
        now = now.plusSeconds(1800);
        sidebar(200);
        assertEquals(200.0, values.get(BitsStatus.RATE).orElseThrow());
        assertEquals(12.0, values.get(BitsStatus.HOURS).orElseThrow());
        row("~2.4k · 12h of play", Tone.NEUTRAL);
        now = now.plusSeconds(3600);
        sidebar(700);
        now = now.plusSeconds(1800);
        sidebar(900);
        assertEquals(300.0, values.get(BitsStatus.RATE).orElseThrow());
        assertEquals(1, fired("drain_before_cookie"));
        now = now.plusSeconds(10801);
        game.ticks(20);
        assertTrue(values.get(BitsStatus.HOURS).isEmpty());
    }

    private void buff(String duration) {
        menu("SkyBlock Menu", button(1, "Booster Cookie", "Bits Available: 9000", "Duration: " + duration));
        game.ticks(20);
    }

    private List<String> endings() {
        return game.alerts().stream().filter(a -> a.contains("Booster Cookie ends")).toList();
    }

    @Test
    void theCookieEndsADayAndAnHourAhead() {
        game.prices().bazaar("BOOSTER_COOKIE", 9_200_000, 9_000_000);
        buff("2d 1h");
        assertEquals(List.of(), endings());
        now = now.plusSeconds(26 * 3600);
        game.ticks(20);
        assertEquals(List.of("title Booster Cookie ends in 23h · a new one costs 9.2M"), endings());
        // A warp reads the time again, an hour higher.
        game.warp("mini2", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        buff("1d 0h 30m");
        now = now.plusSeconds(1800);
        game.ticks(40);
        assertEquals(1, endings().size());
        // Never in a run: it waits for the way out.
        now = now.plusSeconds(23 * 3600 + 600);
        game.accept(new Facts.Location("m1", "SKYBLOCK", null, "dungeon", null));
        game.ticks(40);
        assertEquals(1, endings().size());
        game.accept(new Facts.Location("mini3", "SKYBLOCK", null, "hub", null));
        profile("Apple", 1);
        game.ticks(40);
        assertEquals("title Booster Cookie ends in 50m · a new one costs 9.2M", endings().getLast());
        assertEquals(2, endings().size());
        assertEquals(2, fired("cookie_ending"));
        // The next Cookie is told again.
        chat(EAT);
        game.ticks(20);
        buff("20h");
        assertEquals(3, endings().size());
    }

    @Test
    void theEndingCanBeSwitchedOff() {
        game.kernel().settings().set(BitsStatus.COOKIE_ENDING, false);
        buff("20h");
        assertEquals(List.of(), endings());
    }

    @Test
    void lowAndEmptyRearmSeparately() {
        pool(5000);
        pool(500);
        row("500", Tone.WARNING);
        pool(750);
        pool(300);
        assertEquals(1, fired("low"));
        pool(751);
        pool(100);
        assertEquals(2, fired("low"));
        sidebar(300);
        sidebar(501);
        row("0", Tone.NEUTRAL);
        assertEquals(1, fired("empty"));
        pool(0);
        game.ticks(60);
        assertEquals(1, fired("empty"));
        assertEquals(7, game.alerts().size());
        assertTrue(game.alerts().getLast().endsWith("No Bits left to earn [Bazaar]"), game.alerts().getLast());
        now = now.plusSeconds(2);
        var sent = new ArrayList<String>();
        game.services().helpOffers().press(sent::add);
        assertEquals(List.of("bz Booster Cookie"), sent);
        pool(50);
        pool(0);
        assertEquals(2, fired("empty"));
    }

    /** Live recordings of 2026-12-14 and -17: every session began with "No Bits left to earn". */
    @Test
    void theFirstReadingOfAProfileIsNotNews() {
        var recorded = button(51, "Booster Cookie", "Obtain the Cookie Buff from Booster",
                "Cookies in the hub's Community Shop.", "", "Duration: 12d 10h 7m 20s", "Bits Available: 0", "",
                "Also accessible via /boostercookie", "", "Click to view!");
        game.menuInTwoParts(1, "SkyBlock Menu", List.of(button(13, "Your Skills"), recorded));
        game.ticks(60);
        assertEquals(0, count());
        assertEquals(List.of(), events);
        assertTrue(game.alerts().isEmpty());
        // A clicked icon is gone until the server puts it back.
        pool(800);
        menu("SkyBlock Menu", button(13, "Your Skills"));
        assertEquals(800, count());
        assertTrue(game.alerts().isEmpty());
        pool(0);
        assertEquals(1, fired("empty"));
    }

    @Test
    void aStoredEmptyPoolStaysQuietAfterAWorldChange() {
        pool(300);
        pool(0);
        assertEquals(1, fired("empty"));
        int before = game.alerts().size();
        game.services().flush();
        healthy();
        // A new session, as after an island change: the pool is read back, nothing new happened.
        start();
        game.ticks(60);
        assertEquals(0, count());
        assertEquals(1, fired("empty"));
        assertTrue(before > 0 && game.alerts().isEmpty());
        pool(40);
        pool(0);
        assertEquals(2, fired("empty"));
    }

    @Test
    void waitingOncePerProfileAndExpiry() {
        menu("SkyBlock Menu", button(1, "Booster Cookie", "Bits Available: 12,000", "Status: Not active!"));
        row("12k · no Cookie active", Tone.WARNING);
        pool(12000);
        now = now.plusSeconds(4 * 86400);
        game.ticks(20);
        profile("Banana", 2);
        menu("SkyBlock Menu", button(1, "Booster Cookie", "Bits Available: 2,000", "Status: Not active!"));
        profile("Apple", 1);
        assertEquals(2, fired("waiting_no_cookie"));
        row("~12k · no Cookie active", Tone.WARNING);
    }

    @Test
    void cookieMenuReadsBuffStateFromTheCookieStack() {
        // SkyHanni BitsApi: in the Booster Cookie menu the "no buff" lines are on the Booster Cookie stack.
        menu("Booster Cookie", button(1, "Bits", "Bits Available: 12,000"),
                button(2, "Booster Cookie", "You do not currently have a", "Booster Cookie active!"));
        row("12k · no Cookie active", Tone.WARNING);
    }

    @Test
    void switchingAndRestartRestoreProfileAndResetBaseline() {
        pool(1000);
        chat(EAT);
        pool(6400);
        sidebar(100);
        profile("Banana", 2);
        assertTrue(values.get(BitsStatus.AVAILABLE).isEmpty());
        pool(3333);
        sidebar(150);
        assertEquals(3333, count());
        profile("Apple", 1);
        sidebar(200);
        assertEquals(6400, count());
        game.services().flush();
        healthy();
        start();
        assertEquals(6400, count());
        assertEquals(5400, values.get(BitsStatus.PER_COOKIE).orElseThrow());
        profile("Banana", 2);
        assertEquals(3333, count());
    }

    @Test
    void delayedProfileIdBuffersMenuWithoutWritingPreviousTracker() {
        pool(4200);
        var tracker = game.services().trackers().tracker(Id.of("everyday.bits"));
        chat("You are playing on profile: Banana");
        pool(2100);
        assertEquals(4200, tracker.total("available"));
        chat("Profile ID: 00000000-0000-0000-0000-000000000002");
        assertEquals(2100, tracker.total("available"));
        assertTrue(values.get(BitsStatus.EXACT).orElseThrow());
        profile("Apple", 1);
        assertEquals(4200, count());
    }

    @Test
    void switchesMuteLocalAlertsAndKeepTriggers() {
        var settings = game.kernel().settings();
        settings.set(BitsStatus.WARN, 0L);
        settings.set(BitsStatus.EMPTY_ALERT, false);
        settings.set(BitsStatus.DRAIN_ALERT, false);
        settings.set(BitsStatus.NO_COOKIE_ALERT, false);
        pool(300);
        sidebar(100);
        sidebar(150);
        now = now.plusSeconds(600);
        sidebar(200);
        pool(0);
        menu("SkyBlock Menu", button(1, "Booster Cookie", "Bits Available: 100", "Status: Not active!"));
        assertEquals(1, fired("empty"));
        assertEquals(1, fired("drain_before_cookie"));
        assertEquals(1, fired("waiting_no_cookie"));
        assertEquals(0, fired("low"));
        assertTrue(game.alerts().isEmpty());
    }

    @Test
    void stackTooltipAndSetting() {
        pool(1000);
        for (String lore : List.of("", "Amount: 3x", "Booster Cookie x3")) {
            var cookie = ItemReader.read(Map.of("id", "BOOSTER_COOKIE"), "Cookie", List.of(lore),
                    lore.isEmpty() ? 3 : 1).orElseThrow();
            assertEquals("+14,400 Bits Available (1,000 to 15,400 left to earn), 12 more days of Cookie Buff",
                    game.services().tooltips().lines(cookie).getFirst().text());
        }
        game.kernel().settings().set(BitsStatus.TOOLTIP, false);
        assertTrue(game.services().tooltips().lines(ItemReader.read(Map.of("id", "BOOSTER_COOKIE"),
                "Cookie", List.of(), 3).orElseThrow()).isEmpty());
    }

    private static List<String> shop(ReplayHarness game, String id, String name, int count, String price) {
        var item = ItemReader.read(Map.of("id", id), name, List.of("Cost", price, "", "Click to trade!"), count).orElseThrow();
        return game.services().tooltips().lines(item).stream().map(line -> line.text()).toList();
    }

    @Test
    void coinsPerBitInTheShop() {
        game.prices().bazaar("GOD_POTION_2", 0, 3_000_000);
        assertEquals(List.of("Coins per Bit: 2k"), shop(game, "GOD_POTION_2", "God Potion", 1, "1,500 Bits"));
        // The Bits shop sells Inferno Fuel Blocks one at a time for 75 Bits and as a stack of 64 for 3,600.
        // 64 for 45,000 each are 2.88M, less the Bazaar's 1.25%.
        game.prices().bazaar("INFERNO_FUEL_BLOCK", 0, 45_000);
        assertEquals(List.of("Coins per Bit: 790"), shop(game, "INFERNO_FUEL_BLOCK", "Inferno Fuel Block", 64, "3,600 Bits"));
        assertEquals(List.of(), shop(game, "INFERNO_FUEL_BLOCK", "Inferno Fuel Block", 64, "3,600 Coins"));
        game.prices().valuation(io.github.maltenn.skyblockultimate.api.price.Valuation.NPC);
        assertEquals(List.of(), shop(game, "GOD_POTION_2", "God Potion", 1, "1,500 Bits"));
        game.prices().valuation(io.github.maltenn.skyblockultimate.api.price.Valuation.MARKET);
        game.kernel().settings().set(BitsStatus.SHOP_VALUE, false);
        assertEquals(List.of(), shop(game, "GOD_POTION_2", "God Potion", 1, "1,500 Bits"));
    }

    /** The Cookie's time, what is left to earn and the Bits on hand, each as soon as it is known. */
    @Test
    void oneCardForAllOfIt() {
        cookie("3 days, 4 hours");
        var time = Ui.itemRow("BOOSTER_COOKIE|minecraft:cookie", "Booster Cookie", "3d 4h left", Tone.NEUTRAL);
        assertEquals(Ui.card(Element.EMPTY, List.of(time, Element.EMPTY,
                Ui.symbolRow("Bits", "Not read yet", Tone.NEUTRAL))), BitsStatus.content(values));
        sidebar(12_500);
        pool(4800);
        assertEquals(Ui.card(Element.EMPTY, List.of(time, Ui.itemRow(Symbols.of("Bits").orElseThrow(), "Bits left to earn", "4.8k", Tone.NEUTRAL),
                Ui.symbolRow("Bits", "12.5k", Tone.NEUTRAL))), BitsStatus.content(values));
        cookie("Not active!");
        assertTrue(BitsStatus.content(values).toString().contains("Off"));
    }

    /** The sidebar shows the Bits before the chat names the profile. */
    @Test
    void firstGainAfterAWarpCountsWhenTheProfileIsNamedLate() {
        pool(4850);
        game.services().flush();
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "hub", null));
        sidebar(100);
        profile("Apple", 1);
        sidebar(350);
        assertEquals(List.of("+250 Bits · ~4.6k left to earn"), lines);
        assertEquals(4600, count());
    }
}
