package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.Painter;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SlayerLevelTest {
    private static final String PROFILE = "Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b16";
    private static final String BOSS = "Revenant Horror IV";
    private static final String UP = "  LVL UP! ➜ Zombie Slayer LVL 8";
    private static final String REWARD = "Reward: 625 Zombie Slayer XP";
    @TempDir Path folder;
    private Instant now = Instant.parse("2026-12-16T12:00:00Z");
    private ReplayHarness harness;
    private List<String> lines;
    private Values values;
    private Settings settings;

    @BeforeEach
    void start() {
        harness = ReplayHarness.withServices(folder, (InstantSource) () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        lines = Lines.of(harness);
        assertFalse(harness.kernel().settings().get(SlayerLevel.ALERT), "off until the player turns it on");
        harness.kernel().settings().set(SlayerLevel.ALERT, true);
        values = harness.kernel().services().get(Values.class);
        settings = harness.kernel().services().get(Settings.class);
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
    }

    @AfterEach
    void healthy() {
        assertTrue(harness.errors().isEmpty(), harness.errors().toString());
    }

    private void sidebar(String... lines) {
        harness.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), Stream.of(lines).map(GameText::of).toList()));
    }

    private void chat(String text) {
        harness.accept(new Facts.Chat(GameText.of(text), false));
    }

    private void zombie(String left) {
        chat("   Zombie Slayer LVL 7 - Next LVL in " + left + " XP!");
    }

    private List<Element> rows() {
        List<Element> rows = new ArrayList<>();
        SlayerLevel.rows(rows, values);
        return rows;
    }

    @Test
    void chatAndRealQuestTime() {
        sidebar("Slayer Quest", BOSS);
        chat("Player: Zombie Slayer LVL 7 - Next LVL in 5 XP!");
        assertTrue(values.get(SlayerLevel.CURRENT).isEmpty());
        zombie("123,456");
        assertEquals(7L, values.get(SlayerLevel.CURRENT).orElseThrow());
        assertEquals(7L, values.get(Id.of("slayer.level.zombie")).orElseThrow());
        assertEquals(123456L, values.get(SlayerLevel.LEFT).orElseThrow());
        assertEquals(276544L, values.get(SlayerLevel.XP).orElseThrow());
        assertEquals(247L, values.get(SlayerLevel.BOSSES).orElseThrow());
        now = now.plusSeconds(60);
        chat("NICE! SLAYER BOSS SLAIN!");
        assertEquals(14820L, values.get(SlayerLevel.ETA).orElseThrow());
        assertEquals(Ui.row("Level 8 in", "~247 bosses · ~4h 7m"), rows().getLast());
        values.publish(io.github.maltenn.skyblockultimate.api.hud.HudWidget.EXPANDED).set(true);
        assertTrue(SlayerTracker.content(values).toString().contains("247 bosses"));
    }

    @Test
    void rewardAfterClearAndExpiry() {
        sidebar("Slayer Quest", BOSS);
        zombie("100,000");
        sidebar();
        now = now.plusSeconds(14);
        zombie("99,375");
        assertEquals(625.0, values.get(SlayerLevel.PER_BOSS).orElseThrow());
        assertEquals(159L, values.get(SlayerLevel.BOSSES).orElseThrow());
        assertTrue(rows().isEmpty());
        now = now.plusSeconds(2);
        zombie("98,875");
        assertTrue(values.get(SlayerLevel.PER_BOSS).isEmpty());
        sidebar("Slayer Quest", BOSS);
        assertEquals(625.0, values.get(SlayerLevel.PER_BOSS).orElseThrow());
    }

    @Test
    void perksAndBonusOnlyApplyUntilMeasured() {
        sidebar("Slayer Quest", BOSS);
        zombie("100,000");
        values.publish(SlayerLevel.AATROX).set(true);
        assertEquals(625.0, values.get(SlayerLevel.PER_BOSS).orElseThrow());
        values.publish(SlayerLevel.AURA).set(true);
        settings.set(SlayerLevel.BONUS, 100L);
        assertEquals(1875.0, values.get(SlayerLevel.PER_BOSS).orElseThrow());
        zombie("99,375");
        zombie("98,875");
        assertEquals(587.5, values.get(SlayerLevel.PER_BOSS).orElseThrow());
    }

    @Test
    void crossLevelInEitherOrder() {
        var up = new ArrayList<Map<String, Object>>();
        harness.services().triggers().listen(Id.of("slayer.level_up"), up::add);
        sidebar("Slayer Quest", BOSS);
        zombie("300");
        chat(UP);
        assertTrue(values.get(SlayerLevel.LEFT).isEmpty());
        chat("Zombie Slayer LVL 8 - Next LVL in 599,800 XP!");
        chat(UP);
        assertEquals(400200L, values.get(SlayerLevel.XP).orElseThrow());
        assertEquals("500.0;1", learned());
        assertEquals(List.of(Map.of("type", "zombie", "level", 8L)), up);
        assertTrue(lines.contains("Zombie Slayer LVL 8!"));
        chat("Wolf Slayer LVL 7 - Next LVL in 1 XP!");
        chat("Wolf Slayer LVL 8 - Next LVL in 599,501 XP!");
        chat("LVL UP! ➜ Wolf Slayer LVL 8");
        assertEquals(2, up.size());
    }

    private String learned() {
        chat(PROFILE);
        return harness.services().trackers().tracker(Id.of("slayer_level")).label("zombie|4").orElseThrow();
    }

    @Test
    void maxClearsPreviousGoal() {
        sidebar("Slayer Quest", "Sven Packmaster IV");
        chat("Wolf Slayer LVL 8 - Next LVL in 5 XP!");
        chat("   Wolf Slayer LVL 9 - LVL MAXED OUT!");
        assertTrue(values.get(SlayerLevel.MAXED).orElseThrow());
        assertTrue(values.get(SlayerLevel.LEFT).isEmpty());
        assertTrue(values.get(SlayerLevel.BOSSES).isEmpty());
        assertEquals(List.of(Ui.row("Slayer level 9", "Max", Tone.SUCCESS)), rows());
    }

    @Test
    void nearOnceAndHudToggle() {
        var near = new ArrayList<Map<String, Object>>();
        harness.services().triggers().listen(Id.of("slayer.level_near"), near::add);
        settings.set(SlayerLevel.NEAR, 3L);
        sidebar("Slayer Quest", BOSS);
        zombie("1,500");
        zombie("1,000");
        assertEquals(List.of(Map.of("type", "zombie", "level", 7L, "bosses", 3L, "tier", 4L)), near);
        assertEquals(List.of("3 bosses to Zombie LVL 8"), lines);
        assertEquals(Ui.row("To slayer level 8", "1,000 XP", Tone.WARNING), rows().getFirst());
        assertEquals(Ui.row("Level 8 in", "~2 bosses", Tone.WARNING), rows().getLast());
        settings.set(SlayerLevel.HUD, false);
        assertTrue(rows().isEmpty());
        assertEquals(1000L, values.get(SlayerLevel.LEFT).orElseThrow());
    }

    @Test
    void silentAlertsStillTrigger() {
        var events = new ArrayList<Map<String, Object>>();
        harness.services().triggers().listen(Id.of("slayer.level_near"), events::add);
        harness.services().triggers().listen(Id.of("slayer.level_up"), events::add);
        settings.set(SlayerLevel.ALERT, false);
        sidebar("Slayer Quest", BOSS);
        zombie("500");
        chat(UP);
        assertEquals(2, events.size());
        assertTrue(harness.alerts().isEmpty());
    }

    @Test
    void inconsistentTotalsAndLongGapsDoNotTeach() {
        sidebar("Slayer Quest", BOSS);
        zombie("110,000");
        zombie("100,000");
        zombie("100,100");
        assertEquals(100100L, values.get(SlayerLevel.LEFT).orElseThrow());
        assertTrue(values.get(SlayerLevel.PERCENT).isEmpty());
        assertTrue(values.get(SlayerLevel.XP).isEmpty());
        assertEquals(500.0, values.get(SlayerLevel.PER_BOSS).orElseThrow());
    }

    @Test
    void lateIdentityRestartAndSwitch() {
        sidebar("Slayer Quest", BOSS);
        zombie("100,000");
        zombie("99,375");
        assertTrue(harness.services().trackers().tracker(Id.of("slayer_level")).label("zombie").isEmpty());
        assertEquals("625.0;1", learned());
        harness.ticks(201);
        healthy();
        start();
        chat(PROFILE);
        sidebar("Slayer Quest", BOSS);
        assertEquals(99375L, values.get(SlayerLevel.LEFT).orElseThrow());
        assertEquals(625.0, values.get(SlayerLevel.PER_BOSS).orElseThrow());
        chat("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b17");
        assertTrue(values.get(SlayerLevel.CURRENT).isEmpty());
        assertTrue(values.get(Id.of("slayer.level.zombie")).isEmpty());
        sidebar("Slayer Quest", BOSS, "1/100 Combat XP");
        assertEquals(500.0, values.get(SlayerLevel.PER_BOSS).orElseThrow());
        chat(PROFILE);
        assertEquals(7L, values.get(Id.of("slayer.level.zombie")).orElseThrow());
    }

    @Test
    void pendingSamplesMergeIntoExistingProfileAndClearOnNameChange() {
        chat(PROFILE);
        sidebar("Slayer Quest", BOSS);
        zombie("100,000");
        zombie("99,375");
        harness.ticks(201);
        healthy();
        start();
        chat("You are playing on profile: Banana");
        sidebar("Slayer Quest", BOSS);
        zombie("99,375");
        zombie("98,875");
        zombie("98,375");
        assertEquals("561.25;3", learned());
        assertEquals(98375L, values.get(SlayerLevel.LEFT).orElseThrow());
        chat("You are playing on profile: Apple");
        assertTrue(values.get(SlayerLevel.CURRENT).isEmpty());
        assertTrue(values.get(SlayerLevel.PER_BOSS).isEmpty());
        assertTrue(values.get(Id.of("slayer.level.zombie")).isEmpty());
    }

    @Test
    void namedTierTooltipFollowsOpenMenuAndMaxedState() {
        var item = new SkyblockItem("BOSS", Optional.empty(), BOSS, List.of(), 1, Optional.empty(),
                "", false, Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
        var tips = harness.services().tooltips();
        zombie("123,456");
        open("Revenant Horror");
        assertEquals(List.of(new TooltipLine("LVL 8 in 247 bosses", TooltipLine.GRAY)), tips.lines(item));
        harness.accept(new Facts.MenuClosed(1));
        assertTrue(tips.lines(item).isEmpty());
        open("Revenant Horror", item(1, "Boss Leveling Rewards", "Max level reached"));
        assertTrue(tips.lines(item).isEmpty());
        assertTrue(values.get(SlayerLevel.MAXED).orElseThrow());
        assertEquals(List.of("Zombie Slayer LVL 9!"), lines);
    }

    private static SlotItem item(int slot, String name, String... lore) {
        return new SlotItem(slot, "minecraft:stone", null, 1, GameText.of(name),
                Stream.of(lore).map(GameText::of).toList());
    }

    private void open(String title, SlotItem... items) {
        harness.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        harness.accept(new Facts.MenuContents(1, List.of(items)));
    }

    private Map<String, Integer> panel() {
        var panels = harness.services().menuPanels();
        var menu = harness.kernel().services().get(SkyblockState.class).menu();
        panels.update(new MenuContents(menu, List.of()), Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
        Map<String, Integer> drawn = new LinkedHashMap<>();
        panels.drawList().replay(new Painter() {
            public void text(String s, float x, float y, TextStyle style, int color, TextShadow shadow) {
                drawn.put(s, color);
            }
            public void fillRect(float x, float y, float w, float h, float radius, int color) {}
            public void strokeRect(float x, float y, float w, float h, float line, float radius, int color) {}
            public void item(String id, float x, float y, float size) {}
            public void pushClip(float x, float y, float w, float h) {}
            public void popClip() {}
            public void pushTransform(float x, float y, float scale) {}
            public void popTransform() {}
        });
        return drawn;
    }

    @Test
    void bossMenuRewardsAndTierComparison() {
        sidebar("Slayer Quest", BOSS);
        open("Revenant Horror", item(1, "Boss Leveling Rewards", "Zombie Slayer XP to LVL 8: 276,544/400,000"),
                item(2, BOSS, REWARD), item(3, "Revenant Horror V", "Requires Combat Level XXV!"));
        assertEquals(7L, values.get(SlayerLevel.CURRENT).orElseThrow());
        assertEquals(276544L, values.get(SlayerLevel.XP).orElseThrow());
        assertEquals(625.0, values.get(SlayerLevel.PER_BOSS).orElseThrow());
        var shown = panel();
        assertTrue(shown.containsKey("Tier IV"), shown.toString());
        assertFalse(shown.containsKey("Tier V"));
        assertEquals(Themes.MODERN.color(Tone.SUCCESS.text()), shown.get("×198 · 9.9M coins"));
        assertEquals(List.of(new TooltipLine("LVL 8 in 198 bosses", TooltipLine.GREEN)),
                harness.services().tooltips().iconLines(List.of(REWARD), false));
        settings.set(SlayerLevel.PANEL, false);
        settings.set(SlayerLevel.TOOLTIP, false);
        harness.ticks(21);
        assertTrue(panel().isEmpty());
        assertTrue(harness.services().tooltips().iconLines(List.of(REWARD), false).isEmpty());
        harness.accept(new Facts.MenuClosed(1));
    }

    @Test
    void liveMenuKeepsItsAmountsOnTheNextLine() {
        // Shape of the menu in a live recording (2026-12-17).
        String[] tier = {"\ue02f Bloodfrenzy", "Reward: 1,500 Wolf Slayer XP", "  + Boss drops"};
        open("Sven Packmaster", item(28, "Boss Leveling Rewards", "Wolf Slayer LVL", "", "Current LVL: 7", "",
                "Wolf Slayer XP to LVL 8:", "                     150,000/400k", "", "Click to view levels!"),
                item(15, "Sven Packmaster V", tier));
        assertEquals(7L, values.get(SlayerLevel.CURRENT).orElseThrow());
        assertEquals(150_000L, values.get(SlayerLevel.XP).orElseThrow());
        assertEquals(250_000L, values.get(SlayerLevel.LEFT).orElseThrow());
        assertTrue(panel().containsKey("Tier V"));
        // The hovered lore still has its icon, the menu's has not.
        assertEquals("LVL 8 in 167 bosses",
                harness.services().tooltips().iconLines(List.of(tier), false).getFirst().text());
        harness.accept(new Facts.MenuClosed(1));
        open("Voidgloom Seraph", item(28, "Boss Leveling Rewards", "Current LVL: 9"));
        assertEquals(9L, values.get(Id.of("slayer.level.enderman")).orElseThrow());
        assertTrue(values.get(SlayerLevel.MAXED).orElseThrow());
    }

    /** docs/game/guides/slayers.md: 4% off once Zombie, Spider and Wolf are all at level VII. */
    @Test
    void threeLinesAtSevenMakeQuestsCheaper() {
        open("Slayer", item(1, "Tarantula Broodfather", "Spider Slayer: LVL 7"), item(2, "Sven Packmaster", "Wolf Slayer: LVL 7"));
        harness.accept(new Facts.MenuClosed(1));
        open("Revenant Horror", item(1, "Boss Leveling Rewards", "Zombie Slayer XP to LVL 7: 50,000/100,000"));
        assertTrue(panel().containsKey("×100 · 5M coins"), panel().toString());
        harness.accept(new Facts.MenuClosed(1));
        open("Revenant Horror", item(1, "Boss Leveling Rewards", "Zombie Slayer XP to LVL 8: 300,000/400,000"));
        assertTrue(panel().containsKey("×200 · 9.6M coins"), panel().toString());
        harness.accept(new Facts.MenuClosed(1));
    }

    @Test
    void withinLevelAndUnrecognisedGoals() {
        open("Revenant Horror", item(1, "Boss Leveling Rewards", "Zombie Slayer XP to LVL 8: 176,544/300,000"));
        assertEquals(276544L, values.get(SlayerLevel.XP).orElseThrow());
        assertEquals(7L, values.get(SlayerLevel.CURRENT).orElseThrow());
        harness.accept(new Facts.MenuClosed(1));
        open("Revenant Horror", item(1, "Boss Leveling Rewards", "Zombie Slayer XP to LVL 8: 100/555"));
        assertEquals(455L, values.get(SlayerLevel.LEFT).orElseThrow());
        assertTrue(values.get(SlayerLevel.XP).isEmpty());
        assertTrue(values.get(SlayerLevel.PERCENT).isEmpty());
    }

    @Test
    void overviewBeforeFirstKillAndRiftPrices() {
        open("Slayer", item(1, "Sven Packmaster", "Wolf Slayer: LVL 3"));
        var overview = panel();
        assertEquals(1, overview.keySet().stream().filter(s -> s.contains("Open a boss to read its XP")).count());
        assertTrue(overview.containsKey("Sven") && overview.containsKey("LVL 3"));
        harness.accept(new Facts.MenuClosed(1));
        values.publish(SlayerLevel.SLASHED).set(true);
        open("Riftstalker Bloodfiend", item(1, "Boss Leveling Rewards", "Vampire Slayer XP to LVL 5: 1,400/2,400"));
        assertEquals(1000L, values.get(SlayerLevel.LEFT).orElseThrow());
        var shown = panel();
        assertEquals(Themes.MODERN.color(Tone.SUCCESS.text()), shown.get("×9 · 31.5k Motes"));
    }
}
