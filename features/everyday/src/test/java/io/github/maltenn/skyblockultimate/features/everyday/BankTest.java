package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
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

/** Bank transfers in Coins per hour, and the interest countdown. */
class BankTest {
    private static final String PROFILE = "Profile ID: aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa";
    /** Early Spring 1st, year 500: a season begins, so interest is paid. */
    private static final Instant PAYOUT = Instant.ofEpochSecond(1_560_275_700L + 499L * 372 * 1_200);

    @TempDir Path folder;
    private Instant now = PAYOUT.minusSeconds(15 * 3600);
    private final List<Map<String, Object>> paid = new ArrayList<>();
    private ReplayHarness game;
    private Settings settings;

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        settings = game.kernel().services().get(Settings.class);
        settings.set(EventTimers.REMIND, false);
        game.services().triggers().listenAll((id, fields) -> {
            if (id.value().equals("bank.interest")) paid.add(fields);
        });
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
    }

    @AfterEach
    void noErrors() {
        assertEquals(List.of(), game.errors());
    }

    private void chat(String line) {
        game.accept(new Facts.Chat(GameText.of(line), false));
    }

    private void purse(String coins) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("Purse: " + coins))));
    }

    private void tab(String interest) {
        game.accept(new Facts.TabList(GameText.of(""), GameText.of(""), List.of(GameText.of("Info"),
                GameText.of("Profile: Apple"), GameText.of(" Bank: 912.3M / 12.3M"), GameText.of(" Interest: " + interest))));
    }

    private void advance(long seconds) {
        now = now.plusSeconds(seconds);
        game.ticks(100);
    }

    private List<String> said() {
        return game.said().stream().filter(s -> s.startsWith("everyday.bank_interest ")).map(s -> s.substring(s.indexOf(": ") + 2)).toList();
    }

    private Object value(String key) {
        return game.session().values().get(Id.of(key)).orElse(null);
    }

    @Test
    void transfersAreNotIncomeWhicheverSideComesFirst() {
        purse("60,000,000");
        chat("You have deposited 56.2M coins! You now have 56.2M coins in your account!");
        purse("3,766,900.4");
        assertEquals(0L, value("coins.session"));
        purse("4,000,000");
        assertEquals(233_100L, value("coins.session"), "real income still counts");
        purse("14,000,000");
        chat("Withdrew 10M coins! There's now 46.2M coins left in the account!");
        assertEquals(233_100L, value("coins.session"));
        purse("24,000,000");
        assertEquals(10_233_100L, value("coins.session"), "one line covers one change");
    }

    /** Marc, 2026-12-31: a purchase at the Bazaar took 30M off what looked like the slayer profit. */
    @Test
    void whatWasBoughtIsNoLossWhicheverSideComesFirst() {
        purse("60,000,000");
        chat("[Bazaar] Bought 64x Enchanted Diamond Block for 30,000,000.4 coins!");
        purse("30,000,000");
        assertEquals(0L, value("coins.session"));
        purse("30,250,000");
        assertEquals(250_000L, value("coins.session"));
        purse("28,250,000");
        chat("You purchased New Year Cake (Year 143) for 2,000,000 coins!");
        assertEquals(250_000L, value("coins.session"));
        chat("[Bazaar] Buy Order Setup! 50x Enchanted Iron Ingot for 26,085 coins.");
        purse("28,223,915");
        chat("[Bazaar] Cancelled! Refunded 26,085 coins from cancelling Buy Order!");
        purse("28,250,000");
        assertEquals(250_000L, value("coins.session"), "a refund is no income");
        settings.set(CoinTracker.PURCHASES, true);
        assertEquals(-31_750_000L, value("coins.session"));
    }

    @Test
    void lateOrDifferentAmountsStayIncome() {
        purse("1,000,000");
        chat("You have withdrawn 10.5k coins! You now have 991.1M coins in your account!");
        purse("1,020,000");
        assertEquals(20_000L, value("coins.session"));
        advance(6);
        purse("1,030,500");
        assertEquals(30_500L, value("coins.session"));
        purse("1,020,000");
        assertEquals(20_000L, value("coins.session"));
    }

    @Test
    void countdownRunsToTheSeasonAndMatchesTheRecording() {
        assertEquals(15 * 3600L, BankInterest.left(now));
        assertEquals(31 * 3600L, BankInterest.left(PAYOUT));
        assertEquals(1L, BankInterest.left(PAYOUT.minusSeconds(1)));
        tab("14 Hours (812.3k)");
        advance(1);
        assertEquals(15 * 3600L - 1, value("bank.interest_seconds"));
        assertEquals(812_300L, value("bank.interest_expected"));
        tab("14 Hours");
        assertEquals(null, value("bank.interest_expected"));
    }

    @Test
    void bothAccountsMakeOnePayoutAndTheTotalIsKept() {
        chat(PROFILE);
        chat("You have just received 0 coins as interest in your personal bank account!");
        assertTrue(paid.isEmpty());
        chat("You have just received 812,345 coins as interest in your co-op bank account!");
        advance(2);
        chat("You have just received 123,456 coins as interest in your personal bank account!");
        assertEquals(935_801L, value("bank.interest_last"));
        game.warp("mini2", "hub", "Apple", "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
        chat(PROFILE);
        assertEquals(935_801L, value("bank.interest_total"));
        advance(100_000);
        chat("Since you've been away you earned 1.2M coins as interest in your personal bank account!");
        assertEquals(1_200_000L, value("bank.interest_last"));
        assertEquals(2_135_801L, value("bank.interest_total"));
        assertEquals(Map.of("coins", 1_200_000L, "account", "personal", "away", true), paid.getLast());
    }

    @Test
    void reminderIsOptionalAndComesOncePerPayout() {
        settings.set(BankInterest.REMIND, false);
        now = PAYOUT.minusSeconds(700);
        chat(PROFILE);
        purse("5,200,000");
        advance(200);
        assertEquals(List.of(), said());
        settings.set(BankInterest.REMIND, true);
        settings.set(BankInterest.MIN_PURSE, 6_000_000L);
        advance(1);
        assertEquals(List.of(), said());
        settings.set(BankInterest.MIN_PURSE, 1_000_000L);
        advance(1);
        assertEquals(List.of("Bank interest in 8m 18s · 5.2M in purse"), said());
        game.warp("mini2", "hub", "Apple", "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
        chat(PROFILE);
        purse("5,200,000");
        advance(10);
        assertEquals(1, said().size());
        assertFalse(paid.iterator().hasNext());
    }

    @Test
    void interestWhileJoiningGoesToTheProfileJoined() {
        chat(PROFILE);
        chat("You have just received 817,420 coins as interest in your personal bank account!");
        advance(1000);
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "hub", null));
        chat("Since you've been away you earned 1.2M coins as interest in your personal bank account!");
        chat("You are playing on profile: Banana");
        chat("Profile ID: bbbbbbbb-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
        assertEquals(1_200_000L, value("bank.interest_total"));
        game.warp("mini3", "hub", "Apple", "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
        assertEquals(817_420L, value("bank.interest_total"));
    }

    @Test
    void reminderWaitsForTheProfile() {
        settings.set(BankInterest.REMIND, true);
        now = PAYOUT.minusSeconds(300);
        purse("5,200,000");
        advance(1);
        assertEquals(List.of(), said());
        chat(PROFILE);
        advance(5);
        assertEquals(List.of("Bank interest in 4m 54s · 5.2M in purse"), said());
    }
}
