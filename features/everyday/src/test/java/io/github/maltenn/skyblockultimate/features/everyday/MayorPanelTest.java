package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.Election.Candidate;
import io.github.maltenn.skyblockultimate.api.skyblock.Election.Minister;
import io.github.maltenn.skyblockultimate.api.skyblock.Election.Perk;
import io.github.maltenn.skyblockultimate.api.skyblock.Election.Snapshot;
import io.github.maltenn.skyblockultimate.api.skyblock.Election.Term;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MayorPanelTest {
    @TempDir Path folder;
    private final Term term = Term.at(SkyblockCalendar.startOfDay(255L * 372 + 88));
    private final List<String> fired = new ArrayList<>();
    private Instant now;
    private ReplayHarness game;

    private void start(Instant when) {
        now = when;
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.services().triggers().listenAll((id, fields) -> {
            if (!id.value().startsWith("event.")) {
                fired.add(id.value());
            }
        });
        assertEquals(0L, game.kernel().settings().get(MayorPanel.SOON_MINUTES), "no card around an election without asking");
        game.kernel().settings().set(MayorPanel.SOON_MINUTES, 5L);
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
    }

    private void move(Instant instant) {
        now = instant;
        game.ticks(20);
    }

    private Object value(String id) {
        return game.session().values().get(Id.of(id)).orElseThrow();
    }

    private void incumbent(String name) {
        Term current = Term.at(now);
        game.election(Optional.of(new Snapshot(name, "key", List.of(new Perk("New Perk!!", "")),
                name.equals("Jerry") ? Optional.empty() : Optional.of(new Minister("Paul", new Perk("EZPZ", ""))),
                current.year(), now, List.of(new Candidate("Marina", "", List.of(), 3),
                new Candidate("Jerry", "", List.of(), 1)), current.open(now))));
    }

    @AfterEach
    void noErrors() {
        if (game != null) {
            assertEquals(List.of(), game.errors());
        }
    }

    @Test
    void predictsSpecialElectionYears() {
        assertEquals("", MayorPanel.special(552), "Scorpius can no longer run");
        assertEquals("Derpy", MayorPanel.special(536));
        assertEquals("Jerry", MayorPanel.special(544));
        assertEquals("", MayorPanel.special(545));
        // Live recording 2026-12-17, in Year 532: "Upcoming Special Mayor..." names Derpy the "Year 537 Candidate".
        assertEquals("Derpy · Year 537", MayorPanel.nextSpecial(532));
        assertEquals("Derpy · Year 537", MayorPanel.nextSpecial(536));
        assertEquals("Jerry · Year 545", MayorPanel.nextSpecial(537));
    }

    @Test
    void theFeastRunsAllYearWithGrandFeast() {
        start(term.start().plusSeconds(60));
        var feast = io.github.maltenn.skyblockultimate.api.time.SkyblockEvent.HARVEST_FEAST;
        assertEquals(false, value("event.harvest_feast.active"));
        game.election(Optional.of(new Snapshot("Finnegan", "key", List.of(new Perk("Grand Feast", "")),
                Optional.empty(), Term.at(now).year(), now, List.of(), false)));
        move(now.plusSeconds(1));
        move(now.plusSeconds(1));
        assertEquals(true, value("event.harvest_feast.active"));
        assertEquals(0L, value(EventTimers.secondsKey(feast).id().value()));
    }

    /** In Finnegan's six hours Jerry has his other perks, but the feast keeps its dates. */
    @Test
    void jerryNeverBringsTheGrandFeast() {
        start(term.start().plusSeconds(60));
        incumbent("Jerry");
        calendar("Perkpocalypse: Finnegan");
        move(now.plusSeconds(1));
        assertEquals(true, value("mayor.perk.goated.active"));
        assertEquals(false, value("mayor.perk.grand_feast.active"));
        assertEquals(false, value("event.harvest_feast.active"));
    }

    private static Candidate stands(String name, String asMinister, String... perks) {
        return new Candidate(name, "", Arrays.stream(perks).map(p -> new Perk(p, "")).toList(), 1,
                asMinister.isEmpty() ? Optional.empty() : Optional.of(new Perk(asMinister, "")));
    }

    private static String second(Candidate first, Candidate next) {
        return ElectionReadings.second(List.of(new ElectionReadings.Share(first.name(), 50),
                new ElectionReadings.Share(next.name(), 30)), List.of(first, next));
    }

    /** docs/game/guides/mayors.md: second place brings the perk with the star, and none beside a special mayor. */
    @Test
    void whatSecondPlaceBrings() {
        var paul = stands("Paul", "EZPZ", "Marauder", "EZPZ");
        assertEquals("EZPZ", second(stands("Diaz", "Stock Exchange", "Shopping Spree", "Stock Exchange"), paul));
        assertEquals("EZPZ, stands again", second(stands("Diaz", "Stock Exchange", "Long Term Investment"), paul));
        assertEquals("", second(stands("Derpy", "", "QUAD TAXES!!!"), paul));
        assertEquals("", second(paul, stands("Derpy", "", "QUAD TAXES!!!")));
        assertEquals("", second(paul, stands("Cole", "", "Molten Forge")), "not marked in the data");
        assertEquals("", ElectionReadings.second(List.of(new ElectionReadings.Share("Paul", 100)), List.of(paul)));
    }

    /** The tab list shows whole percent: with the same number twice, nobody knows who is second. */
    @Test
    void aTieForSecondPlaceNamesNoPerk() {
        var diaz = stands("Diaz", "Stock Exchange", "Shopping Spree");
        var paul = stands("Paul", "EZPZ", "Marauder", "EZPZ");
        var cole = stands("Cole", "Molten Forge", "Prospection", "Molten Forge");
        var ballot = List.of(diaz, paul, cole);
        assertEquals("EZPZ", ElectionReadings.second(shares("Diaz", 61, "Paul", 26, "Cole", 7), ballot));
        assertEquals("", ElectionReadings.second(shares("Diaz", 61, "Cole", 13, "Paul", 13), ballot));
        assertEquals("", ElectionReadings.second(shares("Diaz", 40, "Paul", 40, "Cole", 7), ballot));
    }

    private static List<ElectionReadings.Share> shares(String a, double first, String b, double next, String c, double last) {
        return List.of(new ElectionReadings.Share(a, first), new ElectionReadings.Share(b, next),
                new ElectionReadings.Share(c, last));
    }

    @Test
    void tabOverridesVotesAndDisappearingWidgetRestoresThem() {
        start(term.end().minusSeconds(60));
        incumbent("Cole");
        assertEquals("Jerry", value("election.special_candidate"));
        assertEquals("Marina", value("election.leader"));
        assertEquals(75.0, value("election.leader_percent"));
        assertEquals(true, value("mayor.perk.ezpz.active"));
        assertEquals(true, value("mayor.perk.new_perk.active"));
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of(GameText.of("Info"),
                GameText.of("Election:"), GameText.of(" Jerry: ||||| (65%)"),
                GameText.of(" Marina: 35.0%"), GameText.of(" Invalid: 120%"))));
        assertEquals("Jerry", value("election.leader"));
        assertEquals(65.0, value("election.leader_percent"));
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of(GameText.of("Info"))));
        assertEquals("Marina", value("election.leader"));
        assertTrue(fired.isEmpty());
    }

    @Test
    void triggersOnceAndComparesAcrossUnknownHandover() {
        start(term.opens().minusSeconds(1));
        incumbent("Cole");
        assertTrue(fired.isEmpty());
        move(term.opens());
        assertEquals(true, value("election.happening"));
        move(term.end().minusSeconds(300));
        move(term.end().minusSeconds(1));
        move(term.end());
        assertEquals(false, value("mayor.known"));
        assertEquals(false, value("mayor.perk.ezpz.active"));
        assertEquals(257L, value("election.year"));
        assertTrue(game.session().values().get(Id.of("election.leader")).isEmpty());
        game.election(Optional.empty());
        incumbent("Jerry");
        incumbent("Jerry");
        assertEquals(List.of("election.opened", "election.closing_soon", "election.closed",
                "mayor.changed", "minister.changed"), fired);
    }

    @Test
    void soonMinutesZeroKeepsTheCardOffTheIdleHud() {
        start(term.opens().minusSeconds(1));
        incumbent("Cole");
        game.kernel().settings().set(MayorPanel.SOON_MINUTES, 0L);
        move(term.opens());
        assertEquals(false, value("election.happening"), "the booth just opened, but 0 minutes");
        game.kernel().settings().set(MayorPanel.SOON_MINUTES, 5L);
        move(term.opens().plusSeconds(10));
        assertEquals(true, value("election.happening"), "5 minutes: the opening shows");
        move(term.opens().plusSeconds(301));
        assertEquals(false, value("election.happening"), "after the window it leaves");
    }

    private void calendar(String... lines) {
        game.accept(new Facts.MenuOpened(1, GameText.of("Calendar and Events"), 54));
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(12, "minecraft:player_head", null, 1,
                GameText.of("Mayor Jerry"), List.of(lines).stream().map(GameText::of).toList()))));
        game.accept(new Facts.MenuClosed(1));
    }

    @Test
    void lateResponseUsesOnlyThisStepsLoreAndDoesNotWakeAnIdleCard() {
        start(term.start().plusSeconds(1000));
        calendar("Perkpocalypse: Marina");
        assertEquals("", value("mayor.jerry_mayor"));
        incumbent("Jerry");
        assertEquals("Marina", value("mayor.jerry_mayor"));
        assertEquals(false, value("election.happening"));
        assertTrue(game.hud().previewSize(Id.of("everyday.mayor")).width() > 0);
        assertTrue(fired.isEmpty());
    }

    @Test
    void borrowedMayorSurvivesAWarpButNotItsStep() {
        start(term.start().plusSeconds(1000));
        incumbent("Jerry");
        calendar("Perkpocalypse: Diana");
        game.warp("mini2", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        assertEquals("Diana", value("mayor.jerry_mayor"));
        assertEquals(true, value("mayor.perk.sharing_is_caring.active"));
        now = term.start().plusSeconds(21600);
        game.warp("mini3", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        assertEquals("", value("mayor.jerry_mayor"));
        assertEquals(false, value("mayor.perk.sharing_is_caring.active"));
    }

    /** SBO 08c04dd: a "no" we cannot know would switch the Diana helpers off in the middle of the ritual. */
    @Test
    void theRitualIsUnknownRatherThanOff() {
        start(term.start().plusSeconds(1000));
        Id ritual = Id.of("mayor.perk.mythological_ritual.active");
        assertTrue(game.session().values().get(ritual).isEmpty(), "no election data yet");
        incumbent("Jerry");
        assertTrue(game.session().values().get(ritual).isEmpty(), "the data never says what Jerry borrowed");
        calendar("Perkpocalypse: Paul");
        assertEquals(false, value(ritual.value()));
        move(term.start().plusSeconds(21600));
        assertTrue(game.session().values().get(ritual).isEmpty());
        calendar("Perkpocalypse: Diana");
        assertEquals(true, value(ritual.value()));
        incumbent("Cole");
        assertEquals(false, value(ritual.value()));
    }

    @Test
    void jerryStepsForgetLoreAndFinalStepIsOnlyFourHours() {
        start(term.start().plusSeconds(21599));
        incumbent("Jerry");
        assertEquals(1L, value("mayor.jerry_seconds"));
        calendar("Perkpocalypse Perks:", "", "Mining Fiesta");
        assertEquals("Cole", value("mayor.jerry_mayor"));
        assertEquals(true, value("mayor.perk.mining_fiesta.active"));
        move(term.start().plusSeconds(21600));
        assertEquals(List.of("mayor.jerry_rotated"), fired);
        assertEquals(21600L, value("mayor.jerry_seconds"));
        assertEquals("", value("mayor.jerry_mayor"));
        assertEquals(false, value("mayor.perk.mining_fiesta.active"));
        calendar("Current Mayor: Paul");
        assertEquals("Paul", value("mayor.jerry_mayor"));
        move(term.start().plusSeconds(20 * 21600));
        assertEquals(14400L, value("mayor.jerry_seconds"));
        move(term.end().minusSeconds(1));
        assertEquals(1L, value("mayor.jerry_seconds"));
        move(term.end());
        assertEquals(2, fired.stream().filter("mayor.jerry_rotated"::equals).count());
    }
}
