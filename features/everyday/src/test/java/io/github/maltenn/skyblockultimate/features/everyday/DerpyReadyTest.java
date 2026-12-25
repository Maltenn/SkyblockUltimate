package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.Election.Candidate;
import io.github.maltenn.skyblockultimate.api.skyblock.Election.Perk;
import io.github.maltenn.skyblockultimate.api.skyblock.Election.Snapshot;
import io.github.maltenn.skyblockultimate.api.skyblock.Election.Term;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DerpyReadyTest {
    private static final String ID = "00000000-0000-0000-0000-000000000001";
    /** His four perks as the Election menu showed them on 2026-12-17. */
    private static final List<Perk> DERPY = List.of(new Perk("QUAD TAXES!!!", ""), new Perk("TURBO MINIONS!!!", ""),
            new Perk("DOUBLE MOBS HP!!!", ""), new Perk("MOAR SKILLZ!!!", ""));
    private final Term term = Term.at(Instant.parse("2027-01-01T00:00:00Z"));
    private Instant now = term.end().minusSeconds(30 * 3600);
    private ReplayHarness game;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        warp("mini1");
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void warp(String server) {
        game.warp(server, "hub", "Apple", ID);
        game.ticks(200);
    }

    private void ballot(List<Perk> perks, long derpy, long cole) {
        game.election(Optional.of(new Snapshot("Paul", "", List.of(), Optional.empty(), term.year(), now,
                List.of(new Candidate("Derpy", "", perks, derpy), new Candidate("Cole", "", List.of(), cole)), true)));
    }

    private void left(long seconds) {
        now = term.end().minusSeconds(seconds);
        game.ticks(200);
    }

    private List<String> said() {
        return game.said().stream().filter(s -> s.startsWith("everyday.derpy_ready")).toList();
    }

    private SlotItem auction(int slot, String name, String... lore) {
        return new SlotItem(slot, "minecraft:stone", "X", 1, GameText.of(name), List.of(lore).stream().map(GameText::of).toList());
    }

    private void manage(String title, SlotItem... items) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(1, List.of(items)));
        game.accept(new Facts.MenuClosed(1));
    }

    @Test
    void oneLineTheDayBeforeAndAnotherInTheLastHour() {
        ballot(DERPY, 9, 1);
        manage("Manage Auctions", auction(10, "Hyperion", "Buy it now: 1,000 coins", "Ends in: 4d"),
                auction(11, "Terminator", "Ends in: 06h 26m 28s"), auction(12, "Aspect", "Status: Sold!"));
        left(25 * 3600);
        assertEquals(List.of(), said());
        left(24 * 3600);
        assertEquals(1, said().size());
        assertTrue(said().getFirst().contains("If Derpy wins, AH and Bazaar taxes are 4x in 1d 0h · 2 auctions still open"
                + " · minions make double, so empty them first"), said().toString());
        warp("mini2");
        left(20 * 3600);
        assertEquals(1, said().size(), "once, also after a warp");
        left(3600);
        assertEquals(2, said().size());
        assertTrue(said().get(1).contains("may be 4x in 1h 00m · 1 auction still open"), said().toString());
        warp("mini3");
        left(60);
        assertEquals(2, said().size());
    }

    @Test
    void nothingToSellMeansNoSecondLine() {
        ballot(DERPY, 9, 1);
        manage("Manage Auctions", auction(10, "Hyperion", "Ends in: 4d"));
        game.accept(new Facts.Chat(GameText.of("[Auction] Alex bought Hyperion for 5 coins CLICK"), false));
        left(24 * 3600);
        assertTrue(said().getFirst().contains("are 4x in 1d 0h · minions"), said().toString());
        left(1800);
        assertEquals(1, said().size());
    }

    @Test
    void silentUnlessHeLeadsWithThatPerk() {
        manage("Auction House", auction(11, "Auctions Browser"));
        ballot(DERPY, 1, 9);
        left(3600);
        ballot(List.of(new Perk("TURBO MINIONS!!!", "")), 9, 1);
        left(1800);
        ballot(DERPY, 0, 0);
        left(900);
        assertEquals(List.of(), said(), "behind, another perk, or no votes known");
        now = term.end();
        ballot(DERPY, 9, 1);
        game.ticks(200);
        assertEquals(List.of(), said(), "he took office: nothing left to prepare");
    }

    @Test
    void quietForWhoeverNeverOpenedTheAuctionHouse() {
        ballot(DERPY, 9, 1);
        left(20 * 3600);
        left(1800);
        assertEquals(List.of(), said());
        manage("Auction House", auction(11, "Auctions Browser"));
        game.ticks(200);
        assertEquals(1, said().size());
        assertTrue(!said().getFirst().contains("still open"), said().toString());
    }

    @Test
    void votesThatFlipNeitherRepeatNorKeepWarning() {
        manage("Manage Auctions", auction(10, "Hyperion", "Ends in: 4d"));
        ballot(DERPY, 4, 6);
        left(24 * 3600);
        assertEquals(List.of(), said());
        ballot(DERPY, 6, 4);
        left(20 * 3600);
        assertEquals(1, said().size(), "took the lead late");
        ballot(DERPY, 4, 6);
        left(10 * 3600);
        ballot(DERPY, 6, 4);
        left(5 * 3600);
        assertEquals(1, said().size(), "the lead changed twice");
        ballot(DERPY, 4, 6);
        left(3000);
        assertEquals(1, said().size(), "no last call while he is behind");
        ballot(DERPY, 6, 4);
        left(1200);
        assertEquals(2, said().size());
    }

    @Test
    void auctionPagesReplaceEachOther() {
        var listings = new AuctionListings();
        listings.restore("junk\nx\t1\t1\ty\n");
        manage("Manage Auctions (1/2)", auction(10, "A", "Ends in: 4d"), auction(11, "A", "Ends in: 4d"));
        manage("Manage Auctions (2/2)", auction(10, "B", "Ends in: 4d"));
        assertEquals(0, listings.running(0));
        ballot(DERPY, 9, 1);
        manage("Manage Auctions (1/2)", auction(10, "A", "Ends in: 4d"));
        left(23 * 3600);
        assertTrue(said().getFirst().contains("2 auctions still open"), said().toString());
    }
}
