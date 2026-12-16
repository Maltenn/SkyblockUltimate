package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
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

/** The mining module through the real wiring, fed with tab lists and chat lines. */
class MiningTest {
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
        assertEquals("sound PING", harness.alerts().get(1));
        assertEquals("title Cold 90/100", harness.alerts().get(6));
        assertEquals("sound WARNING", harness.alerts().getLast());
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
        assertEquals("Cold 80/100  ~1m 40s to freeze", plain(MiningHud.content(values)));
        sidebar("Cold: -60❄");
        assertTrue(values.get(Cold.LEFT).isEmpty());
        later(4);
        sidebar("Cold: -61❄");
        assertEquals(Optional.of(156L), values.get(Cold.LEFT));
        later(15);
        assertTrue(values.get(Cold.LEFT).isEmpty());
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
        assertEquals(List.of("title Mithril Miner done", "sound LEVEL_UP"), harness.alerts());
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

    @Test
    void abilityLearnsItsCooldown() {
        chat("You used your Mining Speed Boost Pickaxe Ability!");
        assertEquals(Optional.of(120L), values.get(PickaxeAbility.LEFT));
        later(100);
        chat("Mining Speed Boost is now available!");
        assertEquals(Optional.of(0L), values.get(PickaxeAbility.LEFT));
        assertTrue(harness.alerts().contains("title Mining Speed Boost ready"));
        chat("You used your Mining Speed Boost Pickaxe Ability!");
        assertEquals(Optional.of(100L), values.get(PickaxeAbility.LEFT));
    }

    @Test
    void abilityFromTheWidget() {
        tab("Pickaxe Ability:\n Pickobulus: 34s");
        assertEquals(Optional.of("Pickobulus"), values.get(PickaxeAbility.ABILITY));
        assertEquals(Optional.of(34L), values.get(PickaxeAbility.LEFT));
        tab("Pickaxe Ability:\n Pickobulus: Available");
        assertEquals(Optional.of(0L), values.get(PickaxeAbility.LEFT));
        assertEquals(List.of("title Pickobulus ready", "sound PING"), harness.alerts());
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
        assertEquals(List.of("title Fallen Star · Royal Mines", "sound PING", "title Diamond Goblin", "sound BELL"),
                harness.alerts().subList(before, harness.alerts().size()));
    }

    @Test
    void panelShowsEveryPart() {
        tab("Commissions:\n Goblin Slayer: 40%\n Mithril Miner: DONE", "Powders:\n Mithril: 1.2M\n Gemstone: 3,410,000");
        chat("You used your Mining Speed Boost Pickaxe Ability!");
        chat("2X POWDER STARTED!");
        String text = plain(MiningHud.content(values));
        assertEquals("Goblin Slayer 40%\nMithril Miner Done\nMining Speed Boost 120s\nMithril 1.2M\nGemstone 3.4M"
                + "\n2x Powder 0m", text);
        ValueReader none = new ValueReader() {
            @Override
            public <T> Optional<T> get(io.github.maltenn.skyblockultimate.api.value.ValueKey<T> key) {
                return Optional.empty();
            }
        };
        assertEquals(Element.EMPTY, MiningHud.content(none));
        assertEquals(Element.EMPTY, Forge.content(none));
    }
}
