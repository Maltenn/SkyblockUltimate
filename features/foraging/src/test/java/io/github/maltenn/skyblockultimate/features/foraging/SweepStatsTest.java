package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.alert.ClientOutput;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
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

class SweepStatsTest {
    private static final String HEADER = "Sweep Details: 100∮ Sweep";
    private static final String TREE = "  Fig Tree Toughness: 7 12.8 Logs";
    private static final String STYLE = "  Wrong Style: -50% Sweep 6.4 Logs Trunk first!";
    private static final String THROW = "  Axe throw: -50% Sweep 6.4 Logs";
    private static final String A = "Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b16";
    private static final String B = "Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b17";
    private ReplayHarness game;
    private Instant now = Instant.EPOCH;
    private Values values;
    private Settings settings;
    private final List<String> chat = new ArrayList<>();
    private final List<Alerts.Sound> sounds = new ArrayList<>();

    @BeforeEach
    void start(@TempDir Path folder) {
        // Isolate the feature so tests can supply the optional perk publisher.
        var modules = new GeneratedModule().modules().stream().map(m -> new ModuleDescriptor(m.id(),
                m.dependsOn(), m.features().stream().filter(f -> f.id().equals(Id.of("foraging.sweep"))).toList()));
        game = ReplayHarness.withServices(folder, () -> now, modules.toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        game.services().alerts().setOutput(new ClientOutput() {
            @Override public void chat(String text) { chat.add(text); }
            @Override public void sound(Alerts.Sound sound) { sounds.add(sound); }
        });
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("galatea");
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void location(String island) {
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, island, null));
    }

    private void lines(String... lines) {
        for (String line : lines) game.accept(new Facts.Chat(GameText.of(line), false));
    }

    private void tab(String amount) {
        game.accept(new Facts.TabList(GameText.of(""), GameText.of(""),
                List.of(GameText.of("Info"), GameText.of("Stats:"), GameText.of(" Sweep: ∮" + amount))));
    }

    private void advance(int seconds) {
        now = now.plusSeconds(seconds);
        game.ticks(20);
    }

    private List<Map<String, Object>> listen(String suffix) {
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("foraging.sweep_" + suffix), events::add);
        return events;
    }

    private List<Element> rows() {
        return ((Element.Flow) ((Element.Box) SweepStats.content(values)).child()).children();
    }

    @Test
    void lotteryNeedsAnAxeAndAnActiveOrStaleReading() {
        lines(HEADER, TREE, STYLE, "done");
        var show = values.publish(Lottery.SHOW);
        var state = values.publish(Lottery.STATE);
        var here = values.publish(Lottery.HERE);
        values.publish(Lottery.LEFT).set(742L);
        values.publish(Lottery.LABEL).set("+50 Fig Fortune");
        show.set(true);
        here.set(true);
        state.set("active");
        assertFalse(rows().toString().contains("Lottery"));
        values.publish(SkyblockValues.HELD_ITEM).set(new SkyblockItem("AXE", Optional.empty(), "Axe", List.of(),
                1, Optional.empty(), "AXE", false, Optional.empty(), 0, 0, false, Map.of(), Map.of(),
                List.of(), Optional.empty(), Map.of()));
        assertTrue(rows().contains(Ui.row("Lottery", "+50 Fig Fortune · 12m 22s left", Tone.SUCCESS)));
        here.set(false);
        assertTrue(rows().contains(Ui.row("Lottery", "+50 Fig Fortune · 12m 22s left", Tone.NEUTRAL)));
        state.set("stale");
        assertTrue(rows().contains(Ui.row("Lottery", "New day, open /hotf", Tone.NEUTRAL)));
        show.set(false);
        assertFalse(rows().toString().contains("Lottery"));
    }

    @Test
    void resultsSessionsAndHud() {
        var swings = listen("swing");
        var wrong = listen("wrong_style");
        var shown = new java.util.ArrayList<Object>();
        values.observe(Id.of("sbu.alert.line"), line -> line.ifPresent(shown::add));
        lines(HEADER, TREE, STYLE);
        advance(1);
        assertEquals(100, values.get(SweepStats.SWEEP).orElseThrow());
        assertEquals("fig", values.get(SweepStats.TREE).orElseThrow());
        assertEquals(7, values.get(SweepStats.TOUGHNESS).orElseThrow());
        assertEquals(12.8, values.get(SweepStats.LOGS_BASE).orElseThrow());
        assertEquals(6.4, values.get(SweepStats.LOGS).orElseThrow());
        assertEquals("style", values.get(SweepStats.PENALTY).orElseThrow());
        assertEquals("Trunk first!", values.get(SweepStats.TIP).orElseThrow());
        assertEquals(6.4, wrong.getFirst().get("lost"));
        assertEquals("Wrong style: Trunk first!", values.get(Id.of("sbu.alert.line")).orElseThrow());
        assertTrue(rows().contains(Ui.row("Fig", "6.4 of 12.8 logs", Tone.DANGER)));
        assertTrue(rows().contains(Ui.row("Logs per swing", "Fig 12.8 · Mangrove about 6.9", Tone.WARNING)));
        lines(HEADER, TREE, THROW, "done");
        assertTrue(rows().contains(Ui.row("Fig", "6.4 of 12.8 logs", Tone.WARNING)));
        lines(HEADER, TREE, STYLE, "done");
        assertEquals(List.of("Wrong style: Trunk first!"), shown);
        advance(3);
        game.ticks(40); // the first line has gone
        lines(HEADER, TREE, STYLE, "done", HEADER, TREE, "done");
        assertEquals(2, shown.size());
        assertEquals(List.of(), sounds);
        assertTrue(rows().contains(Ui.row("Fig", "12.8 of 12.8 logs", Tone.SUCCESS)));
        assertEquals(5, swings.size());
        assertEquals(20L, values.get(SweepStats.CLEAN_PERCENT).orElseThrow());
        assertEquals(1L, values.get(SweepStats.THROWS).orElseThrow());
        assertEquals(3L, values.get(SweepStats.STYLE_MISSES).orElseThrow());
        assertEquals(25.6, values.get(SweepStats.LOGS_LOST).orElseThrow());
        assertEquals(7.68, values.get(SweepStats.LOGS_AVG).orElseThrow(), .001);
        advance(10);
        assertEquals(Element.EMPTY, SweepStats.content(values));
        values.publish(SkyblockValues.HELD_ITEM).set(new SkyblockItem("AXE", Optional.empty(), "Axe", List.of(),
                1, Optional.empty(), "AXE", false, Optional.empty(), 0, 0, false, Map.of(), Map.of(),
                List.of(), Optional.empty(), Map.of()));
        assertFalse(rows().contains(Ui.row("Fig", "12.8 of 12.8 logs", Tone.SUCCESS)));
    }

    @Test
    void tabPriorityAndChanges() {
        var changed = listen("changed");
        assertTrue(values.get(SweepStats.SWEEP).isEmpty());
        assertTrue(values.get(SweepStats.EXPECTED_FIG).isEmpty());
        assertTrue(rows().contains(Ui.hint("Turn on Sweep under Stats in /tablist")));
        tab("100.5");
        assertEquals("tab", values.get(SweepStats.SOURCE).orElseThrow());
        assertEquals(SweepCurve.expected("fig", 100.5).orElseThrow(), values.get(SweepStats.EXPECTED_FIG).orElseThrow());
        lines(HEADER, TREE, "done");
        assertEquals(12.8, values.get(SweepStats.EXPECTED_FIG).orElseThrow());
        tab("101");
        assertEquals("details", values.get(SweepStats.SOURCE).orElseThrow());
        assertTrue(changed.isEmpty());
        tab("103");
        assertEquals(103, values.get(SweepStats.SWEEP).orElseThrow());
        tab("106");
        assertEquals(1, changed.size());
        advance(5);
        tab("1,204");
        assertEquals(2, changed.size());
        assertEquals(106.0, changed.getLast().get("previous"));
        lines(HEADER, TREE, "done");
        advance(3);
        tab("100.5");
        assertEquals("tab", values.get(SweepStats.SOURCE).orElseThrow());
    }

    @Test
    void tabDuringBlockDoesNotLoseBestOrOverrideLaterHeader() {
        lines(HEADER, TREE);
        tab("80");
        advance(1);
        assertEquals(80, values.get(SweepStats.SWEEP).orElseThrow());
        assertEquals(100, values.get(SweepStats.BEST).orElseThrow());
        lines(HEADER, TREE, "done");
        assertEquals("details", values.get(SweepStats.SOURCE).orElseThrow());
    }

    @Test
    void tickDetectsExternalSessionReset() {
        lines(HEADER, TREE, "done", A);
        assertEquals(1L, values.get(SweepStats.SWINGS).orElseThrow());
        game.kernel().services().get(Trackers.class).tracker(Id.of("foraging_sweep")).resetSession();
        game.ticks(1);
        assertEquals(0L, values.get(SweepStats.SWINGS).orElseThrow());
    }

    @Test
    void profileAndEarlyReadings() {
        lines(HEADER, TREE, "done", A);
        assertEquals(1L, values.get(SweepStats.SWINGS).orElseThrow());
        assertEquals(100, values.get(SweepStats.BEST).orElseThrow());
        lines(B);
        assertTrue(values.get(SweepStats.BEST).isEmpty());
        tab("150");
        assertEquals(150, values.get(SweepStats.BEST).orElseThrow());
        assertFalse(values.get(SweepStats.CURVE).orElseThrow().contains("mismatch"));
        var changed = listen("changed");
        lines(A);
        assertEquals(100, values.get(SweepStats.BEST).orElseThrow());
        assertTrue(values.get(SweepStats.SWEEP).isEmpty());
        tab("100");
        assertTrue(changed.isEmpty());
        assertEquals(12.8, values.get(SweepStats.EXPECTED_FIG).orElseThrow());
    }

    @Test
    void travelAndLow() {
        var low = listen("too_low");
        String start = "Sweep Details: 10 Sweep";
        String tree = " Mangrove Tree Toughness: 50 0 Logs";
        lines(start, tree, "done", start, tree, "done");
        assertEquals(1, low.size());
        location("garden");
        assertTrue(values.get(SweepStats.TREE).isEmpty());
        assertEquals(2L, values.get(SweepStats.SWINGS).orElseThrow());
        lines(start, tree, "done");
        assertEquals(2, low.size());
        location("mining_3");
        lines(HEADER, TREE, "done");
        assertTrue(values.get(SweepStats.SWEEP).isEmpty());
    }

    @Test
    void compact() {
        var filter = game.services().chatFilter();
        for (String line : List.of(HEADER, TREE, STYLE)) assertTrue(filter.decide(line).keeps());
        settings.set(SweepStats.COMPACT_CHAT, true);
        for (String line : List.of(HEADER, TREE, STYLE)) assertTrue(filter.decide(line).hide());
        assertTrue(filter.decide("User: " + HEADER).keeps());
        lines(HEADER, TREE, STYLE, "done");
        assertEquals(1, chat.size());
        assertTrue(chat.getFirst().contains("Sweep 100 · Fig 6.4 logs · wrong style −50%"));
    }

    @Test
    void menuAndPublishedPerk() {
        lines(A);
        game.accept(new Facts.MenuOpened(1, GameText.of("Heart of the Forest"), 54));
        var item = new SlotItem(10, "minecraft:book", null, 1, GameText.of("Sweep"),
                List.of(GameText.of("Level 2/50 (+1)")));
        game.accept(new Facts.MenuContents(1, List.of(item)));
        assertEquals(2L, values.get(SweepStats.HOTF).orElseThrow());
        var perks = values.publish(SweepStats.PERKS);
        perks.set("Sweep: 13/50 enabled");
        game.accept(new Facts.MenuContents(1, List.of(item)));
        assertEquals(13L, values.get(SweepStats.HOTF).orElseThrow());
        assertEquals(3375L, values.get(SweepStats.HOTF_NEXT_COST).orElseThrow());
        perks.set("Sweep: 20/20 enabled");
        assertTrue(values.get(SweepStats.HOTF_NEXT_COST).isEmpty());
        perks.set("Sweep: 50/50 enabled");
        assertTrue(values.get(SweepStats.HOTF_NEXT_COST).isEmpty());
    }

    @Test
    void privateIconInStatsAndFormattedChat() {
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of(
                GameText.of("Info"), GameText.of("Stats:"), GameText.of(" Sweep: \uE0231,204.5 (+10)"))));
        assertEquals(1204.5, values.get(SweepStats.SWEEP).orElseThrow());
        game.accept(new Facts.Chat(new GameText("Sweep Details: 442.76∮ Sweep",
                "§6Sweep Details: §r§2442.76∮ Sweep"), false));
        game.accept(new Facts.Chat(new GameText("  Fig Tree Toughness: 3.5 18.19 Logs",
                "  §r§7Fig Tree Toughness: §r§63.5 §r§818.19 Logs"), false));
        advance(1);
        assertEquals(442.76, values.get(SweepStats.SWEEP).orElseThrow());
        assertEquals(18.19, values.get(SweepStats.LOGS).orElseThrow());
    }
}
