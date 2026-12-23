package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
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

class DiceLedgerTest {
    @TempDir Path folder;
    private ReplayHarness game;
    private Values values;
    private final List<Map<String, Object>> rolls = new ArrayList<>();

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> Instant.parse("2026-12-23T12:00:00Z"),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.session().values();
        game.prices().lowestBin("ARCHFIEND_DICE", 2_000_000).lowestBin("HIGH_CLASS_ARCHFIEND_DICE", 40_000_000)
                .lowestBin("DYE_ARCHFIEND", 200_000_000);
        location("mini1");
        profile(1);
        game.services().triggers().listenAll((id, data) -> {
            if (id.value().equals("dice.rolled")) rolls.add(data);
        });
    }

    @AfterEach
    void healthy() { assertEquals(List.of(), game.errors()); }

    private void location(String server) { game.accept(new Facts.Location(server, "SKYBLOCK", null, "hub", null)); }

    private void profile(int number) {
        chat("You are playing on profile: " + (number == 1 ? "Apple" : "Banana"));
        chat("Profile ID: 00000000-0000-0000-0000-00000000000" + number);
    }

    private void chat(String line) { game.accept(new Facts.Chat(GameText.of(line), false)); }

    private void roll(String dice, int number) { chat("Your " + dice + " rolled a " + number + "! Bonus: +120❤"); }

    private Element card() { return DiceLedger.content(values); }

    @Test
    void everyNumberOfBothDice() {
        for (int n = 1; n <= 7; n++) roll("Archfiend Dice", n);
        for (int n = 1; n <= 7; n++) roll("High Class Archfiend Dice", n);
        assertEquals(14, rolls.size());
        for (int i = 0; i < 14; i++) {
            boolean high = i >= 7;
            long number = i % 7 + 1;
            long cost = (high ? 6_666_666L : 666_666L) + (number < 6 ? 0 : high ? 40_000_000L : 2_000_000L);
            long earned = number == 6 ? high ? 100_000_000L : 15_000_000L : number == 7 ? 193_000_000L : 0;
            assertEquals(Map.of("dice", high ? "high" : "normal", "number", number, "paid", cost,
                    "earned", earned, "net", earned - cost, "unpriced", false), rolls.get(i));
        }
        var normal = values.get(DiceLedger.NORMAL).orElseThrow();
        assertEquals(new DiceLedger.Sheet(7, 1, 1, 208_000_000L, 7 * 666_666L + 4_000_000L, ""), normal);
        assertEquals(14L, values.get(DiceLedger.ROLLS).orElseThrow());
        assertEquals(2L, values.get(DiceLedger.SIXES).orElseThrow());
        assertEquals(2L, values.get(DiceLedger.SEVENS).orElseThrow());
        assertEquals(60_000_000 / 6_666_666.0, values.get(DiceLedger.BREAK_EVEN).orElseThrow(), 1e-6);
        assertTrue(card().toString().contains("High Class"));
    }

    @Test
    void otherLinesDoNotCount() {
        chat("[MVP+] Someone: Your Archfiend Dice rolled a 6! Bonus: +120❤");
        chat("Party > Someone: Your High Class Archfiend Dice rolled a 7!");
        chat("Your Archfiend Dice rolled a 8!");
        assertTrue(rolls.isEmpty());
        assertEquals(Element.EMPTY, card());
        chat("Your Archfiend Dice rolled a 7!");
        assertEquals(1, rolls.size());
    }

    @Test
    void aMissingPriceIsNeverZero() {
        game.prices().lowestBin("DYE_ARCHFIEND", 0);
        roll("Archfiend Dice", 7);
        assertEquals(true, rolls.getFirst().get("unpriced"));
        assertEquals("at least -2.7M", values.get(DiceLedger.NET_TEXT).orElseThrow());
        game.prices().lowestBin("ARCHFIEND_DICE", 0);
        roll("Archfiend Dice", 6);
        assertTrue(values.get(DiceLedger.NET_TEXT).orElseThrow().startsWith("about "));
        assertTrue(values.get(DiceLedger.BREAK_EVEN).isEmpty());
        game.services().trackers().tracker(Id.of("everyday.dice_ledger")).resetSession();
        roll("Archfiend Dice", 6);
        assertEquals("at most 14.3M", values.get(DiceLedger.NET_TEXT).orElseThrow());
    }

    @Test
    void profileWarpAndReset() {
        roll("Archfiend Dice", 2);
        location("mini2");
        profile(1);
        roll("Archfiend Dice", 2);
        assertEquals(2L, values.get(DiceLedger.TOTAL_ROLLS).orElseThrow());
        profile(2);
        assertTrue(values.get(DiceLedger.TOTAL_ROLLS).isEmpty());
        assertEquals(Element.EMPTY, card());
        profile(1);
        assertEquals(2L, values.get(DiceLedger.TOTAL_ROLLS).orElseThrow());
        assertEquals(Element.EMPTY, card(), "old rolls stay off the screen");
        game.services().trackers().tracker(Id.of("everyday.dice_ledger")).resetSession();
        game.ticks(20);
        assertTrue(values.get(DiceLedger.ROLLS).isEmpty());
        assertEquals(2L, values.get(DiceLedger.TOTAL_ROLLS).orElseThrow());
    }

    @Test
    void aRollBeforeTheProfileIdStaysOnTheCard() {
        roll("Archfiend Dice", 2);
        game.accept(new Facts.Connection(true));
        location("mini2");
        roll("Archfiend Dice", 3);
        assertNotEquals(Element.EMPTY, card());
        profile(1);
        assertNotEquals(Element.EMPTY, card());
        assertEquals(2L, values.get(DiceLedger.TOTAL_ROLLS).orElseThrow());
    }

    @Test
    void theDiceItselfSetsTheTerms() {
        assertEquals(DiceTier.NORMAL.fallback, DiceTier.NORMAL.read(dice("666.7k", "15M")));
        assertEquals(DiceTier.HIGH.fallback, DiceTier.HIGH.read(dice("6.7M", "100M")));
        game.kernel().events().post(new InventorySnapshot(Map.of(3, dice("1.5M", "20,000,000"))));
        roll("Archfiend Dice", 6);
        assertEquals(3_500_000L, rolls.getFirst().get("paid"));
        assertEquals(20_000_000L, rolls.getFirst().get("earned"));
    }

    private static SkyblockItem dice(String cost, String payout) {
        return new SkyblockItem("ARCHFIEND_DICE", Optional.empty(), "Archfiend Dice",
                List.of("Costs " + cost + " coins to roll between 1-6.",
                        "If you roll a 6, earn " + payout + " coins but lose this dice."), 1, Optional.empty(), "",
                false, Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
    }
}
