package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.ItemGuard.Action;
import io.github.maltenn.skyblockultimate.api.item.ItemLocks;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class UseGuardTest {
    private ReplayHarness harness;
    private Settings settings;
    private final List<Map<String, Object>> events = new ArrayList<>();
    private final SkyblockItem potion = ItemReader.read(Map.of("id", "POTION"), "God Potion",
            List.of("Right-click to consume!"), 10).orElseThrow();
    private final SkyblockItem cheap = ItemReader.read(Map.of("id", "SNACK"), "Snack",
            List.of("Consumable"), 10).orElseThrow();
    private final SkyblockItem blade = ItemReader.read(Map.of("id", "BLADE"), "Silver Blade",
            List.of(), 1).orElseThrow();
    private final TooltipLine hint = new TooltipLine("Guarded: use twice to consume", TooltipLine.GRAY);

    @BeforeEach
    void start(@TempDir Path folder) {
        harness = ReplayHarness.withServices(folder, InstantSource.fixed(Instant.parse("2026-12-14T12:00:00Z")),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        harness.prices().lowestBin("POTION", 5_000_000).lowestBin("SNACK", 200_000).lowestBin("BLADE", 7_000_000);
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        settings = harness.kernel().settings();
        assertTrue(use(potion).isEmpty(), "using an item asks nothing by default");
        assertFalse(harness.services().tooltips().lines(potion).contains(hint));
        settings.set(Setting.toggle("items.protect_use.enabled", false), true);
        harness.kernel().features().refresh();
        harness.kernel().services().get(Triggers.class).listen(UseGuard.STOPPED, events::add);
    }

    private Optional<String> use(SkyblockItem item) {
        return harness.services().itemGuard().check(item, Action.USE);
    }

    @Test
    void confirmReversesOneUnitAndDropIsIndependent() {
        var values = harness.session().values();
        assertEquals(0L, values.get(UseGuard.BLOCKED).orElseThrow());
        String reason = "worth about 5M coins";
        assertEquals(Optional.of(reason), use(potion));
        assertEquals(5_000_000.0, values.get(UseGuard.KEPT).orElseThrow());
        settings.set(ItemProtection.DROP, true);
        assertEquals(Optional.of("worth about 50M coins"), harness.services().itemGuard().check(potion, Action.DROP));
        assertEquals(1L, values.get(ItemProtection.BLOCKED).orElseThrow());
        assertTrue(use(potion).isEmpty());
        assertEquals(0.0, values.get(UseGuard.KEPT).orElseThrow());
        assertEquals(1L, values.get(UseGuard.BLOCKED).orElseThrow());
        assertEquals(potion.name(), values.get(UseGuard.LAST).orElseThrow());
        assertEquals(List.of(Map.of("item", potion.name(), "value", 5_000_000.0, "reason", reason)), events);
    }

    @Test
    void tooltipTracksDecisionAndSwitch() {
        var tips = harness.services().tooltips();
        assertTrue(tips.lines(potion).contains(hint));
        assertFalse(tips.lines(cheap).contains(hint));
        assertFalse(tips.lines(blade).contains(hint));
        assertTrue(use(cheap).isEmpty());
        assertTrue(use(blade).isEmpty());
        settings.set(UseGuard.TOOLTIP, false);
        assertFalse(tips.lines(potion).contains(hint));
        assertTrue(use(potion).isPresent());
    }

    @Test
    void listsAndSharedLocksUpdateLive() {
        settings.set(UseGuard.ALLOW, "Other, gOd POTION");
        assertTrue(use(potion).isEmpty());
        settings.set(UseGuard.ALLOW, "");
        assertTrue(use(potion).isPresent());
        assertTrue(use(blade).isEmpty());
        settings.set(UseGuard.PROTECT, "other bLaDe");
        assertTrue(use(blade).isPresent());
        ItemLocks.toggle(settings, cheap);
        assertEquals(Optional.of("locked"), use(cheap));
        assertEquals("locked", events.getLast().get("reason"));
    }

    @Test
    void unknownPricePublishesSentinelAndKeepsPreviousSavings() {
        assertTrue(use(potion).isPresent());
        var jar = ItemReader.read(Map.of("id", "JAR"), "Jar", List.of("Consumed on use"), 1).orElseThrow();
        assertEquals(Optional.of("price unknown"), use(jar));
        assertEquals(-1.0, events.getLast().get("value"));
        assertTrue(use(jar).isEmpty());
        assertEquals(5_000_000.0, harness.session().values().get(UseGuard.KEPT).orElseThrow());
    }

    @Test
    void disabledRemovesGuardTooltipAndValues() {
        settings.set(Setting.toggle("items.protect_use.enabled", false), false);
        harness.kernel().features().refresh();
        assertTrue(use(potion).isEmpty());
        assertFalse(harness.services().tooltips().lines(potion).contains(hint));
        assertTrue(harness.session().values().get(UseGuard.BLOCKED).isEmpty());
    }

    @Test
    void npcValuation() {
        harness.prices().valuation(Valuation.NPC);
        assertEquals(Optional.of("worth about 5M coins"), use(potion));
    }
}
