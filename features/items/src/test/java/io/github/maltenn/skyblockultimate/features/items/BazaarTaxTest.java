package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.price.AuctionFees;
import io.github.maltenn.skyblockultimate.api.price.BazaarTax;
import io.github.maltenn.skyblockultimate.api.skyblock.Election;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The one Bazaar tax every feature asks for. */
class BazaarTaxTest {
    private static final String FIRST = "00000000-0000-0000-0000-000000000001";
    private static final String SECOND = "00000000-0000-0000-0000-000000000002";
    @TempDir Path folder;
    private Instant now = Instant.parse("2026-12-24T12:00:00Z");
    private ReplayHarness game;
    private BazaarTax tax;

    @BeforeEach
    void start() {
        // No feature at all: the reading must not hang on one being switched on.
        game = ReplayHarness.withServices(folder, () -> now);
        tax = game.kernel().services().get(BazaarTax.class);
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void profile(String id) {
        game.accept(new Facts.Chat(GameText.of("Profile ID: " + id), false));
    }

    private void page(String title, String percent) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(11, "minecraft:hopper", null, 1,
                GameText.of("Sell Instantly"), List.of(GameText.of("Current tax: " + percent + "%"))))));
        game.accept(new Facts.MenuClosed(1));
    }

    private void derpy(boolean rules) {
        var perks = List.of(new Election.Perk(rules ? "QUAD TAXES!!!" : "Volume Trading", ""));
        game.election(Optional.of(new Election.Snapshot(rules ? "Derpy" : "Diaz", "key", perks, Optional.empty(),
                Election.Term.at(now).year(), now, List.of(), false)));
    }

    private void rate(double percent) {
        assertEquals(percent / 100, tax.rate(), 1e-12);
        assertEquals(percent, game.session().values().get(BazaarTax.PERCENT).orElseThrow());
    }

    @Test
    void theMenuWinsOverTheSettingPerProfile() {
        rate(1.25);
        assertFalse(tax.read());
        profile(FIRST);
        game.kernel().settings().set(SellMethod.TAX_PERCENT, 113L);
        rate(1.13);
        assertEquals(113, tax.points());
        page("Bazaar \u279c Farming", "1");
        rate(1);
        assertTrue(tax.read());
        profile(SECOND);
        rate(1.13);
        assertFalse(tax.read());
        profile(FIRST);
        rate(1);
        game.warp("mini2", "hub", "Apple", FIRST);
        rate(1);
        game.services().flush();
        start();
        profile(FIRST);
        rate(1);
        assertTrue(tax.read());
    }

    @Test
    void aReadingBeforeTheProfileIsKnownIsKept() {
        page("Bazaar \u279c Farming", "1.1");
        rate(1.1);
        profile(FIRST);
        rate(1.1);
        profile(SECOND);
        rate(1.25);
        profile(FIRST);
        rate(1.1);
    }

    @Test
    void aPageReadAfterAProfileSwitchBelongsToTheNewProfile() {
        profile(FIRST);
        page("Bazaar \u279c Farming", "1");
        // The id comes seconds after the new server, and the Bazaar opens faster than that.
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "hub", null));
        page("Bazaar \u279c Farming", "1.25");
        profile(SECOND);
        rate(1.25);
        assertTrue(tax.read());
        profile(FIRST);
        rate(1);
        profile(SECOND);
        rate(1.25);
        assertTrue(tax.read());
    }

    @Test
    void zeroLeavesTheTaxOut() {
        profile(FIRST);
        page("Bazaar \u279c Farming", "1");
        game.kernel().settings().set(SellMethod.TAX_PERCENT, 0L);
        rate(0);
        assertFalse(tax.read());
        game.kernel().settings().reset(SellMethod.TAX_PERCENT);
        rate(1);
    }

    @Test
    void quadTaxesCountFourTimesWhileTheyRule() {
        profile(FIRST);
        derpy(true);
        rate(5);
        page("Bazaar \u279c Farming", "4");
        rate(4);
        derpy(false);
        rate(1);
        derpy(true);
        rate(4);
        // Whatever the menu says during the term is right as it stands.
        page("Bazaar \u279c Mining", "1");
        rate(1);
        derpy(false);
        rate(1);
        page("Bazaar \u279c Farming", "1.25");
        derpy(true);
        rate(5);
    }

    /** The Auction House has its own rate: it follows the mayor, not the Bazaar page or the Bazaar setting. */
    @Test
    void collectingAnAuctionCostsFourTimesAsMuchToo() {
        var values = game.session().values();
        game.kernel().settings().set(SellMethod.TAX_PERCENT, 0L);
        assertEquals(1.0, values.get(AuctionFees.CLAIM_PERCENT).orElseThrow());
        var seen = new ArrayList<Double>();
        values.observe(AuctionFees.CLAIM_PERCENT, percent -> seen.add(percent.orElseThrow()));
        derpy(true);
        assertEquals(.04, AuctionFees.claimRate(values), 1e-12);
        game.warp("mini2", "hub", "Pear", SECOND);
        assertEquals(.04, AuctionFees.claimRate(values), 1e-12);
        // His term ends before anybody knows the next mayor.
        game.election(Optional.empty());
        assertEquals(.01, AuctionFees.claimRate(values), 1e-12);
        assertEquals(List.of(4.0, 1.0), seen);
    }

    @Test
    void otherMenusAreNotRead() {
        profile(FIRST);
        page("Museum", "4");
        rate(1.25);
        assertFalse(tax.read());
    }
}
