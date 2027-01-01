package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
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

/** The mining module through the real wiring, fed with tab lists and chat lines. */
class MiningTest {
    private static final ValueKey<String> LINE = ValueKey.of("sbu.alert.line", String.class);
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
        harness.accept(new Facts.Location("mini12B", "SKYBLOCK", null, MiningTab.DWARVEN_MINES, null));
    }

    private static final String HEART = "Heart of the Mountain";
    private static final String FIRST = "Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b16";
    private static final String SECOND = "Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b17";
    private static final String RESET = "Reset your Heart of the Mountain! Your Perks and Abilities have been reset.";

    private static SlotItem icon(int index, String name, String... lore) {
        return new SlotItem(index, "minecraft:stone", null, 1, GameText.of(name),
                java.util.Arrays.stream(lore).map(GameText::of).toList());
    }

    private Menu open(String title, SlotItem... icons) {
        harness.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        harness.accept(new Facts.MenuContents(1, List.of(icons)));
        return harness.kernel().services().get(SkyblockState.class).menu().orElseThrow();
    }

    @Test
    void perkProgressUsesActualPriceMeasuredRateAndFreshGainsOnly() {
        chat(FIRST);
        var commands = harness.services().modCommands();
        assertEquals("Open /hotm once, then pin a perk: /sbu perk mole", commands.run("perk mole").text());
        open(HEART, icon(1, "Mole", "Level 46/200", "Cost: 12,500 Gemstone Powder"));
        assertTrue(commands.run("perk").text().startsWith("Pin a perk"));
        assertTrue(commands.run("perk zzz").text().startsWith("No perk called \"zzz\""));
        assertTrue(commands.run("perk clear").text().startsWith("Which one?"));
        assertEquals("No perk is pinned for Mithril Powder", commands.run("perk clear mithril").text());
        assertEquals(List.of("perk Mole"), commands.suggest("perk mo"));
        tab("Powders:\n Gemstone: 100");
        assertTrue(commands.run("perk mole").text().contains("Mole 47"));
        assertFalse(plain(MiningHud.content(values)).contains("Mole"));
        tab("Powders:\n Gemstone: 200");
        String first = plain(MiningHud.content(values));
        assertTrue(first.contains("Mole 47 12k left"), first);
        assertFalse(first.contains("~"));
        later(30);
        assertFalse(plain(MiningHud.content(values)).contains("Mole"));
        tab("Powders:\n Gemstone: 500");
        String measured = plain(MiningHud.content(values));
        assertTrue(measured.contains("Mole 47 12k left · ~"), measured);
        tab("Powders:\n Gemstone: 50");
        assertFalse(plain(MiningHud.content(values)).contains("Mole"));
        tab("Powders:\n Gemstone: 12,500");
        assertEquals("You can afford Mole 47", line());
        assertFalse(plain(MiningHud.content(values)).contains("Mole"));
        later(5);
        tab("Powders:\n Gemstone: 13,000");
        assertEquals("", line());
    }

    private String line() {
        return values.get(io.github.maltenn.skyblockultimate.api.value.ValueKey.of("sbu.alert.line", String.class))
                .orElse("");
    }

    @Test
    void coveredAtPinAndWarpIsMenuOnlyThenUpgradeMovesAndMaxEndsGoal() {
        chat(FIRST);
        tab("Powders:\n Mithril: 27");
        Menu menu = open(HEART, icon(1, "Mining Speed", "Level 1/3"));
        assertTrue(harness.services().modCommands().run("perk Mining Speed").text().contains("Ready"));
        assertTrue(plain(HotmCost.panel(values, List.of(), new java.util.IdentityHashMap<>())).contains("Mining Speed 2 Ready"));
        assertEquals("", line());
        harness.warp("mini12B", "crystal_hollows", "Apple", FIRST.substring(12));
        tab("Powders:\n Mithril: 40");
        assertEquals("", line());
        var key = Powder.Type.MITHRIL.goal();
        assertEquals(2, values.get(key).orElseThrow().level());
        open(HEART, icon(1, "Mining Speed", "Level 2/3"));
        assertEquals(64, values.get(key).orElseThrow().price());
        tab("Powders:\n Mithril: 13");
        tab("Powders:\n Mithril: 64");
        assertEquals("You can afford Mining Speed 3", line());
        open(HEART, icon(1, "Mining Speed", "Level 3"));
        assertTrue(values.get(key).isEmpty());
        open(HEART, icon(1, "Mining Speed", "Level 1/3"));
        assertTrue(values.get(key).isEmpty());
    }

    @Test
    void coreChangesPowderWithoutOverwritingAnotherPin() {
        chat(FIRST);
        open(HEART, icon(1, HotmCosts.CORE, "Level 2/10"));
        var commands = harness.services().modCommands();
        commands.run("perk " + HotmCosts.CORE);
        assertEquals(100_000, values.get(Powder.Type.MITHRIL.goal()).orElseThrow().price());
        open(HEART, icon(1, HotmCosts.CORE, "Level 3/10"), icon(2, "Surveyor", "Level 1/20"));
        assertTrue(values.get(Powder.Type.MITHRIL.goal()).isEmpty());
        assertEquals(200_000, values.get(Powder.Type.GEMSTONE.goal()).orElseThrow().price());
        commands.run("perk Surveyor");
        open(HEART, icon(1, HotmCosts.CORE, "Level 7/10"));
        assertTrue(values.get(Powder.Type.GEMSTONE.goal()).isEmpty());
        assertEquals("Surveyor", values.get(Powder.Type.GLACITE.goal()).orElseThrow().name());
    }

    @Test
    void goalsReplacePerCurrencyAndIgnoreDamagedProfileLabels() {
        chat(FIRST);
        open(HEART, icon(1, "Mining Speed", "Level 1/50"), icon(2, "Mining Fortune", "Level 1/50"),
                icon(3, "Mole", "Level 1/200"));
        var commands = harness.services().modCommands();
        commands.run("perk Mining Speed");
        commands.run("perk Mining Fortune");
        commands.run("perk Mole");
        var key = Powder.Type.MITHRIL.goal();
        assertEquals("Mining Fortune", values.get(key).orElseThrow().name());
        assertTrue(values.get(Powder.Type.GEMSTONE.goal()).isPresent());
        tab("Powders:\n Mithril: 10");
        chat(SECOND);
        assertTrue(values.get(key).isEmpty());
        assertTrue(values.get(Powder.Type.MITHRIL.amount()).isEmpty());
        tab("Powders:\n Mithril: 100");
        chat(FIRST);
        tab("Powders:\n Mithril: 90");
        assertEquals("", line());
        assertEquals("Mining Fortune", values.get(key).orElseThrow().name());
        commands.run("perk clear gemstone");
        assertTrue(values.get(Powder.Type.GEMSTONE.goal()).isEmpty());
        harness.services().trackers().tracker(Id.of("mining.hotm_cost")).setLabel("mithril", "broken");
        harness.warp("mini12B", "mining_3", "Apple", FIRST.substring(12));
        assertTrue(values.get(key).isEmpty());
    }

    @Test
    void hotmUsesLoreCapsExplicitStatesAndActualNextCost() {
        tab("Powders:\n Mithril: 1,500");
        Menu menu = open(HEART,
                icon(1, "Mining Speed", "Level 2/4", "ENABLED", "Cost", "  1,234 Mithril Powder"),
                icon(2, "Mole", "Level 8/25", "DISABLED", "Cost: 50 Gemstone Powder"),
                icon(3, "Professional", "Level 0/140", "Requires Tier 4"),
                icon(4, "New Perk", "Level 9"),
                icon(5, "Pickobulus", "Click to select!"),
                icon(6, "Tier 9", "Requires Tier 8"));
        assertEquals("Mining Speed: 2/4 enabled\nMole: 8/25 disabled\nProfessional: 0/140 locked\n"
                + "New Perk: 9/9 unknown\nPickobulus: disabled", values.get(Hotm.PERKS).orElseThrow());
        assertEquals(Optional.of(2L), values.get(Hotm.DISABLED));
        var plans = values.get(Hotm.TREE).orElseThrow().perks().values().stream()
                .collect(Collectors.toMap(HotmPerk::name, HotmCosts::plan));
        String panel = plain(HotmCost.panel(values, HotmCost.ranked(plans), new java.util.IdentityHashMap<>()));
        var layout = new ElementLayout(new FixedWidthMeasurer());
        assertTrue(harness.services().menuPanels().update(new MenuContents(Optional.of(menu), List.of()),
                Themes.MODERN, layout).height() > 0);
        assertTrue(panel.contains("Mithril Powder 1,500"), panel);
        assertTrue(panel.contains("Mining Speed 1,234 Mithril") && panel.contains("Mole 50 Gemstone"), panel);
        assertFalse(panel.contains("New Perk") || panel.contains("Pickobulus"), panel);
        String speed = plain(HotmCost.hover(plans.get("Mining Speed"), HotmCost.balances(values), 10));
        assertTrue(speed.contains("To max 1,359"), speed); // lore + 5 cubed
        assertTrue(speed.contains("You can afford 2 levels"), speed);
        assertTrue(plain(HotmCost.hover(plans.get("Mole"), Map.of(), 10)).contains("To max 10,005"));
        assertEquals(53, HotmCosts.plan(HotmPerk.read("Efficient Miner", List.of("Level 1/3"))).toMax()); // 17 + 36
    }

    @Test
    void hotmDecoratesOnlyTheTreeOnAnyIsland() {
        harness.accept(new Facts.Location("mini12B", "SKYBLOCK", null, "hub", null));
        var overlays = harness.services().slotOverlays();
        var menu = Optional.of(open(HEART, icon(1, HEART, "Token of the Mountain: 4")));
        var heart = overlays.iconDecoration(HEART, List.of("Token of the Mountain: 4"), menu).orElseThrow();
        assertEquals(Optional.of("4"), heart.text());
        assertEquals(0x55FFFF, heart.textRgb());
        var red = overlays.iconDecoration("Mole", List.of("Level 4/10", "DISABLED"), menu).orElseThrow();
        assertEquals(Optional.of("off"), red.text());
        assertEquals(0xFFFF55, red.textRgb());
        assertEquals(0x66FF5555, red.highlight().orElseThrow());
        for (String rank : List.of("Level 7", "Level 7/7")) {
            var green = overlays.iconDecoration("New", List.of(rank), menu).orElseThrow();
            assertTrue(green.text().isEmpty());
            assertEquals(0x6655FF55, green.highlight().orElseThrow());
        }
        assertTrue(overlays.iconDecoration("New", List.of("Level 0/30"), menu).isEmpty());
        harness.kernel().services().get(Settings.class).set(Hotm.DISABLED_HIGHLIGHT, false);
        assertTrue(overlays.iconDecoration("New", List.of("DISABLED"), menu).isEmpty());
        Menu other = open("Heart of the Forest", icon(1, HEART, "Token of the Mountain: 8"));
        assertTrue(overlays.iconDecoration("Mole", List.of("Level 4/10"), Optional.of(other)).isEmpty());
        assertEquals(Optional.of(4L), values.get(Hotm.TOKENS));
    }

    @Test
    void hotmLateIdCannotOverrideAnExplicitlyUnselectedAbility() {
        chat(FIRST);
        open(HEART, icon(1, "Pickobulus", "SELECTED"), tier(0, 7, false), tier(9, 6, true));
        harness.services().flush();
        start();
        open(HEART, icon(1, "Pickobulus", "Click to select!"));
        chat(FIRST);
        assertTrue(values.get(Hotm.ABILITY).isEmpty());
        assertEquals(Optional.of(6L), values.get(Hotm.TIER));
        assertEquals(Optional.of(1L), values.get(Hotm.DISABLED));
    }

    @Test
    void hotmDoesNotResurrectASaveAfterResetBeforeIdentification() {
        chat(FIRST);
        open(HEART, icon(1, "Pickobulus", "SELECTED"));
        harness.services().flush();
        start();
        chat(RESET);
        open(HEART, icon(1, HEART, "Token of the Mountain: 7"));
        chat(FIRST);
        assertTrue(values.get(Hotm.ABILITY).isEmpty());
        assertTrue(values.get(Hotm.PERKS).isEmpty());
        assertEquals(Optional.of(7L), values.get(Hotm.TOKENS));
        chat(SECOND);
        chat(FIRST);
        assertTrue(values.get(Hotm.ABILITY).isEmpty());
    }

    @Test
    void hotmAttachesLateSwitchesProfilesAndPersistsReset() {
        List<Map<String, Object>> changes = new ArrayList<>();
        harness.services().triggers().listen(Id.of("mining.hotm_ability_changed"), changes::add);
        open(HEART, tier(0, 8, false), tier(9, 7, true), icon(1, HEART, "Token of the Mountain: 3", "Tokens Spent: 12"),
                icon(2, "Pickobulus", "SELECTED"), icon(3, "Mole", "Level 4/20", "DISABLED"));
        assertEquals(Optional.of("Pickobulus"), values.get(PickaxeAbility.ABILITY));
        assertTrue(values.get(PickaxeAbility.LEFT).isEmpty());
        chat(FIRST);
        open(HEART, icon(2, "Pickobulus", "SELECTED"));
        assertEquals(List.of(Map.of("ability", "Pickobulus")), changes);
        open(HEART, icon(2, "Pickobulus", "Click to select!"), icon(3, "Sheer Force", "SELECTED"));
        assertEquals(Map.of("ability", "Sheer Force"), changes.getLast());
        assertEquals(Optional.of("Sheer Force"), values.get(PickaxeAbility.ABILITY));
        tab("Pickaxe Ability:\n Mining Speed Boost: 34s");
        assertEquals(Optional.of("Mining Speed Boost"), values.get(PickaxeAbility.ABILITY));
        chat(SECOND);
        assertTrue(values.get(Hotm.ABILITY).isEmpty());
        assertTrue(values.get(Hotm.PERKS).isEmpty());
        open(HEART, icon(4, "Reset " + HEART, "  - 6 Token of the Mountain"));
        assertEquals(Optional.of(6L), values.get(Hotm.SPENT));
        chat(FIRST);
        assertEquals(Optional.of("Sheer Force"), values.get(Hotm.ABILITY));
        assertEquals(Optional.of(7L), values.get(Hotm.TIER));
        assertEquals(Optional.of(3L), values.get(Hotm.TOKENS));
        assertEquals(Optional.of(12L), values.get(Hotm.SPENT));
        assertEquals(Optional.of(2L), values.get(Hotm.DISABLED));
        assertEquals(2, changes.size());
        List<Map<String, Object>> resets = new ArrayList<>();
        harness.services().triggers().listen(Id.of("mining.hotm_reset"), resets::add);
        chat(RESET);
        assertEquals(1, resets.size());
        chat(SECOND);
        assertEquals(Optional.of(6L), values.get(Hotm.SPENT));
        chat(FIRST);
        assertTrue(values.get(Hotm.TOKENS).isEmpty());
        assertTrue(values.get(Hotm.PERKS).isEmpty());
        assertTrue(values.get(Hotm.ABILITY).isEmpty());
    }

    /** The icon of a tier as recorded on 2026-12-30: the tier in progress is locked as well. */
    private static SlotItem tier(int index, int n, boolean reached) {
        return icon(index, "Tier " + n, "Rewards", "+2 Token of the Mountain", "", reached ? "UNLOCKED" : "LOCKED");
    }

    @Test
    void hotmTierIsTheBorderBetweenTheTierIcons() {
        chat(FIRST);
        open(HEART, icon(49, HEART, "Token of the Mountain: 0"), tier(0, 10, false), tier(9, 9, true), tier(18, 8, true));
        assertEquals(Optional.of(9L), values.get(Hotm.TIER));
        open(HEART, icon(49, HEART, "Token of the Mountain: 0"), tier(0, 5, true), tier(9, 4, true));
        assertEquals(Optional.of(9L), values.get(Hotm.TIER), "the lower half says nothing new");
        chat(RESET);
        assertEquals(Optional.of(9L), values.get(Hotm.TIER), "a reset leaves the tier");
        open(HEART, tier(0, 10, true), tier(9, 9, true));
        assertEquals(Optional.of(10L), values.get(Hotm.TIER));
    }

    @Test
    void hotmTierFollowsFromTheTokensOnTheLowerHalf() {
        chat(FIRST);
        open(HEART, icon(49, HEART, "Token of the Mountain: 0"), tier(0, 7, true), tier(9, 6, true));
        assertTrue(values.get(Hotm.TIER).isEmpty(), "at least 7 is no tier yet");
        // The recorded tree: 21 tokens with the Core at level 9 is tier 9.
        open(HEART, icon(49, HEART, "Token of the Mountain: 0"), tier(0, 7, true), tier(9, 6, true),
                icon(22, "Core of the Mountain", "Level 9/10"),
                icon(52, "Reset " + HEART, "You will be reimbursed with:", "  - 21 Token of the Mountain"));
        assertEquals(Optional.of(9L), values.get(Hotm.TIER));
    }

    private SlotItem[] tree(int tier, int free, String... unlocked) {
        List<String> open = List.of(unlocked);
        List<SlotItem> icons = new ArrayList<>(List.of(icon(49, HEART, "Token of the Mountain: " + free)));
        int slot = 60;
        for (String perk : HotmTree.all().keySet()) {
            if (open.contains(perk)) {
                icons.add(HotmCosts.RULES.containsKey(perk) ? icon(slot++, perk, "Level 1/50", "Cost", "300 Mithril Powder", "ENABLED")
                        : icon(slot++, perk, "ENABLED"));
            } else {
                icons.add(icon(slot++, perk, "Level 1/50", "Cost", "1 Token of the Mountain",
                        HotmTree.row(perk) > tier ? "Requires Tier " + HotmTree.row(perk) : "Click to unlock!"));
            }
        }
        for (int n = 1; n <= 10; n++) icons.add(tier(110 + n, n, n <= tier));
        return icons.toArray(SlotItem[]::new);
    }

    @Test
    void theTreeIsPlannedForTheJobThePlayerPicks() {
        chat(FIRST);
        var settings = harness.kernel().services().get(Settings.class);
        open(HEART, tree(4, 2, "Mining Speed", "Mining Fortune", "Efficient Miner", "Mole", "Quick Forge"));
        assertEquals(Optional.of(4L), values.get(Hotm.TIER));
        assertEquals(List.of("Professional", "Gem Lover"), HotmCost.advice(HotmTree.Job.GEMSTONES, values).orElseThrow().unlock());
        // The seventh token sits in Quick Forge, so the way to Front Loaded waits for a reset.
        assertEquals(List.of("Seasoned Mineman"), HotmCost.advice(HotmTree.Job.GEMSTONES, values).orElseThrow().missing());
        // Mithril Powder wants Pickobulus, two steps away: both tokens go there.
        assertEquals(List.of("Titanium Insanium", "Pickobulus"), HotmCost.advice(HotmTree.Job.MITHRIL, values).orElseThrow().unlock());
        var overlays = harness.services().slotOverlays();
        var menu = harness.kernel().services().get(SkyblockState.class).menu().orElseThrow();
        var professional = menu.item("Professional").orElseThrow();
        assertTrue(overlays.menuSlotDecoration(professional, menu).isEmpty(), "nothing before a job is picked");
        settings.set(HotmCost.JOB, "gemstones");
        assertEquals(0xFF55FF55, overlays.menuSlotDecoration(professional, menu).orElseThrow().outline().orElseThrow());
        assertTrue(overlays.menuSlotDecoration(menu.item("Pickobulus").orElseThrow(), menu).isEmpty());
        assertEquals("tunnels", HotmCost.nextJob("gemstones"));
        assertEquals("none", HotmCost.nextJob("mineshafts"));
    }

    @Test
    void noPlanBeforeTheWholeTreeWasSeen() {
        chat(FIRST);
        var all = tree(4, 2, "Mining Speed");
        open(HEART, java.util.Arrays.stream(all).filter(i -> !i.name().plain().equals("Mole")).toArray(SlotItem[]::new));
        assertTrue(HotmCost.advice(HotmTree.Job.GEMSTONES, values).isEmpty());
        open(HEART, all);
        var advice = HotmCost.advice(HotmTree.Job.GEMSTONES, values).orElseThrow();
        assertEquals(3, advice.plan().size(), "three tokens in all: " + advice);
    }

    private void sidebar(String... lines) {
        harness.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                java.util.Arrays.stream(lines).map(GameText::of).toList()));
    }

    @Test
    void coldReadsBothGlyphsAndForgetsMissingLines() {
        sidebar("Cold: -15❄");
        assertEquals(Optional.of(15L), values.get(Cold.LEVEL));
        sidebar("Cold: -3 ❅");
        assertEquals(Optional.of(3L), values.get(Cold.LEVEL));
        sidebar(" Cold : 12 ❄ ");
        assertEquals(Optional.of(12L), values.get(Cold.LEVEL));
        sidebar("Purse: 10");
        assertEquals(Optional.of(0L), values.get(Cold.LEVEL));
        sidebar("Cold: -12❄");
        assertEquals(Optional.of(0L), values.get(Cold.LEVEL));
        later(1);
        sidebar("Cold: 101❄", "Cold: --3❅", "Cold: 34", "Not Cold: 88❄");
        assertEquals(Optional.of(0L), values.get(Cold.LEVEL));
        sidebar("Cold: -15");
        assertEquals(Optional.of(15L), values.get(Cold.LEVEL));
        sidebar("Cold:100❄");
        assertEquals(Optional.of(100L), values.get(Cold.LEVEL));
    }

    @Test
    void baseCampClearsColdEvenIfTheOldLineIsStillPresent() {
        sidebar("Cold: -60❄");
        sidebar("⏣ Dwarven Base Camp", "Cold: -60❄");
        assertEquals(Optional.of(0L), values.get(Cold.LEVEL));
    }

    @Test
    void chatResetsIgnoreTheOldSidebarForOneSecond() {
        List<Map<String, Object>> resets = new ArrayList<>();
        harness.services().triggers().listen(Id.of("mining.cold_reset"), resets::add);
        sidebar("Cold: -40❄");
        chat("The warmth of the campfire reduced your ❄ Cold to 0!");
        now = now.plusMillis(999);
        sidebar("Cold: -41❄");
        assertEquals(Optional.of(0L), values.get(Cold.LEVEL));
        now = now.plusMillis(1);
        sidebar("Cold: -1❄");
        assertEquals(Optional.of(1L), values.get(Cold.LEVEL));
        chat(" ☠ You froze to death.");
        assertEquals(Optional.of(0L), values.get(Cold.LEVEL));
        assertEquals(2, resets.size());
    }

    @Test
    void coldRearmsOnlyCrossingsAboveTheDrop() {
        List<Map<String, Object>> warnings = new ArrayList<>();
        harness.services().triggers().listen(Id.of("mining.cold_warning"), warnings::add);
        sidebar("Cold: -50❄");
        sidebar("Cold: -76❄");
        sidebar("Cold: -77❄");
        sidebar("Cold: -74❄");
        sidebar("Cold: -75❄");
        sidebar("Cold: -90❄");
        assertEquals(List.of(50L, 75L, 75L, 90L), warnings.stream().map(w -> w.get("threshold")).toList());
        assertEquals(76L, warnings.get(1).get("level"));
        // Only the last level takes the middle of the screen; the ones before are a line and a ping.
        assertEquals(List.of("sound PING", "sound PING", "sound PING", "title Cold 90/100", "sound WARNING"),
                harness.alerts());
        assertEquals("Cold 75/100", values.get(LINE).orElseThrow());
    }

    @Test
    void mineshaftResetsAndUsesTheHighestConfiguredWarning() {
        sidebar("Cold: -42❄");
        harness.accept(new Facts.Location("mini13B", "SKYBLOCK", null, MiningTab.MINESHAFT, null));
        assertEquals(Optional.of(0L), values.get(Cold.LEVEL));
        harness.kernel().services().get(Settings.class).set(Cold.THRESHOLDS, "30, 10, bad, 10");
        List<Map<String, Object>> warnings = new ArrayList<>();
        harness.services().triggers().listen(Id.of("mining.cold_warning"), warnings::add);
        later(1);
        sidebar("Cold: -31❅");
        assertEquals(List.of(10L, 30L), warnings.stream().map(w -> w.get("threshold")).toList());
        assertEquals(List.of("title Cold 31/100 · Leave the mineshaft!", "sound WARNING"), harness.alerts());
    }

    @Test
    void coldOnTheSafariCountsOnlyInItsIcyBiome() {
        var biome = new String[] {"hypixel:icy"};
        harness.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.of(new Vec3(0, 70, 0)); }
            @Override public Optional<String> biome() { return Optional.ofNullable(biome[0]); }
        });
        sidebar("Cold: -20❄");
        harness.warp("mini7S", "safari", "Apple", FIRST.substring(12));
        assertEquals(Optional.of(0L), values.get(Cold.LEVEL));
        assertEquals("", plain(MiningHud.content(values)));
        later(2);
        sidebar("Cold: -92❄");
        assertEquals("Cold 92/100", plain(MiningHud.content(values)));
        assertEquals(List.of("title Cold 92/100", "sound WARNING"), harness.alerts());
        biome[0] = "hypixel:forest";
        later(1);
        assertEquals(Optional.of(0L), values.get(Cold.LEVEL), "the line can stay on the sidebar after leaving");
        later(2);
        sidebar("Cold: -93❄");
        assertEquals(Optional.of(0L), values.get(Cold.LEVEL));
        biome[0] = "hypixel:icy_caves";
        later(1);
        assertEquals(Optional.of(93L), values.get(Cold.LEVEL));
        biome[0] = null;
        later(1);
        assertEquals(Optional.of(93L), values.get(Cold.LEVEL), "an unknown biome leaves it to the sidebar");
        harness.warp("mini8", "hub", "Apple", FIRST.substring(12));
        assertTrue(values.get(Cold.LEVEL).isEmpty());
    }

    @Test
    void freezeEstimateUsesRecentRisesAndStopsOnCoolingOrStalling() {
        sidebar("Cold: -60❄");
        later(10);
        sidebar("Cold: -76❄");
        later(15);
        sidebar("Cold: -79❄");
        later(5);
        sidebar("Cold: -79❄", "Purse: 1");
        later(1);
        sidebar("Cold: -80❄");
        assertEquals(Optional.of(105L), values.get(Cold.LEFT));
        later(5);
        assertEquals("Cold 80/100 · freezes in ~1m 40s", plain(MiningHud.content(values)));
        sidebar("Cold: -60❄");
        assertTrue(values.get(Cold.LEFT).isEmpty());
        later(4);
        sidebar("Cold: -61❄");
        assertEquals(Optional.of(156L), values.get(Cold.LEFT));
        later(15);
        assertTrue(values.get(Cold.LEFT).isEmpty());
    }

    @Test
    void nucleusOnMiningCard() {
        harness.accept(new Facts.Location("mini21A", "SKYBLOCK", null, MiningTab.CRYSTAL_HOLLOWS, null));
        tab("Crystals:\n Jade: ✔ Placed\n Amethyst: ✔ Found");
        String card = plain(MiningHud.content(values));
        assertTrue(card.contains("Nucleus crystals 2/5"), card);
        assertTrue(card.contains("Missing crystals Amber · Sapphire · Topaz"), card);
    }

    private void tab(String... widgets) {
        List<String> entries = new ArrayList<>(List.of("               Info", "Area: Dwarven Mines", " Server: mini12B"));
        for (String w : widgets) {
            entries.addAll(List.of(w.split("\n")));
        }
        harness.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, entries.stream().map(GameText::of).toList()));
    }

    private void chat(String text) {
        harness.accept(new Facts.Chat(GameText.of(text), false));
    }

    private void later(long seconds) {
        now = now.plusSeconds(seconds);
        harness.ticks((int) Math.min(seconds * 20, 400));
    }

    static String plain(Element element) {
        return switch (element) {
            case Element.Text text -> text.spans().stream().map(Span::text).collect(Collectors.joining());
            case Element.Box box -> plain(box.child());
            case Element.Flow flow -> flow.children().stream().map(MiningTest::plain)
                    .filter(part -> !part.isEmpty()).collect(Collectors.joining(flow.horizontal() ? " " : "\n"));
            default -> "";
        };
    }

    @Test
    void commissionsWithTimeLeftAndADoneAlert() {
        List<Map<String, Object>> fired = new ArrayList<>();
        harness.services().triggers().listen(Id.of("mining.commission_done"), fired::add);
        tab("Commissions:\n Goblin Slayer: 40%\n Mithril Miner: 90%");
        assertEquals(Optional.of("Goblin Slayer: 40%\nMithril Miner: 90%"), values.get(Commissions.LIST));
        later(30);
        tab("Commissions:\n Goblin Slayer: 55%\n Mithril Miner: DONE");
        assertEquals(Optional.of("Goblin Slayer: 55% ~1m 30s\nMithril Miner: DONE"), values.get(Commissions.LIST));
        assertEquals(Optional.of(1L), values.get(Commissions.DONE));
        assertEquals(Optional.of(1L), values.get(Commissions.SESSION));
        assertEquals(List.of("title Mithril Miner done", "sound BELL"), harness.alerts());
        assertEquals(List.of(Map.of("name", "Mithril Miner")), fired);
        // claimed: a new commission takes the slot and starts its own pace
        tab("Commissions:\n Goblin Slayer: 60%\n Titanium Miner: 0%");
        assertEquals(Optional.of(0L), values.get(Commissions.DONE));
        assertTrue(values.get(Commissions.LIST).orElseThrow().endsWith("Titanium Miner: 0%"));
    }

    @Test
    void powderCountsOnlyGains() {
        tab("Powders:\n Mithril: 1,000\n Gemstone: 2.5k");
        later(60);
        tab("Powders:\n Mithril: 1,500\n Gemstone: 2.5k");
        tab("Powders:\n Mithril: 200\n Gemstone: 2.5k"); // spent in the Heart of the Mountain
        later(10);
        assertEquals(Optional.of(200L), values.get(Powder.Type.MITHRIL.amount()));
        assertEquals(Optional.of(500L), values.get(Powder.Type.MITHRIL.session()));
        assertEquals(Optional.of(2_500L), values.get(Powder.Type.GEMSTONE.amount()));
        assertEquals(Optional.empty(), values.get(Powder.Type.GLACITE.amount()));
    }

    @Test
    void powderGivenBackByAResetIsNoGain() {
        tab("Powders:\n Mithril: 1,000\n Glacite: 10");
        later(60);
        tab("Powders:\n Mithril: 1,500\n Glacite: 10");
        chat(RESET);
        tab("Powders:\n Mithril: 5,001,500\n Glacite: 10");
        later(3);
        tab("Powders:\n Mithril: 5,001,500\n Glacite: 900,010");
        assertEquals(Optional.of(500L), values.get(Powder.Type.MITHRIL.session()));
        assertEquals(Optional.of(0L), values.get(Powder.Type.GLACITE.session()));
        assertEquals(Optional.of(5_001_500L), values.get(Powder.Type.MITHRIL.amount()));
        later(60);
        tab("Powders:\n Mithril: 5,001,600\n Glacite: 900,010");
        assertEquals(Optional.of(600L), values.get(Powder.Type.MITHRIL.session()));
    }

    @Test
    void hiddenChestRowDoesNotSubscribeToCounts() {
        List<String> reads = new ArrayList<>();
        ValueReader reader = new ValueReader() {
            @Override
            public <T> Optional<T> get(io.github.maltenn.skyblockultimate.api.value.ValueKey<T> key) {
                if (key.equals(TreasureChests.OPEN)) reads.add("open");
                if (key.equals(Commissions.PER_HOUR)) reads.add("rate");
                if (key.equals(Commissions.SESSION)) return Optional.of(key.type().cast(1L));
                return Optional.empty();
            }
        };
        MiningHud.content(reader);
        assertEquals(List.of("rate"), reads);
    }

    @Test
    void emptyForgeClearsCountdownAndResumesAfterRefill() {
        tab("Forges:\n 1) Refined Diamond: 1m 30s");
        tab("Forges:\n 1) EMPTY");
        later(100);
        assertEquals(Optional.of(""), values.get(Forge.SLOTS));
        assertEquals(Optional.of(0L), values.get(Forge.READY));
        assertTrue(values.get(Forge.NEXT).isEmpty());
        tab("Forges:\n 1) Refined Diamond: 1m 30s");
        later(10);
        assertEquals(Optional.of(80L), values.get(Forge.NEXT));
    }

    @Test
    void forgeCountsDownAlertsOnceAndRemembers() {
        tab("Forges:\n 1) Refined Diamond: 1m 30s\n 2) EMPTY\n 3) Refined Mithril: Ready!");
        assertEquals(Optional.of("Refined Diamond: 1m 30s\nRefined Mithril: Ready"), values.get(Forge.SLOTS));
        assertEquals(List.of("title Refined Mithril ready", "sound BELL"), harness.alerts());
        assertEquals(Optional.of(90L), values.get(Forge.NEXT));
        later(100);
        assertEquals(Optional.of(2L), values.get(Forge.READY));
        assertEquals("title Refined Diamond ready", harness.alerts().get(2));
        String saved = harness.kernel().services().get(Settings.class).get(Forge.SAVED);
        assertEquals(2, Forge.decode(saved).size());
        assertTrue(Forge.decode(saved).values().stream().allMatch(Forge.Slot::alerted));
        // the same reading again does not alert again
        int before = harness.alerts().size();
        tab("Forges:\n 1) Refined Diamond: Ready!\n 3) Refined Mithril: Ready!");
        assertEquals(before, harness.alerts().size());
    }

    /** Bejeweled Handles take 30 seconds: the next one ends close to the last, and is still another one. */
    @Test
    void theSameShortItemAgainIsANewProcess() {
        tab("Forges:\n 1) Bejeweled Handle: 30s");
        later(30);
        tab("Forges:\n 1) Bejeweled Handle: 1s"); // the tab list may lag behind our own clock
        tab("Forges:\n 1) Bejeweled Handle: Ready!");
        assertEquals(1, handles());
        later(10);
        tab("Forges:\n 1) Bejeweled Handle: 29s");
        assertEquals(Optional.of("Bejeweled Handle: 29s"), values.get(Forge.SLOTS));
        assertEquals(Optional.of(0L), values.get(Forge.READY));
        later(29);
        tab("Forges:\n 1) Bejeweled Handle: Ready!");
        assertEquals(2, handles());
    }

    private long handles() {
        return harness.alerts().stream().filter("title Bejeweled Handle ready"::equals).count();
    }

    @Test
    void forgeSlotsBelongToTheirProfile() {
        String first = "Profile ID: 00000000-0000-0000-0000-000000000001";
        chat("You are playing on profile: Apple");
        chat(first);
        tab("Forges:\n 1) Refined Diamond: 5m\n 2) Refined Mithril: 1m 30s");
        chat("You are playing on profile: Banana");
        assertEquals(Optional.of(""), values.get(Forge.SLOTS));
        tab("Info");
        chat("Profile ID: 00000000-0000-0000-0000-000000000002");
        later(100);
        assertEquals(Optional.of(""), values.get(Forge.SLOTS));
        assertFalse(harness.alerts().contains("title Refined Mithril ready"));
        tab("Forges:\n 1) Titanium: 2h");
        chat("You are playing on profile: Apple");
        tab("Info");
        chat(first);
        assertEquals(Optional.of("Refined Diamond: 3m 20s\nRefined Mithril: Ready"), values.get(Forge.SLOTS));
        assertTrue(harness.alerts().contains("title Refined Mithril ready"));
    }

    @Test
    void endedEventDoesNotStayWhenItsChatLineWasMissed() {
        chat("⚑ The 2X Powder event starts in 20 seconds!");
        later(60);
        assertEquals(Optional.empty(), values.get(MiningEvents.SOON));
        chat("GOBLIN RAID STARTED!");
        tab("Mining Event: Goblin Raid\nEnds in: 4m 30s");
        assertEquals(Optional.of("Goblin Raid"), values.get(MiningEvents.EVENT));
        later(10);
        tab("Mining Event: Not announced");
        assertEquals(Optional.empty(), values.get(MiningEvents.EVENT));
        assertEquals(Optional.empty(), values.get(MiningEvents.ELAPSED));
        chat("GONE WITH THE WIND STARTED!");
        tab("Event:\n Mining Event: Gone with the Wind\n Ends in: 19m 30s");
        assertTrue(values.get(MiningEvents.EVENT).isPresent());
        later(10);
        tab("Event:\n Mining Event: Raffle\n Ends in: 2m");
        assertEquals(Optional.of("Raffle"), values.get(MiningEvents.EVENT));
        assertEquals(Optional.of(120L), values.get(MiningEvents.LEFT));
        tab("Info");
        chat("MITHRIL GOURMAND STARTED!");
        later(590);
        assertTrue(values.get(MiningEvents.EVENT).isPresent());
        later(30);
        assertEquals(Optional.empty(), values.get(MiningEvents.EVENT));
    }

    /** Nothing in chat says what runs already when you join, or after a warp. */
    @Test
    void anEventThatRunsWhenYouJoinIsKnownFromTheTabList() {
        var fired = new ArrayList<Map<String, Object>>();
        harness.services().triggers().listen(Id.of("mining.event"), fired::add);
        tab("Event:\n Mining Event: Gone with the Wind\n Ends in: 12m 30s");
        assertEquals(Optional.of("Gone With The Wind"), values.get(MiningEvents.EVENT));
        assertEquals(Optional.of(750L), values.get(MiningEvents.LEFT));
        assertEquals(Optional.of(450L), values.get(MiningEvents.ELAPSED));
        assertTrue(plain(MiningHud.content(values)).contains("Gone With The Wind 12m left"));
        later(100);
        assertEquals(Optional.of(650L), values.get(MiningEvents.LEFT));
        tab("Event:\n Mining Event: Gone with the Wind\n Ends in: 10m");
        assertEquals(Optional.of(600L), values.get(MiningEvents.LEFT));
        chat("GONE WITH THE WIND ENDED!");
        tab("Event:\n Mining Event: Gone with the Wind\n Ends in: 1s");
        assertEquals(Optional.empty(), values.get(MiningEvents.EVENT));
        tab("Event:\n Mining Event: Mining Fiesta\n Ends in: 3h");
        assertEquals(Optional.empty(), values.get(MiningEvents.EVENT));
        assertEquals(List.of("ended"), fired.stream().map(f -> f.get("state")).toList());
        assertEquals(List.of(), harness.alerts());
    }

    /** Every widget refresh reads the whole list, and the event row still shows its old time. */
    @Test
    void anotherWidgetDoesNotTurnTheEventBack() {
        tab("Event:\n Mining Event: Gone with the Wind\n Ends in: 10m");
        later(50);
        tab("Event:\n Mining Event: Gone with the Wind\n Ends in: 10m\nPickaxe Ability:\n Pickobulus: 34s");
        assertEquals(Optional.of(550L), values.get(MiningEvents.LEFT));
        tab("Event:\n Mining Event: Gone with the Wind\n Ends in: 9m");
        assertEquals(Optional.of(540L), values.get(MiningEvents.LEFT));
    }

    @Test
    void abilityLearnsItsCooldown() {
        chat("You used your Mining Speed Boost Pickaxe Ability!");
        assertEquals(Optional.of(120L), values.get(PickaxeAbility.LEFT));
        later(100);
        chat("Mining Speed Boost is now available!");
        assertEquals(Optional.of(0L), values.get(PickaxeAbility.LEFT));
        assertTrue(values.get(LINE).isEmpty(), "the card says it");
        assertEquals(List.of(), harness.alerts());
        chat("You used your Mining Speed Boost Pickaxe Ability!");
        assertEquals(Optional.of(100L), values.get(PickaxeAbility.LEFT));
        chat("You used your Maniac Miner Pickaxe Ability!");
        assertEquals(Optional.of(120L), values.get(PickaxeAbility.LEFT));
        harness.kernel().services().get(Settings.class).set(PickaxeAbility.READY_ALERT, true);
        later(100);
        chat("Maniac Miner is now available!");
        assertEquals("Maniac Miner ready", values.get(LINE).orElseThrow());
    }

    /** The top right corner holds one card: what you look for, then the cooldown, then an egg in view. */
    @Test
    void oneCardInTheCorner() {
        assertEquals(List.of(Id.of("mining.now"), Id.of("mining.ability"), Id.of("mining.monolith")),
                harness.hud().turns(Id.of("mining.ability")));
    }

    @Test
    void skyMallShortensTheLearnedCooldownForItsDayOnly() {
        chat("New buff: -20% Pickaxe Ability cooldowns.");
        chat("You used your Mining Speed Boost Pickaxe Ability!");
        assertEquals(Optional.of(96L), values.get(PickaxeAbility.LEFT));
        later(80);
        chat("Mining Speed Boost is now available!");
        chat("You used your Mining Speed Boost Pickaxe Ability!");
        assertEquals(Optional.of(80L), values.get(PickaxeAbility.LEFT));
        later(80);
        chat("Mining Speed Boost is now available!");
        chat("New buff: Gain +50\u2618 Mining Fortune.");
        chat("You used your Mining Speed Boost Pickaxe Ability!");
        assertEquals(Optional.of(100L), values.get(PickaxeAbility.LEFT));
    }

    @Test
    void abilityFromTheWidget() {
        harness.kernel().services().get(Settings.class).set(PickaxeAbility.READY_ALERT, true);
        tab("Pickaxe Ability:\n Pickobulus: 34s");
        assertEquals(Optional.of("Pickobulus"), values.get(PickaxeAbility.ABILITY));
        assertEquals(Optional.of(34L), values.get(PickaxeAbility.LEFT));
        tab("Pickaxe Ability:\n Pickobulus: Available");
        assertEquals(Optional.of(0L), values.get(PickaxeAbility.LEFT));
        assertEquals("Pickobulus ready", values.get(LINE).orElseThrow());
        assertEquals(List.of(), harness.alerts());
    }

    @Test
    void eventsAndRareMoments() {
        chat("⚑ The 2X Powder event starts in 20 seconds!");
        assertEquals(Optional.of("2x Powder"), values.get(MiningEvents.SOON));
        chat("                              2X POWDER STARTED!");
        assertEquals(Optional.of("2x Powder"), values.get(MiningEvents.EVENT));
        assertEquals(Optional.empty(), values.get(MiningEvents.SOON));
        later(130);
        assertEquals(Optional.of(130L), values.get(MiningEvents.ELAPSED));
        chat("2X POWDER ENDED!");
        assertEquals(Optional.empty(), values.get(MiningEvents.EVENT));
        int before = harness.alerts().size();
        chat("✯ A Fallen Star has crashed at Royal Mines! Nearby ore and Powder drops are amplified!");
        chat("A Diamond Goblin has spawned!");
        assertEquals(List.of("title Fallen Star · Royal Mines", "sound PING", "title Diamond Goblin", "sound MOB"),
                harness.alerts().subList(before, harness.alerts().size()));
    }

    @Test
    void panelShowsEveryPart() {
        tab("Commissions:\n Goblin Slayer: 40%\n Mithril Miner: DONE", "Powders:\n Mithril: 1.2M\n Gemstone: 3,410,000");
        chat("You used your Mining Speed Boost Pickaxe Ability!");
        chat("2X POWDER STARTED!");
        String text = plain(MiningHud.content(values));
        assertEquals("Goblin Slayer 40%\nMithril Miner Done\nTarget Goblin\nMining Speed Boost in 120s\nMithril Powder 1.2M\nGemstone Powder 3.4M"
                + "\n2x Powder 15m left", text);
        ValueReader none = new ValueReader() {
            @Override
            public <T> Optional<T> get(io.github.maltenn.skyblockultimate.api.value.ValueKey<T> key) {
                return Optional.empty();
            }
        };
        assertEquals(Element.EMPTY, MiningHud.content(none));
        assertEquals(Element.EMPTY, Forge.content(none));
    }

    @Test
    void theLastColdWarningOffersAnAscensionRopeFromTheSacks() {
        var stock = values.publish(io.github.maltenn.skyblockultimate.api.item.SackStock.STOCK);
        stock.set(new io.github.maltenn.skyblockultimate.api.item.SackStock(List.of(
                new io.github.maltenn.skyblockultimate.api.item.SackStock.Entry("Ascension Rope",
                        Optional.of("ASCENSION_ROPE"), 4, true, 0))));
        sidebar("Cold: -76❄");
        assertTrue(harness.services().helpOffers().next().isEmpty());
        sidebar("Cold: -90❄");
        assertTrue(harness.alerts().contains("button [SBU] Ascension Rope · 4 in sacks [Fetch 1]"),
                harness.alerts().toString());
        chat("The warmth of the campfire reduced your ❄ Cold to 0!");
        assertTrue(harness.services().helpOffers().next().isEmpty());
        harness.kernel().services().get(Settings.class).set(Cold.ROPE, false);
        later(120);
        sidebar("Cold: -91❄");
        assertTrue(harness.services().helpOffers().next().isEmpty());
    }
}
