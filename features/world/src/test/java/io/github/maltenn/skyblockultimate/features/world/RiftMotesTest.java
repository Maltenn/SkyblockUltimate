package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidgetChanged;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.Painter;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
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

class RiftMotesTest {
    private final List<Map<String, Object>> ends = new ArrayList<>();
    private final List<Map<String, Object>> bonuses = new ArrayList<>();
    private final SkyblockItem metal = stack("LIVING_METAL", 2, Map.of(), "Sell price: 230 Motes");
    private final SkyblockItem drop = stack("DROP", 4, Map.of(), "Sell price: 46 Motes");
    private ReplayHarness harness;
    private Settings settings;
    private long now;

    @BeforeEach
    void enter(@TempDir Path folder) {
        harness = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        settings = harness.kernel().services().get(Settings.class);
        harness.prices().motes("LIVING_METAL", 100);
        harness.services().triggers().listen(Id.of("world.motes_visit_end"), ends::add);
        harness.services().triggers().listen(Id.of("world.motes_bonus_learned"), bonuses::add);
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        location("rift");
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), harness.errors());
    }

    static SkyblockItem stack(String id, int count, Map<String, Object> attributes, String... lore) {
        return new SkyblockItem(id, Optional.empty(), id, List.of(lore), count, Optional.empty(), "", false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), attributes);
    }

    private void location(String island) {
        harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, island, null));
    }

    private void open(String title) {
        harness.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        harness.accept(new Facts.MenuContents(1, List.of()));
    }

    private void board(String line) {
        harness.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of(line))));
    }

    private <T> T get(ValueKey<T> key) {
        return harness.session().values().get(key).orElseThrow();
    }

    private List<String> lines(SkyblockItem item) {
        return harness.services().tooltips().lines(item, true).stream().map(TooltipLine::text).toList();
    }

    private List<String> panel() {
        var panels = harness.services().menuPanels();
        var menu = harness.kernel().services().get(SkyblockState.class).menu();
        panels.update(new MenuContents(menu, List.of(drop, metal)), Themes.MODERN,
                new ElementLayout(new FixedWidthMeasurer()));
        List<String> drawn = new ArrayList<>();
        panels.drawList().replay(new Painter() {
            public void text(String s, float x, float y, TextStyle style, int color, TextShadow shadow) {
                drawn.add(s);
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
    void almostAMillionIsNotAThousandThousand() {
        var display = new MotesDisplay();
        assertEquals("1M", display.compact(999_999));
        assertEquals("999.9k", display.compact(999_900));
        assertEquals("1k", display.compact(1000));
    }

    @Test
    void learnsOnlyAtGrubberAndRemembersAcrossVisits() {
        open("Storage");
        assertEquals("Motes: 200 (2 × 100)", lines(metal).getFirst());
        assertTrue(lines(drop).isEmpty());
        harness.ticks(20);
        assertTrue(lines(drop).isEmpty());
        open("Motes Grubber");
        lines(metal);
        lines(metal);
        lines(drop);
        assertTrue(bonuses.isEmpty());
        harness.ticks(20);
        assertEquals(List.of(Map.of("percent", 15.0)), bonuses);
        assertEquals(15.0, get(RiftMotes.BONUS));
        assertEquals(List.of("Motes: 46 (4 × 11.5)", "Seen in the shop · +15% bonus"), lines(drop));
        assertEquals("Price list · +15% bonus", lines(metal).getLast());
        harness.kernel().events().post(new InventorySnapshot(Map.of(0, metal, 32, drop)));
        assertEquals(276L, get(RiftMotes.INVENTORY));
        open("Storage");
        var drawn = panel();
        assertTrue(drawn.containsAll(List.of("276", "LIVING_METAL ×2", "DROP ×4")), drawn.toString());
        assertTrue(drawn.indexOf("LIVING_METAL ×2") < drawn.indexOf("DROP ×4"));
        settings.set(RiftMotes.MENU_ROWS, 1L);
        assertFalse(panel().contains("DROP ×4"));
        location("hub");
        assertTrue(lines(metal).isEmpty());
        assertFalse(panel().contains("276"));
        location("rift");
        assertEquals("Seen in the shop · +15% bonus", lines(drop).getLast());
        harness.services().triggers().fire(Id.of("world.motes_reset_learned"), Map.of());
        assertEquals(0.0, get(RiftMotes.BONUS));
        assertTrue(lines(drop).isEmpty());
    }

    @Test
    void stackSettingsTransferFlagAndFeatureOff() {
        open("Storage");
        assertEquals("Motes: not sellable here", lines(stack("LIVING_METAL", 1,
                Map.of(MotesPricer.TRANSFERRED, true))).getFirst());
        settings.set(RiftMotes.STACK_TOTAL, false);
        settings.set(RiftMotes.BONUS_PERCENT, 12.5);
        assertEquals("Motes: 112.5", lines(metal).getFirst());
        assertTrue(panel().contains("225"));
        settings.set(Setting.toggle("world.rift_motes.enabled", true), false);
        harness.kernel().features().refresh();
        assertTrue(lines(metal).isEmpty());
        assertFalse(panel().contains("225"));
    }

    @Test
    void orbWithAndWithoutTimeAndWithPackGlyph() {
        board("Motes: 100");
        for (String text : List.of("§5§lORB! §r§dPicked up §r§5+10 Motes§r§d!",
                "§5§lORB! §r§dPicked up §r§5+25 Motes§r§d, recovered §r§a+2ф Rift Time§r§d!",
                "ORB! Picked up +25 Motes, recovered +2\uE020 Rift Time!")) {
            harness.accept(new Facts.Chat(new GameText(text.replaceAll("§.", ""), text), false));
        }
        board("Motes: 160");
        assertEquals(60L, get(RiftMotes.ORBS));
    }

    @Test
    void fractionalSidebarAndOrbEndOneVisit() {
        board("Motes: 2,868,062.5 (+10)");
        harness.accept(new Facts.Chat(GameText.of("You picked up 25 Motes and 2s of Rift Time!"), false));
        board("Motes: 2,868,092.5");
        assertEquals(30L, get(RiftMotes.EARNED));
        assertEquals(25L, get(RiftMotes.ORBS));
        now = 60_000;
        harness.ticks(20);
        assertEquals(1800L, get(RiftMotes.RATE));
        board("Motes: 2,868,082.5");
        location("hub");
        location("garden");
        assertEquals(List.of(Map.of("earned", 30L, "spent", 10L, "per_hour", 1800L,
                "minutes", 1L, "orbs", 25L, "sold", 0L)), ends);
        assertEquals(List.of("chat [SBU] Rift visit: +30 Motes · 1.8k/h · spent 10"), harness.alerts());
        assertTrue(harness.session().values().get(RiftMotes.EARNED).isEmpty());
    }

    @Test
    void aShortVisitNamesOnlyWhatHappened() {
        board("Motes: 100 (+10)");
        board("Motes: 120");
        location("hub");
        location("garden");
        assertEquals(List.of("chat [SBU] Rift visit: +20 Motes"), harness.alerts());
    }

    @Test
    void tabSalesAndSilentSummary() {
        settings.set(RiftMotes.SUMMARY, false);
        board("Motes: 100");
        open("Motes Grubber");
        for (int total : List.of(1000, 1100)) {
            String heading = total == 1000 ? "Rift Info" : "Good to know";
            var widget = new TabWidget(heading, heading + ":", List.of(" Lifetime Motes: " + total), true);
            harness.kernel().events().post(new TabWidgetChanged(widget.name(), Optional.of(widget)));
        }
        board("Motes: 175");
        location("hub");
        assertEquals(100L, ends.getFirst().get("sold"));
        assertEquals(25L, ends.getFirst().get("spent"));
        assertTrue(harness.alerts().isEmpty());
    }

    @Test
    void noLearnedPricesLeakWhileWaitingForNewProfileId() {
        profile("11111111");
        open("Motes Grubber");
        lines(drop);
        harness.ticks(20);
        assertFalse(lines(drop).isEmpty());
        harness.kernel().events().post(new ProfileChanged(Optional.of("Apple"), "Lime"));
        assertTrue(lines(drop).isEmpty());
        harness.ticks(20);
        profile("22222222");
        assertTrue(lines(drop).isEmpty());
        profile("11111111");
        assertFalse(lines(drop).isEmpty());
    }

    private void profile(String first) {
        harness.accept(new Facts.Chat(GameText.of("Profile ID: " + first + "-23ea-4541-80b5-771facc73b16"), false));
    }

    @Test
    void sidebarGapAndProfileSwitchDoNotMintMotes() {
        board("Motes: 100");
        board("Bits: 200");
        now = 31_000;
        board("Motes: 900");
        assertEquals(0L, get(RiftMotes.EARNED));
        board("Motes: 920");
        assertEquals(20L, get(RiftMotes.EARNED));
        harness.kernel().events().post(new ProfileChanged(Optional.of("Apple"), "Lime"));
        board("Motes: 5000");
        assertEquals(0L, get(RiftMotes.EARNED));
    }
}
