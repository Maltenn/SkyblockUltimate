package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.ForgeTime;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.text.PatternOverride;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.item.MenuPanelRegistry;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Plans, rows and layouts of the mountain that stay between two repaints say the same as when all is made anew. */
class HotmKeptTest {
    private static final String APPLE = "00000000-0000-0000-0000-000000000001";
    private static final String PEAR = "00000000-0000-0000-0000-000000000002";
    private static final SlotItem SPEED = icon(1, "Mining Speed", "Level 2/50", "ENABLED");
    private static final SlotItem FORTUNE = icon(2, "Mining Fortune", "Level 1/50", "ENABLED");
    private static final SlotItem MOLE = icon(3, "Mole", "Level 4/200", "ENABLED");

    @TempDir Path folder;
    private final ElementLayout layout = new ElementLayout(new FixedWidthMeasurer());
    private ReplayHarness game;
    private Values values;
    private int clock;

    @BeforeEach
    void start() {
        var features = Set.of("mining.hotm", "mining.hotm_cost", "mining.powder", "mining.forge", "mining.weight");
        var module = new GeneratedModule().modules().getFirst();
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH, new ModuleDescriptor(module.id(), module.dependsOn(),
                module.features().stream().filter(f -> features.contains(f.id().value())).toList()));
        values = game.session().values();
        game.warp("mini1", MiningTab.DWARVEN_MINES, "Apple", APPLE);
        powder(1_000);
        game.accept(new Facts.MenuOpened(1, GameText.of("Heart of the Mountain"), 54));
    }

    @AfterEach
    void healthy() {
        TextPattern.applyRemote(Map.of(), id -> false);
        assertEquals(List.of(), game.errors());
    }

    private static SlotItem icon(int slot, String name, String... lore) {
        return new SlotItem(slot, "minecraft:stone", null, 1, GameText.of(name),
                Arrays.stream(lore).map(GameText::of).toList());
    }

    private void powder(int mithril) {
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of(GameText.of("Info"),
                GameText.of("Powders:"), GameText.of(" Mithril: " + mithril))));
    }

    /** Paints the menu with these icons, checks everything against a fresh reckoning, and returns the panel and the cards. */
    private String paint(SlotItem... icons) {
        SlotItem[] page = Arrays.copyOf(icons, icons.length + 1);
        page[icons.length] = icon(49, "Close", "Ends in " + clock++ + "s");
        game.accept(new Facts.MenuContents(1, List.of(page)));
        Menu menu = game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
        var settings = game.kernel().settings();
        Map<String, HotmCosts.Plan> plans = new LinkedHashMap<>();
        values.get(Hotm.TREE).orElseThrow().perks().values()
                .forEach(perk -> plans.put(HotmCosts.key(perk.name()), HotmCosts.plan(perk)));
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var fresh = new MenuPanelRegistry(thread, (id, during, error) -> {
            throw new AssertionError(error);
        });
        fresh.add(Id.of("test.fresh"), contents -> HotmCost.panel(values, HotmCost.ranked(plans), new java.util.IdentityHashMap<>(),
                plans.isEmpty() ? Element.EMPTY : Ui.chip("Plan for a job", Tone.ACCENT), null));
        fresh.addHover(Id.of("test.fresh"), (open, item, held) -> {
            var plan = plans.get(HotmCosts.key(item.name()));
            return plan == null || !settings.get(HotmCost.TOOLTIP) ? Element.EMPTY
                    : HotmCost.hover(plan, HotmCost.balances(values), settings.get(HotmCost.LEVELS).intValue());
        });
        String expected = draw(fresh, menu);
        String shown = draw(game.services().menuPanels(), menu);
        for (SlotItem icon : icons) {
            expected += hover(fresh, menu, icon.slot());
            shown += hover(game.services().menuPanels(), menu, icon.slot());
        }
        assertEquals(expected, shown);
        return shown;
    }

    private String hover(MenuPanelRegistry panels, Menu menu, int slot) {
        var canvas = new TextCanvas(160, 120);
        // The close button between two perks, as the pointer leaves one for the next.
        panels.hover(menu, menu.item(49).orElseThrow(), false, Themes.MODERN, layout);
        panels.hover(menu, menu.item(slot).orElseThrow(), false, Themes.MODERN, layout);
        panels.hoverDrawList().replay(canvas);
        return canvas.toString();
    }

    private String draw(MenuPanelRegistry panels, Menu menu) {
        var canvas = new TextCanvas(160, 120);
        panels.update(new MenuContents(Optional.of(menu), List.of()), Themes.MODERN, layout);
        panels.drawList().replay(canvas);
        return canvas.toString();
    }

    @Test
    void quickForgeFollowsTheProfileAndTheLastReader() {
        assertTrue(values.get(ForgeTime.QUICK).isEmpty());
        paint(icon(1, "Quick Forge", "Level 0/20", "ENABLED"));
        assertEquals(0L, values.get(ForgeTime.QUICK).orElseThrow());
        assertEquals(1, ForgeTime.of(values).speed());
        paint(icon(1, "Quick Forge", "Level 1/20", "ENABLED"));
        assertEquals(0.895, ForgeTime.of(values).speed(), 1e-9);
        for (String state : List.of("LOCKED", "DISABLED", "ENABLED")) {
            paint(icon(1, "Quick Forge", "Level 20/20", state));
            assertEquals(state.equals("ENABLED") ? 20L : 0L, values.get(ForgeTime.QUICK).orElseThrow());
        }
        turnOff("hotm");
        paint(icon(1, "Quick Forge", "Level 19/20", "ENABLED"));
        assertEquals(0.805, ForgeTime.of(values).speed(), 1e-9);
        game.warp("mini2", MiningTab.DWARVEN_MINES, "Apple", APPLE);
        assertEquals(19L, values.get(ForgeTime.QUICK).orElseThrow());
        game.warp("mini3", MiningTab.DWARVEN_MINES, "Pear", PEAR);
        assertTrue(values.get(ForgeTime.QUICK).isEmpty());
        assertEquals(1, ForgeTime.of(values).speed());
        game.warp("mini4", MiningTab.DWARVEN_MINES, "Apple", APPLE);
        assertEquals(19L, values.get(ForgeTime.QUICK).orElseThrow());
        turnOff("hotm_cost");
        assertEquals(19L, values.get(ForgeTime.QUICK).orElseThrow());
        turnOff("forge");
        assertEquals(19L, values.get(ForgeTime.QUICK).orElseThrow());
        turnOff("weight");
        assertTrue(values.get(ForgeTime.QUICK).isEmpty());
        assertEquals(1, ForgeTime.of(values).speed());
    }

    private void turnOff(String feature) {
        game.kernel().settings().set(Setting.toggle("mining." + feature + ".enabled", true), false);
        game.kernel().features().refresh();
        game.ticks(1);
    }

    @Test
    void thePlansStayWhenThePageMarksAreOff() {
        game.kernel().settings().set(Setting.toggle("mining.hotm.enabled", true), false);
        game.ticks(1);
        paint(SPEED, FORTUNE, MOLE);
        assertEquals("Mining Speed: 2/50 enabled\nMining Fortune: 1/50 enabled\nMole: 4/200 enabled",
                values.get(Hotm.PERKS).orElseThrow());
        game.warp("mini2", MiningTab.DWARVEN_MINES, "Apple", APPLE);
        assertEquals(3, values.get(Hotm.TREE).orElseThrow().perks().size(), "saved for the next visit");
    }

    @Test
    void aPerkFollowsItsLoreAndItsPrice() {
        String first = paint(SPEED, FORTUNE, MOLE);
        assertEquals(first, paint(SPEED, FORTUNE, MOLE));
        assertEquals("Mining Speed: 2/50 enabled\nMining Fortune: 1/50 enabled\nMole: 4/200 enabled",
                values.get(Hotm.PERKS).orElseThrow());
        String higher = paint(icon(1, "Mining Speed", "Level 3/50", "ENABLED"), FORTUNE, MOLE);
        assertNotEquals(first, higher);
        assertEquals("Mining Speed: 3/50 enabled\nMining Fortune: 1/50 enabled\nMole: 4/200 enabled",
                values.get(Hotm.PERKS).orElseThrow());
        assertTrue(values.get(HotmCost.CHEAPEST).orElseThrow().contains("Mining Speed 125 Mithril Powder"));
        // Another price in the lore wins over the documented one, and goes with it.
        String dearer = paint(icon(1, "Mining Speed", "Level 3/50", "Cost: 130 Mithril Powder", "ENABLED"), FORTUNE, MOLE);
        assertTrue(dearer.contains("130 Mithril") && dearer.contains("The game asks another price"), dearer);
        assertTrue(values.get(HotmCost.MISMATCH).orElseThrow().contains("saw 130 Mithril Powder"));
        assertEquals(higher, paint(icon(1, "Mining Speed", "Level 3/50", "ENABLED"), FORTUNE, MOLE));
        assertEquals("?", values.get(HotmCost.MISMATCH).orElseThrow());
        // Another cap than the documented one is not a view of the documented prices.
        String lower = paint(icon(1, "Mining Speed", "Level 1/3", "ENABLED"), FORTUNE, MOLE);
        assertTrue(lower.contains("27 Mithril") && lower.contains("91") && lower.contains("1/3"), lower);
        assertEquals(first, paint(SPEED, FORTUNE, MOLE));
        paint(icon(1, "Mining Speed", "Level 2/50", "DISABLED"), FORTUNE, MOLE);
        assertEquals(1L, values.get(Hotm.DISABLED).orElseThrow());
    }

    @Test
    void rowsFollowPowderSettingsAndGoals() {
        assertTrue(paint(SPEED, FORTUNE, MOLE).contains("1,000"));
        powder(500_000);
        String rich = paint(SPEED, FORTUNE, MOLE);
        assertTrue(rich.contains("500,000") && rich.contains("Next 10") && rich.contains("You can afford"), rich);
        game.kernel().settings().set(HotmCost.LEVELS, 3L);
        String three = paint(SPEED, FORTUNE, MOLE);
        assertTrue(three.contains("Next 3") && !three.contains("Next 10"), three);
        game.kernel().settings().set(HotmCost.TOOLTIP, false);
        String plain = paint(SPEED, FORTUNE, MOLE);
        assertTrue(plain.contains("Cheapest") && !plain.contains("Next 3") && !plain.contains("Spent"), plain);
        game.kernel().settings().set(HotmCost.TOOLTIP, true);
        assertEquals(three, paint(SPEED, FORTUNE, MOLE));
        assertFalse(three.contains("Pin"), three);
        game.services().modCommands().run("perk Mining Speed");
        String pinned = paint(SPEED, FORTUNE, MOLE);
        assertTrue(pinned.contains("Mining Speed 3") && !pinned.contains("/sbu perk"), pinned);
        assertTrue(paint(icon(1, "Mining Speed", "Level 3/50", "ENABLED"), FORTUNE, MOLE).contains("Mining Speed 4"));
        game.services().modCommands().run("perk clear Mithril");
        assertEquals(three, paint(SPEED, FORTUNE, MOLE));
    }

    @Test
    void aCorrectedPatternMakesNewPlans() {
        var rank = icon(1, "Mining Speed", "Level 2/50", "Rank 7/50", "ENABLED");
        String before = paint(rank, FORTUNE);
        var rejected = TextPattern.applyRemote(Map.of(HotmPerk.LEVEL.key(), new PatternOverride(
                "Rank (?<level>\\d+)(?:/(?<max>\\d+))?", List.of("Rank 7/50"))), id -> false);
        assertTrue(rejected.isEmpty(), rejected.toString());
        assertNotEquals(before, paint(rank));
        assertTrue(values.get(Hotm.PERKS).orElseThrow().contains("Mining Speed: 7/50 enabled"));
        TextPattern.applyRemote(Map.of(), id -> false);
        assertEquals(before, paint(rank, FORTUNE));
    }

    @Test
    void aWarpKeepsThePlansAndAnotherProfileHasItsOwn() {
        var mithril = ValueKey.of("mining.hotm_spent_mithril", Long.class);
        String apple = paint(SPEED, FORTUNE, MOLE);
        String cheapest = values.get(HotmCost.CHEAPEST).orElseThrow();
        game.warp("mini2", MiningTab.CRYSTAL_HOLLOWS, "Apple", APPLE);
        assertEquals(cheapest, values.get(HotmCost.CHEAPEST).orElseThrow());
        powder(1_000);
        game.accept(new Facts.MenuOpened(1, GameText.of("Heart of the Mountain"), 54));
        assertEquals(apple, paint(SPEED, FORTUNE, MOLE));
        game.warp("mini3", MiningTab.DWARVEN_MINES, "Pear", PEAR);
        assertEquals("?", values.get(HotmCost.CHEAPEST).orElseThrow());
        assertTrue(values.get(mithril).isEmpty());
        game.accept(new Facts.MenuOpened(1, GameText.of("Heart of the Mountain"), 54));
        paint(FORTUNE);
        assertEquals("Mining Fortune 28 Mithril Powder", values.get(HotmCost.CHEAPEST).orElseThrow());
        game.accept(new Facts.Chat(GameText.of(
                "Reset your Heart of the Mountain! Your Perks and Abilities have been reset."), false));
        assertEquals("?", values.get(HotmCost.CHEAPEST).orElseThrow());
    }
}
