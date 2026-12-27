package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.EventPriority;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.Recording;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.io.IOException;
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

class BankInterestTest {
    private static final Path LIVE = Path.of("../../testkit/src/test/resources/recordings/live/2026-12-14-menus.jsonl.gz");
    /** 2026-12-17 19:55 UTC: the tab list of that day counted down to it. */
    private static final Instant PAYOUT = Instant.parse("2026-12-17T19:55:00Z");

    @TempDir Path folder;
    private Instant now = PAYOUT.minusSeconds(5 * 3600);
    private ReplayHarness game;
    private Values values;
    private String cookie = "1 day";

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.session().values();
        warp("mini1", "hub");
    }

    @AfterEach
    void healthy() { assertEquals(List.of(), game.errors()); }

    private void warp(String server, String mode) { warp(server, mode, 1); }

    private void warp(String server, String mode, int profile) {
        game.warp(server, mode, profile == 1 ? "Apple" : "Banana", "00000000-0000-0000-0000-00000000000" + profile);
        tabList(profile == 1 ? entries : List.of("Info"));
    }

    private void purse(String coins) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("Purse: " + coins))));
    }

    private void tab(String bank) {
        tabList(List.of("Info", "Profile: Apple", " Bank: " + bank));
    }

    private List<String> entries = List.of("Info");

    /** The buff stands below the player list, on every island. */
    private void tabList(List<String> entries) {
        this.entries = entries;
        game.accept(new Facts.TabList(GameText.of(""), GameText.of(cookie.isEmpty() ? "" : "Cookie Buff\n" + cookie),
                entries.stream().map(GameText::of).toList()));
    }

    private void cookie(String state) {
        cookie = state;
        tabList(entries);
        game.ticks(21);
    }

    private void before(long minutes) { now = PAYOUT.minusSeconds(minutes * 60); }

    private void settle() { game.ticks(140); }

    private List<String> lines() {
        return game.said().stream().filter(s -> s.startsWith("everyday.bank_interest ")).map(s -> s.substring(s.indexOf(": ") + 2)).toList();
    }

    private static SlotItem button(int slot, String id, String name, String... lore) {
        return new SlotItem(slot, "minecraft:paper", id, 1, GameText.of(name), Arrays.stream(lore).map(GameText::of).toList());
    }

    private int container = 1;

    private void open(String title, SlotItem... items) {
        game.accept(new Facts.MenuOpened(++container, GameText.of(title), 36));
        game.accept(new Facts.MenuContents(container, List.of(items)));
    }

    private void soloBank(String balance, String projected) {
        open("Personal Bank Account", button(11, null, "Deposit Coins", "Current balance: " + balance, "",
                "You will earn 2% interest every season", "for your first 10 million banked coins.", "",
                "Until interest: 14 Hours", "", "Click to make a deposit!"),
                button(32, null, "Information", "Balance limit: 50 Million", "", "Projected: " + projected + " coins", "",
                        " First 10M coins yields 2% interest.", " From 10M to 15M coins yields 1% interest.", "",
                        " Max interest: 250,000", "  (With 15,000,000 balance)"));
    }

    /** Both accounts, their projections and the upgrades, as Hypixel sent them. */
    @Test
    void theRecordedBankAddsUpToTheCoin() throws IOException {
        List<Menu> menus = new ArrayList<>();
        var live = ReplayHarness.withServices(folder.resolve("live"), () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        live.kernel().events().subscribe(Id.of("test"), MenuChanged.class, EventPriority.NORMAL, e -> e.menu().filter(m -> m.type().startsWith("bank")
                && !m.items().isEmpty()).ifPresent(menus::add));
        live.warp("mini1", "hub", "Blueberry", "00000000-0000-0000-0000-000000000000");
        live.play(Recording.read(LIVE));
        live.ticks(140);
        assertEquals(List.of(), live.errors());
        for (String title : List.of("Co-op Bank Account", "Personal Bank Account")) {
            boolean own = title.startsWith("Personal");
            Menu menu = menus.stream().filter(m -> m.title().equals(title)).findFirst().orElseThrow();
            BankRules rules = BankPatterns.rules(menu.item("Information").orElseThrow());
            assertEquals(1.4, rules.bonus(), 1e-9);
            assertEquals(6, rules.brackets().size());
            assertEquals(5.16e9, rules.lastEnd(1), 1);
            assertEquals(own ? 1.2e9 : 6e9, BankPatterns.limit(menu.item("Information").orElseThrow()), 1);
            double scale = own ? 0.2 : 1;
            assertEquals(own ? 141_582.9 : 817_534.9, rules.interest(own ? 43_306_443.1 : 999_534_844.1, scale), 0.06);
            // The payout before: the balance of that moment, without the interest itself.
            if (!own) assertEquals(817_420.4, rules.interest(999_534_844.1 - 817_420.4, 1), 0.06);
            // Two days earlier 86,317,655 coins came into the empty account, and the next payout was 147,604.
            else assertEquals(147_604, rules.interest(86_317_655, 0.2), 1);
        }
        Menu upgrades = menus.stream().filter(m -> m.type().equals("bank_upgrades")).findFirst().orElseThrow();
        var accounts = upgrades.items().stream().map(BankPatterns::rules).filter(r -> r != null).toList();
        assertEquals(List.of(350_000L, 420_000L, 490_000L, 546_000L, 700_000L, 1_400_000L, 2_100_000L),
                accounts.stream().map(r -> Math.round(r.interest(r.lastEnd(1), 1))).toList());
        assertEquals(960_000, live.session().values().get(BankInterest.EXPECTED).orElseThrow(), 2_000);
    }

    @Test
    void payoutsFollowTheRecordedCountdowns() {
        assertEquals(37 * 60 + 37, BankInterest.left(Instant.parse("2026-12-17T19:17:23Z")));
        assertEquals(5 * 60 + 56, BankInterest.left(Instant.parse("2026-12-17T19:49:04Z")));
        assertEquals(15, BankInterest.left(Instant.parse("2026-12-14T14:51:05Z")) / 3600);
        assertEquals(31 * 3600, BankInterest.left(PAYOUT));
    }

    @Test
    void oneLineInTheLastHourAndTheCardAtTheEnd() {
        tab("0");
        purse("6,000,000");
        before(61);
        settle();
        assertEquals(List.of(), lines());
        before(58);
        settle();
        assertEquals(List.of("Interest in 58m · 6M adds at least 120k"), lines());
        assertFalse(values.get(BankInterest.SOON).orElseThrow());
        before(9);
        settle();
        assertTrue(values.get(BankInterest.SOON).orElseThrow());
        assertTrue(BankInterest.content(values).toString().contains("+120k for 6M"));
        warp("mini2", "hub");
        tab("0");
        purse("6,000,000");
        settle();
        assertEquals(1, lines().size());
        before(-31 * 60 + 50);
        settle();
        assertEquals(2, lines().size(), "the next payout is news again");
    }

    @Test
    void quietWhenADepositDoesNotHelp() {
        before(30);
        tab("1B / 43.6M");
        purse("90,000,000");
        settle();
        tab("...");
        settle();
        tab("0");
        purse("400,000");
        settle();
        assertEquals(List.of(), lines());
        assertTrue(values.get(BankInterest.DEPOSIT).isEmpty());
        warp("mini3", "dungeon");
        tab("0");
        purse("6,000,000");
        settle();
        assertEquals(List.of(), lines());
    }

    @Test
    void aBankNeverSeenGoesByThePurse() {
        before(30);
        purse("900,000");
        settle();
        assertEquals(List.of(), lines());
        purse("6,000,000");
        settle();
        assertEquals(List.of("Bank interest in 30m 0s · 6M in purse"), lines());
        warp("mini2", "hub");
        purse("6,000,000");
        settle();
        assertEquals(1, lines().size());
    }

    @Test
    void aCoopMemberHearsWhichAccount() {
        before(30);
        tab("20M / 1M");
        purse("5,000,000");
        settle();
        // Personal: 1M at 2%, 2M at 1%... the Starter rules end at 3M.
        assertEquals(List.of("Interest in 30m · 2M in your personal account adds at least 30k"), lines());
    }

    @Test
    void theBankMenuTeachesRulesAndGetsItsLines() {
        purse("6,000,000");
        settle();
        soloBank("8,000,000", "160,000");
        assertEquals(List.of("6M from your purse adds 80k a payout", "Next 2M earns 2%"), notes(11));
        soloBank("15,000,000", "250,000");
        assertEquals(List.of("More coins here earn nothing"), notes(11));
        game.accept(new Facts.MenuClosed(container));
        settle();
        assertEquals(250_000L, values.get(BankInterest.EXPECTED).orElseThrow());
        soloBank("8,000,000", "40,000");
        assertEquals(List.of(), notes(11), "another payout than ours: say nothing");
        game.accept(new Facts.MenuClosed(container));
        before(20);
        settle();
        assertEquals(List.of(), lines());
    }

    @Test
    void anOldBalanceFromTheMenuSaysNothing() {
        before(150);
        purse("6,000,000");
        settle();
        soloBank("0", "0");
        game.accept(new Facts.MenuClosed(container));
        settle();
        assertEquals(120_000L, values.get(BankInterest.GAIN).orElseThrow());
        before(50);
        settle();
        assertEquals(List.of(), lines());
        assertTrue(values.get(BankInterest.GAIN).isEmpty());
        assertTrue(values.get(BankInterest.EXPECTED).isEmpty());
        warp("mini2", "hub");
        purse("6,000,000");
        settle();
        assertEquals(List.of(), lines(), "a warp does not make it new");
        soloBank("0", "0");
        settle();
        assertEquals(List.of(), lines(), "already at the bank");
        game.accept(new Facts.MenuClosed(container));
        settle();
        assertEquals(List.of("Interest in 50m · 6M adds 120k"), lines());
    }

    @Test
    void aDepositMakesTheMenuBalanceUnknown() {
        before(30);
        purse("400,000");
        settle();
        soloBank("0", "0");
        open("Bank Deposit", button(11, null, "Your whole purse", "Bank deposit"));
        game.accept(new Facts.MenuClosed(container));
        purse("6,000,000");
        settle();
        assertEquals(List.of(), lines());
    }

    @Test
    void theTabListCountsAgainAfterALookIntoTheBank() {
        before(150);
        tab("0");
        purse("6,000,000");
        settle();
        soloBank("0", "0");
        open("Bank Deposit", button(11, null, "Your whole purse", "Bank deposit"));
        game.accept(new Facts.MenuClosed(container));
        before(30);
        settle();
        assertEquals(List.of("Interest in 30m · 6M adds 120k"), lines());
    }

    @Test
    void aBalanceFromBeforeThePayoutIsOld() {
        before(5);
        purse("400,000");
        settle();
        soloBank("8,000,000", "160,000");
        game.accept(new Facts.MenuClosed(container));
        settle();
        assertTrue(values.get(BankInterest.EXPECTED).isPresent());
        before(-5);
        settle();
        assertTrue(values.get(BankInterest.EXPECTED).isEmpty());
    }

    @Test
    void aTabListThatStopsShowingTheBankIsNoReading() {
        before(90);
        tab("0");
        purse("6,000,000");
        settle();
        assertTrue(values.get(BankInterest.GAIN).isPresent());
        game.accept(new Facts.TabList(GameText.of(""), GameText.of(""),
                List.of(GameText.of("Info"), GameText.of("Profile: Apple"), GameText.of(" SB Level: [5] 20/100 XP"))));
        before(30);
        settle();
        assertEquals(List.of(), lines());
    }

    @Test
    void aCoopNeedsBothAccountsForItsProjection() {
        before(30);
        purse("400,000");
        settle();
        open("Co-op Bank Account", button(11, null, "Deposit Coins", "Current balance: 8,000,000",
                "for your first 10 million banked coins."), button(32, null, "Information", "Balance limit: 50 Million",
                "Projected: 160,000 coins", " First 10M coins yields 2% interest.", " From 10M to 15M coins yields 1% interest."));
        game.accept(new Facts.MenuClosed(container));
        settle();
        assertTrue(values.get(BankInterest.EXPECTED).isEmpty(), "the personal account is not known");
        tab("8M / ...");
        settle();
        assertTrue(values.get(BankInterest.EXPECTED).isEmpty());
        tab("8M / 1M");
        settle();
        assertEquals(180_000L, values.get(BankInterest.EXPECTED).orElseThrow());
        tab("8M / ...");
        purse("2,000,000");
        settle();
        assertEquals(List.of("Interest in 30m · 2M in the co-op account adds 40k"), lines());
    }

    @Test
    void ironmanEarnsInterestAndStrandedHasNoBanker() {
        before(30);
        tab("0");
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("☀ Stranded"), GameText.of("Purse: 6,000,000"))));
        settle();
        assertEquals(List.of(), lines());
        warp("mini2", "hub", 2);
        tab("0");
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("♲ Ironman"), GameText.of("Purse: 6,000,000"))));
        settle();
        assertEquals(List.of("Interest in 30m · 6M adds at least 120k"), lines());
    }

    @Test
    void anUpgradeSaysWhenItHasPaidForItself() {
        purse("1,000");
        settle();
        soloBank("30,000,000", "250,000");
        String[] starter = {"Not upgraded", "", " First 10M coins yields 2% interest.",
                " From 10M to 15M coins yields 1% interest.", "", " Max interest: 250,000", "  (With 15,000,000 balance)",
                "", "This is your account!"};
        String[] gold = {"Bank Upgrade", "", " First 10M coins yields 2% interest.",
                " From 10M to 20M coins yields 1% interest.", "", " Max interest: 300,000", "  (With 20,000,000 balance)",
                "", "Cost", "5,000,000 Coins", "Enchanted Gold Block x1", "", "Not enough coins!"};
        open("Bank Account Upgrades", button(10, null, "Starter Account", starter), button(11, null, "Gold Account", gold));
        // 100 payouts of 31 hours.
        assertEquals(List.of("Adds 50k a payout at your balance", "Coins alone pay off in 129 days"), notes(11));
        assertEquals(List.of(), notes(10));
        soloBank("9,000,000", "180,000");
        open("Bank Account Upgrades", button(10, null, "Starter Account", starter), button(11, null, "Gold Account", gold));
        assertEquals(List.of("Adds no interest until you bank over 15M"), notes(11));
    }

    private List<String> notes(int slot) {
        Menu menu = game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
        return game.services().tooltips().menuLines(menu, menu.item(slot).orElseThrow()).stream()
                .filter(l -> !l.line().text().isBlank()).map(l -> l.line().text()).toList();
    }

    @Test
    void aBossFightComesFirst() {
        tab("0");
        purse("6,000,000");
        before(58);
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("Purse: 6,000,000"), GameText.of("Slay the boss!"))));
        settle();
        assertEquals(List.of(), lines());
        before(55);
        purse("6,000,000");
        settle();
        assertEquals(List.of("Interest in 55m · 6M adds at least 120k"), lines());
    }

    @Test
    void aDeathIsWorthALineOnlyWithoutProtection() {
        cookie("Not active!");
        tab("1B");
        purse("6,000,000");
        settle();
        assertEquals(List.of(), lines(), "the Hub is no place to die");
        assertEquals(600_000L, values.get(BankInterest.LOSS).orElseThrow());
        warp("mini2", "combat_3");
        purse("6,000,000");
        settle();
        assertEquals(List.of("A death costs up to 600k of your purse · the bank is safe"), lines());
        warp("mini3", "combat_1");
        purse("7,000,000");
        settle();
        assertEquals(1, lines().size());
        purse("100");
        settle();
        purse("7,000,000");
        settle();
        assertEquals(1, lines().size(), "once a day");
        now = now.plusSeconds(86_400 + 3600);
        settle();
        assertEquals(2, lines().size());
        now = now.plusSeconds(86_400 + 3600);
        settle();
        assertEquals(2, lines().size(), "the same large purse is no news the next day");
    }

    /** The first evening: all coins in the purse, none in the bank. */
    @Test
    void aNewPlayerHearsOfTheBankOnce() {
        cookie("Not active!");
        tab("0");
        purse("15,000");
        settle();
        assertEquals(List.of(), lines(), "1,500 coins are no news");
        purse("60,000");
        settle();
        assertEquals(List.of("A death costs up to 6k of your purse · the bank is safe"), lines());
        assertEquals(6_000L, values.get(BankInterest.LOSS).orElseThrow());
        warp("mini2", "combat_1");
        tab("0");
        purse("90,000");
        settle();
        assertEquals(1, lines().size());
        now = now.plusSeconds(86_400 + 3600);
        settle();
        assertEquals(1, lines().size(), "still the same purse");
        tab("90,000");
        purse("500");
        settle();
        assertTrue(values.get(BankInterest.LOSS).isEmpty());
        tab("0");
        purse("90,000");
        settle();
        assertEquals(2, lines().size(), "banked before, and another day");
        purse("8,000,000");
        settle();
        assertEquals(2, lines().size(), "once a day");
        now = now.plusSeconds(86_400 + 3600);
        settle();
        assertEquals(3, lines().size(), "a large purse is other news than a small one");
        now = now.plusSeconds(86_400 + 3600);
        settle();
        assertEquals(3, lines().size());
    }

    @Test
    void fewCoinsAreQuietWhenMostAreBankedOrTheBankIsUnknown() {
        cookie("Not active!");
        purse("60,000");
        settle();
        assertEquals(List.of(), lines(), "the bank is not known");
        tab("...");
        settle();
        assertEquals(List.of(), lines());
        tab("60,000");
        settle();
        assertEquals(List.of(), lines(), "half of it is safe");
        tab("0 / ...");
        settle();
        assertEquals(List.of(), lines(), "one account is not known");
        assertTrue(values.get(BankInterest.LOSS).isEmpty());
        game.kernel().settings().set(BankInterest.MIN_LOSS, 400_000L);
        tab("0");
        settle();
        assertEquals(List.of(), lines(), "a limit of the player's own");
    }

    @Test
    void fewCoinsAreSafeWithoutABankerOrWithACookie() {
        tab("0");
        purse("60,000");
        settle();
        assertEquals(List.of(), lines(), "the Cookie Buff runs");
        soloBank("0", "0");
        cookie("Not active!");
        settle();
        assertEquals(List.of(), lines(), "at the bank already");
        game.accept(new Facts.MenuClosed(container));
        warp("mini2", "hub", 2);
        cookie("Not active!");
        tab("0");
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("☀ Stranded"), GameText.of("Purse: 60,000"))));
        settle();
        assertEquals(List.of(), lines());
    }

    @Test
    void theLimitFollowsWhatAPlayerOwns() {
        assertEquals(500_000, DeathCoins.limit(500_000, -1));
        assertEquals(2_000, DeathCoins.limit(500_000, 5_000));
        assertEquals(5_000, DeathCoins.limit(500_000, 60_000));
        assertEquals(500_000, DeathCoins.limit(500_000, 1e9));
    }

    @Test
    void theEndOfTheCookieCountsAnywhere() {
        tab("1B");
        purse("12,000,000");
        settle();
        assertTrue(values.get(BankInterest.LOSS).isEmpty());
        cookie("");
        settle();
        assertTrue(values.get(BankInterest.LOSS).isEmpty(), "not known is not off");
        cookie("Not active!");
        settle();
        assertEquals(List.of("Cookie Buff ended · a death costs up to 1.2M of your purse"), lines());
    }

    @Test
    void whatProtectsThePurse() {
        cookie("Not active!");
        tab("1B");
        purse("10,000,000");
        settle();
        assertEquals(1_000_000L, values.get(BankInterest.LOSS).orElseThrow());
        ValuePublisher<SkyblockItem> legs = values.publish(SkyblockValues.ARMOR_LEGGINGS);
        ValuePublisher<SkyblockItem> boots = values.publish(SkyblockValues.ARMOR_BOOTS);
        legs.set(armor(5));
        settle();
        assertEquals(500_000L, values.get(BankInterest.LOSS).orElseThrow());
        boots.set(armor(5));
        settle();
        assertTrue(values.get(BankInterest.LOSS).isEmpty());
        legs.clear();
        boots.clear();
        settle();
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("Piggy: 10,000,000"))));
        settle();
        assertTrue(values.get(BankInterest.LOSS).isEmpty());
        purse("10,000,000");
        open("Accessory Bag (2/6)", button(30, "PIGGY_BANK", "Piggy Bank", "UNCOMMON ACCESSORY"));
        settle();
        assertTrue(values.get(BankInterest.LOSS).isEmpty());
        open("Accessory Bag (1/6)", button(30, "SPEED_TALISMAN", "Speed Talisman"));
        settle();
        assertTrue(values.get(BankInterest.LOSS).isEmpty(), "another page says nothing about it");
        game.accept(new Facts.Chat(GameText.of("You died and your piggy bank cracked!"), false));
        purse("40,000,000");
        settle();
        assertTrue(values.get(BankInterest.LOSS).isEmpty(), "a Cracked Piggy Bank keeps 95%");
        purse("200,000,000");
        settle();
        assertEquals(1_000_000L, values.get(BankInterest.LOSS).orElseThrow());
        purse("40,000,000");
        game.accept(new Facts.Chat(GameText.of("You died, lost 50,000 coins and your piggy bank broke!"), false));
        settle();
        assertEquals(4_000_000L, values.get(BankInterest.LOSS).orElseThrow());
    }

    private static SkyblockItem armor(int bank) {
        return new SkyblockItem("WEREWOLF_LEGGINGS", Optional.empty(), "Leggings", List.of(), 1, Optional.empty(), "", false,
                Optional.empty(), 0, 0, false, Map.of("ultimate_bank", bank), Map.of(), List.of(), Optional.empty(), Map.of());
    }

    @Test
    void anotherProfileHasItsOwnBank() {
        purse("6,000,000");
        settle();
        soloBank("8,000,000", "160,000");
        game.accept(new Facts.MenuClosed(container));
        settle();
        assertEquals(160_000L, values.get(BankInterest.EXPECTED).orElseThrow());
        warp("mini2", "hub", 2);
        purse("6,000,000");
        settle();
        assertTrue(values.get(BankInterest.EXPECTED).isEmpty());
        for (var key : List.of(BankInterest.DEPOSIT, BankInterest.GAIN, BankInterest.LOSS, BankInterest.TOTAL)) {
            assertTrue(values.get(key).isEmpty(), key.id().value());
        }
        assertFalse(BankInterest.content(values).toString().contains("160k"));
        warp("mini3", "hub", 1);
        purse("6,000,000");
        settle();
        assertEquals(160_000L, values.get(BankInterest.EXPECTED).orElseThrow());
    }

    @Test
    void savedRulesSurviveAndDamagedOnesDoNot() {
        var rules = new BankRules(BankRules.STARTER.brackets(), 1.4);
        assertEquals(rules, BankRules.load(rules.save()));
        for (String bad : List.of("", "x", "1.4", "1.4;5", "1.4;a:b", "1.4;10:0.02;5:0.01", "0;10:0.02")) {
            assertNull(BankRules.load(bad), bad);
        }
        assertEquals("0.014%", BankInterest.percent(0.0001 * 1.4));
        assertEquals("2h 5m", BankInterest.time(125));
    }
}
