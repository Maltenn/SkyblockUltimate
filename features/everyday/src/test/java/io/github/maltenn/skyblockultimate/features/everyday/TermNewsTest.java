package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.Election.Minister;
import io.github.maltenn.skyblockultimate.api.skyblock.Election.Perk;
import io.github.maltenn.skyblockultimate.api.skyblock.Election.Snapshot;
import io.github.maltenn.skyblockultimate.api.skyblock.Election.Term;
import io.github.maltenn.skyblockultimate.api.skyblock.SkillXpGained;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.core.hud.HudSpace;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Aatrox and Finnegan leave on 2026-12-31 at 23:15 UTC. */
class TermNewsTest {
    private static final String APPLE = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa";
    private static final String PEAR = "bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb";
    private static final Instant HANDOVER = Instant.parse("2026-12-31T23:15:00Z");

    @TempDir Path folder;
    private Instant now = HANDOVER.minusSeconds(36 * 3_600);
    private final List<String> lines = new ArrayList<>();
    private ReplayHarness game;
    private int server;

    @BeforeEach
    void start() {
        assertEquals(HANDOVER, Term.at(now).end());
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.kernel().settings().set(EventTimers.REMIND, false);
        game.services().alerts().log().listen(entry -> lines.add(entry.text()));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        old();
        warp("hub", APPLE);
        seconds(3);
        assertEquals(List.of(), mayorLines(), "the first mayor a profile meets is no news");
    }

    @AfterEach
    void noErrors() { assertEquals(List.of(), game.errors()); }

    private void warp(String mode, String profile) {
        game.warp("mini" + ++server, mode, profile.equals(APPLE) ? "Apple" : "Pear", profile);
    }

    private void office(String name, List<String> perks, String minister, String perk) {
        game.election(Optional.of(new Snapshot(name, "key", perks.stream().map(p -> new Perk(p, "")).toList(),
                minister.isEmpty() ? Optional.empty() : Optional.of(new Minister(minister, new Perk(perk, ""))),
                Term.at(now).year(), now, List.of(), false)));
    }

    private void old() { office("Aatrox", List.of("SLASHED Pricing", "Pathfinder"), "Finnegan", "Grand Feast"); }
    private void next() { office("Cole", List.of("Mining Fiesta", "Molten Forge", "Prospection"), "Paul", "EZPZ"); }

    private void seconds(int count) {
        for (int i = 0; i < count; i++) {
            now = now.plusSeconds(1);
            game.ticks(20);
        }
    }

    private void frame() {
        game.hud().frame(new TextCanvas(400, 300), new HudSpace(1200, 900, 1, 1), Map.of(), null);
    }

    private List<String> mayorLines() { return lines.stream().filter(line -> line.contains("ayor")).toList(); }

    private List<String> rows() {
        return game.session().values().get(ValueKey.of("everyday.waiting_card", Waiting.Card.class))
                .map(card -> card.rows().stream().map(row -> (row.label() + " " + row.value()).strip()).toList()).orElse(List.of());
    }

    private void skill(String name, int times) {
        for (int i = 0; i < times; i++) {
            game.kernel().events().post(new SkillXpGained(name, 5, OptionalDouble.empty(), OptionalDouble.empty(), OptionalDouble.empty()));
        }
    }

    @Test
    void whoPlaysWhileItChangesGetsOneLine() {
        now = HANDOVER.minusSeconds(20);
        warp("hub", APPLE);
        seconds(40);
        lines.clear();
        assertEquals(List.of(), rows());
        next();
        seconds(3);
        assertEquals(List.of("New mayor · Cole + Paul · /sbu today"), mayorLines());
        warp("dwarven", APPLE);
        seconds(20);
        assertEquals(1, mayorLines().size(), "a warp does not repeat it");
        now = now.plusSeconds(7_200);
        warp("hub", APPLE);
        seconds(20);
        assertEquals(1, mayorLines().size());
        assertEquals(List.of(), rows(), "nor the next login card");
    }

    @Test
    void aLoginAfterThreeDaysHasItOnTheCard() {
        now = now.plusSeconds(3 * 86_400);
        next();
        warp("hub", APPLE);
        seconds(8);
        // Nobody knows yet what this player does: the biggest two.
        assertEquals(List.of("New mayor Cole + Paul", "Now Mining Fiesta, Forge 25% faster"), rows(), "two rows, no more");
        frame();
        seconds(3);
        warp("garden", APPLE);
        seconds(8);
        assertEquals(2, rows().size(), "its minute goes on after a warp");
        seconds(70);
        assertEquals(List.of(), rows());
        assertEquals(List.of(), mayorLines(), "the card told it");
        now = now.plusSeconds(3_600);
        warp("hub", APPLE);
        seconds(40);
        assertEquals(List.of(), rows(), "once per term");
        assertEquals(List.of(), mayorLines());
    }

    @Test
    void onlyWhatThisPlayerDoes() {
        skill("Farming", 50);
        skill("Combat", 5);
        now = now.plusSeconds(3 * 86_400);
        next();
        warp("hub", APPLE);
        seconds(8);
        assertEquals(List.of("New mayor Cole + Paul", "Over Grand Feast"), rows());
    }

    @Test
    void onRequestTheNewsAlsoSaysWhatEnded() {
        now = now.plusSeconds(3 * 86_400);
        next();
        warp("hub", APPLE);
        seconds(8);
        game.services().modCommands().run("today");
        assertEquals(List.of("New mayor Cole + Paul", "Now Mining Fiesta, Forge 25% faster",
                "Over Half-price slayer quests, Grand Feast"), rows());
    }

    @Test
    void whatThePlayerLosesComesBeforeWhatEverybodyGets() {
        skill("Farming", 50);
        now = now.plusSeconds(3 * 86_400);
        office("Diaz", List.of("Shopping Spree"), "Paul", "EZPZ");
        warp("hub", APPLE);
        seconds(8);
        assertEquals(List.of("New mayor Diaz + Paul", "Over Grand Feast"), rows());
    }

    /** The election data can carry the new date before the new mayor. */
    @Test
    void theOldMayorUnderANewDateIsNoNews() {
        now = HANDOVER.minusSeconds(20);
        warp("hub", APPLE);
        seconds(40);
        lines.clear();
        old();
        seconds(5);
        assertEquals(List.of(), mayorLines());
        next();
        seconds(5);
        assertEquals(List.of("New mayor · Cole + Paul · /sbu today"), mayorLines(), "and the real one is still told");
    }

    @Test
    void whatJerryBringsBackIsNotOver() {
        now = now.plusSeconds(3 * 86_400);
        office("Jerry", List.of("Perkpocalypse", "Statspocalypse", "Jerrypocalypse"), "", "");
        warp("hub", APPLE);
        seconds(8);
        game.services().modCommands().run("today");
        assertTrue(rows().contains("Over Grand Feast"), rows()::toString);
    }

    @Test
    void theLineComesOnOneProfileOnly() {
        warp("hub", PEAR);
        seconds(3);
        now = HANDOVER.minusSeconds(60);
        warp("hub", PEAR);
        seconds(40);
        warp("hub", APPLE);
        seconds(40);
        lines.clear();
        next();
        seconds(3);
        assertEquals(1, mayorLines().size(), lines::toString);
        warp("hub", PEAR);
        seconds(20);
        assertEquals(1, mayorLines().size(), lines::toString);
        assertEquals(List.of(), rows());
    }

    @Test
    void behindMoreItIsToldInItsOwnLine() {
        game.accept(new Facts.Chat(GameText.of("[Auction] Sky bought Book for 812,000,000 coins CLICK"), false));
        var counts = Stream.of("items.bazaar_orders_claimable", "mining.forge_ready", "dungeon.croesus_unclaimed",
                "items.shop_upgrades_ready", "garden.contest_unclaimed", "combat.boss_rewards_waiting")
                .map(key -> game.session().values().publish(ValueKey.of(key, Long.class))).toList();
        var kat = game.session().values().publish(ValueKey.of("items.kat_waiting", String.class));
        counts.forEach(count -> count.set(2L));
        kat.set("Tiger");
        seconds(5);
        now = now.plusSeconds(3 * 86_400);
        next();
        warp("hub", APPLE);
        seconds(8);
        assertEquals(3, rows().size());
        assertFalse(rows().contains("New mayor Cole + Paul"), () -> "behind three others: " + rows());
        frame();
        seconds(80);
        counts.forEach(count -> count.set(0L));
        kat.clear();
        now = now.plusSeconds(3_600);
        warp("hub", APPLE);
        seconds(8);
        assertEquals(1, mayorLines().size(), lines::toString);
        assertFalse(rows().contains("New mayor Cole + Paul"), () -> "told once: " + rows());
    }

    @Test
    void everyProfileHearsItOnce() {
        warp("hub", PEAR);
        seconds(3);
        now = now.plusSeconds(3 * 86_400);
        next();
        warp("hub", APPLE);
        seconds(8);
        frame();
        seconds(3);
        assertTrue(rows().contains("New mayor Cole + Paul"), rows()::toString);
        warp("hub", PEAR);
        seconds(8);
        assertTrue(rows().contains("New mayor Cole + Paul"), rows()::toString);
        frame();
        seconds(70);
        warp("hub", APPLE);
        seconds(20);
        assertEquals(List.of(), mayorLines());
        assertFalse(rows().contains("New mayor Cole + Paul"), rows()::toString);
    }

    @Test
    void inARunItWaits() {
        now = HANDOVER.minusSeconds(60);
        warp("hub", APPLE);
        seconds(40); // The login card of this long absence has nothing to tell and is over.
        warp("dungeon", APPLE);
        seconds(40);
        lines.clear();
        next();
        seconds(5);
        assertEquals(List.of(), mayorLines());
        warp("hub", APPLE);
        seconds(20);
        assertTrue(mayorLines().stream().anyMatch(line -> line.contains("New mayor · Cole + Paul")), lines::toString);
        assertTrue(mayorLines().stream().noneMatch(line -> line.contains("/sbu today")), lines::toString);
    }

    @Test
    void aLoginStraightIntoARunLeavesItToTheCard() {
        now = HANDOVER.minusSeconds(20);
        warp("dungeon", APPLE);
        seconds(40);
        lines.clear();
        next();
        seconds(5);
        assertEquals(List.of(), rows(), "not in the run");
        warp("hub", APPLE);
        seconds(20);
        assertTrue(rows().contains("New mayor Cole + Paul"), rows()::toString);
        frame();
        seconds(80);
        assertEquals(List.of(), rows());
        assertEquals(List.of(), mayorLines(), "told once, by the card");
    }

    @Test
    void aShortAbsenceBringsTheLineAndTheSwitchSilencesIt() {
        now = HANDOVER.minusSeconds(300);
        warp("hub", APPLE);
        seconds(40); // As above: from here on only the ten minutes count.
        lines.clear();
        now = HANDOVER.plusSeconds(600);
        next();
        warp("hub", APPLE);
        seconds(20);
        assertEquals(1, mayorLines().size(), lines::toString);
        game.kernel().settings().set(MayorPanel.NEWS, false);
        now = HANDOVER.plusSeconds(6 * 86_400);
        old();
        warp("hub", APPLE);
        seconds(20);
        assertEquals(1, mayorLines().size(), lines::toString);
        assertEquals(List.of(), rows());
    }

    @Test
    void onRequestAlwaysWithMorePerks() {
        game.services().modCommands().run("today");
        assertEquals(List.of("Mayor Aatrox + Finnegan", "Now half-price slayer quests, Harvest Feast all term", "+20 Magic Find"), rows());
        frame();
    }

    /** The card has room for about 45 letters in a row at the usual size. */
    @Test
    void everyPerkIsKnownAndShort() {
        var all = Stream.concat(ElectionReadings.BORROWED.values().stream().flatMap(List::stream),
                Stream.of("Volume Trading", "Stock Exchange", "Shopping Spree", "Sweet Benevolence", "Extra Event",
                        "A Time for Giving", "Chivalrous Carnival", "TURBO MINIONS!!!", "QUAD TAXES!!!", "DOUBLE MOBS HP!!!",
                        "MOAR SKILLZ!!!", "Perkpocalypse", "Statspocalypse", "Jerrypocalypse")).distinct().toList();
        for (String perk : all) {
            if (perk.equals("Long Term Investment")) continue;
            var term = new TermNews.Standing("", "", List.of(perk), List.of(perk), true);
            assertEquals(1, term.actions(habit -> false).size(), perk);
            assertTrue(term.actions(habit -> false).getFirst().length() <= 26, perk);
            assertTrue(term.ended(habit -> false).stream().allMatch(text -> text.length() <= 26), perk);
        }
        assertEquals(List.of(), new TermNews.Standing("", "", List.of("Long Term Investment", "Brand New"), List.of(), true)
                .actions(habit -> false));
    }
}
