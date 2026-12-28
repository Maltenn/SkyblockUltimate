package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The forest tree through the real wiring, fed with tab lists and chat lines. */
class HotfTest {
    private static final Instant T0 = Instant.parse("2026-12-14T12:00:00Z");

    @TempDir
    Path folder;

    private Instant now = T0;
    private ReplayHarness harness;
    private Values values;

    @BeforeEach
    void start() {
        List<ModuleDescriptor> modules = new GeneratedModule().modules();
        harness = ReplayHarness.withServices(folder, (InstantSource) () -> now, modules.toArray(ModuleDescriptor[]::new));
        values = harness.kernel().services().get(Values.class);
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(new Facts.Location("mini12B", "SKYBLOCK", null, "hub", null));
    }

    private static final String HEART = "Heart of the Forest";
    private static final String FIRST = "Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b16";
    private static final String SECOND = "Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b17";
    private static final String RESET = "Reset your Heart of the Forest! Your Perks and Abilities have been reset.";

    private static SlotItem icon(int index, String name, String... lore) {
        return new SlotItem(index, "minecraft:stone", null, 1, GameText.of(name),
                java.util.Arrays.stream(lore).map(GameText::of).toList());
    }

    private Menu open(String title, SlotItem... icons) {
        harness.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        harness.accept(new Facts.MenuContents(1, List.of(icons)));
        return harness.kernel().services().get(SkyblockState.class).menu().orElseThrow();
    }

    private void tab(String... widgets) {
        List<String> entries = new ArrayList<>(List.of("               Info", "Area: Hub", " Server: mini12B"));
        for (String w : widgets) {
            entries.addAll(List.of(w.split("\n")));
        }
        harness.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, entries.stream().map(GameText::of).toList()));
    }

    private void chat(String text) {
        harness.accept(new Facts.Chat(GameText.of(text), false));
    }

    static String plain(Element element) {
        return switch (element) {
            case Element.Text text -> text.spans().stream().map(Span::text).collect(Collectors.joining());
            case Element.Box box -> plain(box.child());
            case Element.Flow flow -> flow.children().stream().map(HotfTest::plain)
                    .filter(part -> !part.isEmpty()).collect(Collectors.joining(flow.horizontal() ? " " : "\n"));
            default -> "";
        };
    }

    private List<Map<String, Object>> listen(String trigger) {
        List<Map<String, Object>> events = new ArrayList<>();
        harness.services().triggers().listen(Id.of("foraging.hotf_" + trigger), events::add);
        return events;
    }

    @Test
    void pagesAndLateProfile() {
        var changes = listen("ability_changed");
        open(HEART, icon(1, HEART, "Tokens of the Forest: 3", "Tier 4/7", "Forest Whispers: 25,271"),
                icon(2, "Sweep", "Level 2/50", "DISABLED"), icon(3, "Axe Toss", "SELECTED!"),
                icon(4, "Tier 2", "LOCKED"), icon(5, "HotF Locked", "LOCKED"));
        chat(FIRST);
        assertEquals("Axe Toss", changes.getFirst().get("ability"));
        assertEquals("Sweep: 2/50 disabled\nAxe Toss: enabled", values.get(Hotf.PERKS).orElseThrow());
        assertEquals(1L, values.get(Hotf.DISABLED).orElseThrow());
        assertEquals(4L, values.get(Hotf.TIER).orElseThrow());
        assertEquals(25271L, values.get(Hotf.WHISPERS).orElseThrow());
        open(HEART, icon(1, "Reset " + HEART, "- 9 Token of the Forest", "- 114,060 Forest Whispers"),
                icon(2, "Collector", "Level 1/50", "Cost: 9 Forest Whispers"));
        assertEquals(9L, values.get(Hotf.SPENT).orElseThrow());
        assertEquals("Whispers 114,060, Tokens 9", values.get(Hotf.REFUND).orElseThrow());
        assertEquals("Collector", values.get(Hotf.CHEAPEST).orElseThrow());
        assertEquals(2L, values.get(Hotf.AFFORDABLE).orElseThrow());
        assertTrue(values.get(Hotf.SPENT_WHISPERS).isEmpty());
        chat(SECOND);
        assertTrue(values.get(Hotf.PERKS).isEmpty());
        chat(FIRST);
        assertEquals(3L, values.get(Hotf.TOKENS).orElseThrow());
        assertEquals("Axe Toss", values.get(Hotf.ABILITY).orElseThrow());
        harness.services().flush();
        start();
        var alerts = listen("upgrade_affordable");
        open(HEART, icon(1, "Axe Toss", "Click to select!"), icon(2, "Collector", "Level 2/50"));
        chat(FIRST);
        assertTrue(values.get(Hotf.ABILITY).isEmpty());
        assertTrue(values.get(Hotf.WHISPERS).isEmpty());
        assertEquals(16L, values.get(Hotf.CHEAPEST_COST).orElseThrow());
        assertTrue(alerts.isEmpty());
    }

    @Test
    void resetIsAnchoredAndSurvivesLateId() {
        chat(FIRST);
        open(HEART, icon(1, "Sweep", "Level 1/50"));
        var events = listen("reset");
        chat("Player: " + RESET);
        assertTrue(events.isEmpty());
        chat(RESET);
        assertEquals(1, events.size());
        assertTrue(values.get(Hotf.PERKS).isEmpty());
        open(HEART, icon(1, "Sweep", "Level 1/50"));
        harness.services().flush();
        start();
        chat("  You have " + RESET);
        chat(FIRST);
        assertTrue(values.get(Hotf.PERKS).isEmpty());
    }

    @Test
    void balanceEdgesAndCard() {
        var events = listen("upgrade_affordable");
        assertTrue(plain(Hotf.content(values)).contains("Open /hotf"));
        open(HEART, icon(1, "Sweep", "Level 12/50"), icon(2, HEART, "Forest Whispers: 100"));
        assertTrue(Hotf.content(values).toString().contains(Tone.ACCENT.color().toString()), "how far the whispers go");
        tab("Forest Whispers:\n Whispers: 2,744");
        assertEquals(2744L, events.getFirst().get("cost"));
        tab("Forest Whispers: 48,210");
        assertEquals(1, events.size());
        var card = Hotf.content(values);
        assertTrue(plain(card).contains("Whispers 48.2k\nNext perk Sweep for 2.7k"), plain(card));
        assertTrue(card.toString().contains(Tone.SUCCESS.text().toString()));
        tab("Forest Whispers: 2");
        tab("Forest Whispers: 2,744");
        assertEquals(2, events.size());
        open(HEART, icon(3, "Collector", "Level 1/50", "Cost: 9 Forest Whispers"));
        assertEquals(3, events.size());
    }

    @Test
    void roundedTabBalanceIsNotADrop() {
        var events = listen("upgrade_affordable");
        open(HEART, icon(1, "Sweep", "Level 12/50"), icon(2, HEART, "Forest Whispers: 17,543"));
        assertEquals(1, events.size());
        tab("Forest Whispers: 17.5k (+50)");
        assertEquals(1, events.size());
        assertEquals(17543L, values.get(Hotf.WHISPERS).orElseThrow());
        tab("Forest Whispers: 17.4k");
        assertEquals(2, events.size());
        assertEquals(17400L, values.get(Hotf.WHISPERS).orElseThrow());
    }

    @Test
    void priceChangeWarnsAndDropsLearnedSteps() {
        open(HEART, icon(1, "Collector", "Level 1/50", "Cost: 9 Forest Whispers"));
        open(HEART, icon(1, "Collector", "Level 2/50", "Cost: 17 Forest Whispers"));
        assertTrue(values.get(Hotf.COST_MISMATCH).orElseThrow().contains("Collector"));
        assertEquals(17L, values.get(Hotf.CHEAPEST_COST).orElseThrow());
        open(HEART, icon(1, "Collector", "Level 3/50"));
        assertTrue(values.get(Hotf.CHEAPEST_COST).isEmpty());
    }

    @Test
    void decorationsAndPanel() {
        Menu menu = open(HEART, icon(1, "New", "Level 3/10"));
        var overlays = harness.services().slotOverlays();
        var current = Optional.of(menu);
        assertEquals("3", overlays.iconDecoration("New", List.of("Level 3/10"), current).orElseThrow().text().orElseThrow());
        assertEquals("4", overlays.iconDecoration(HEART, List.of("Token of the Forest: 4"), current).orElseThrow().text().orElseThrow());
        assertTrue(overlays.iconDecoration("New", List.of("Level 10"), current).orElseThrow().highlight().isPresent());
        assertTrue(overlays.iconDecoration("New", List.of("DISABLED"), current).orElseThrow().highlight().isPresent());
        assertEquals("off", overlays.iconDecoration("New", List.of("DISABLED"), current).orElseThrow().text().orElseThrow());
        assertTrue(overlays.iconDecoration("New", List.of("LOCKED"), current).isEmpty());
        harness.kernel().services().get(Settings.class).set(Hotf.DISABLED_HIGHLIGHT, false);
        // The slot registry refreshes cached answers once a second.
        for (int i = 0; i < 20; i++) overlays.tick();
        assertTrue(overlays.iconDecoration("New", List.of("DISABLED"), current).isEmpty());
        var plan = HotfCosts.plan(HotfPerk.read("New", List.of("Level 3/10")), Optional.empty());
        assertSame(Element.EMPTY, Hotf.panel(Map.of("New", plan), Map.of(), -1, new java.util.IdentityHashMap<>()), "nothing known");
        assertSame(Element.EMPTY, Hotf.hover(plan, HotfLearn.EMPTY, -1, -1, 10));
        assertTrue(overlays.iconDecoration("New", List.of("Level 3/10"),
                Optional.of(open("Heart of the Mountain"))).isEmpty());
        var layout = new ElementLayout(new FixedWidthMeasurer());
        open(HEART, icon(1, "Collector", "Level 1/50", "Cost: 9 Forest Whispers"));
        var contents = new MenuContents(harness.kernel().services().get(SkyblockState.class).menu(), List.of());
        assertTrue(harness.services().menuPanels().update(contents, Themes.MODERN, layout).height() > 0);
    }

    @Test
    void compactWhispersIgnoreGainAndRejectOverflow() {
        tab("Forest Whispers: 17.5k (+50)");
        assertEquals(17500L, values.get(Hotf.WHISPERS).orElseThrow());
        tab("Forest Whispers: 1.2M");
        assertEquals(1200000L, values.get(Hotf.WHISPERS).orElseThrow());
        tab("Forest Whispers: 2B");
        tab("Forest Whispers: 999999999999B");
        assertEquals(2000000000L, values.get(Hotf.WHISPERS).orElseThrow());
    }

    @Test
    void hoverTellsWhatThePerkCosts() {
        var perk = HotfPerk.read("Sweep", List.of("Level 3/50"));
        var plan = HotfCosts.plan(perk, Optional.empty());
        String card = plain(Hotf.hover(plan, HotfLearn.EMPTY, 1000, -1, 10));
        for (String part : List.of("Sweep", "3/50", "Next level", "Next 10 levels", "To max", "Spent", "You can afford")) {
            assertTrue(card.contains(part), card);
        }
        assertFalse(plain(Hotf.hover(plan, HotfLearn.EMPTY, 0, -1, 10)).contains("You can afford"));
        open(HEART, icon(1, "Collector", "Level 1/50", "Cost: 9 Forest Whispers"), icon(2, "Close"));
        var menu = harness.kernel().services().get(SkyblockState.class).menu().orElseThrow();
        var layout = new ElementLayout(new FixedWidthMeasurer());
        var panels = harness.services().menuPanels();
        assertTrue(panels.hover(menu, menu.item(1).orElseThrow(), false, Themes.MODERN, layout).height() > 0);
        harness.kernel().services().get(Settings.class).set(Hotf.HOVER, false);
        panels.hover(menu, menu.item(2).orElseThrow(), false, Themes.MODERN, layout);
        assertEquals(0, panels.hover(menu, menu.item(1).orElseThrow(), false, Themes.MODERN, layout).height());
    }
}
