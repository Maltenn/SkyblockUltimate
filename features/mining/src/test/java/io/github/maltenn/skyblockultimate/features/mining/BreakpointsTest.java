package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.render.BreakCracks;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.TargetBlock;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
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

class BreakpointsTest {
    private ReplayHarness game;
    private Values values;
    private ValuePublisher<SkyblockItem> held;
    private String id = "minecraft:lime_stained_glass";
    private boolean available = true;
    private long now;
    private int reads;

    @BeforeEach
    void setup(@TempDir Path folder) {
        var module = new GeneratedModule().modules().iterator().next();
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                        .filter(f -> f.id().value().equals("mining.breakpoints")).toList()));
        values = game.kernel().services().get(Values.class);
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.empty(); }
            public boolean targetAvailable() { return available; }
            public Optional<TargetBlock> target() {
                reads++;
                return Optional.ofNullable(id).map(s -> new TargetBlock(s, new Vec3(0, 64, 0)));
            }
        });
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        island("crystal_hollows");
        held = values.publish(SkyblockValues.HELD_ITEM);
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void island(String name) {
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, name, null));
    }

    private void stats(String amount) {
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY,
                List.of(GameText.of("Info"), GameText.of("Stats:"), GameText.of(" Mining Speed: ⸕" + amount))));
    }

    private void mine() {
        held.set(SpeedReadingTest.drill(9, 0));
        stats("16,000");
        game.ticks(2);
    }

    private <T> T get(ValueKey<T> key) {
        return values.get(key).orElseThrow();
    }

    private String card() {
        return MiningTest.plain(get(Breakpoints.CARD).render());
    }

    @Test
    void jadeAndLiveBonuses() {
        mine();
        assertEquals("Jade", get(Breakpoints.BLOCK));
        assertEquals(6L, get(Breakpoints.TICKS));
        assertEquals(300L, get(Breakpoints.MILLIS));
        assertEquals(5L, get(Breakpoints.NEXT_TICKS));
        assertEquals(364L, get(Breakpoints.NEXT_MISSING));
        assertTrue(get(Breakpoints.PARTIAL));
        assertTrue(card().contains("Open /hotm once"));
        assertTrue(card().contains("6 ticks · 0.30s"));
        assertTrue(card().contains("+364 Mining Speed for 5 ticks"));
        values.publish(Hotm.TREE).set(SpeedReadingTest.tree(HotmPerk.State.ENABLED));
        assertEquals(16750L, get(Breakpoints.SPEED));
        assertEquals(5L, get(Breakpoints.TICKS));
        assertFalse(get(Breakpoints.PARTIAL));
        assertTrue(card().contains("Professional +750"));
        game.kernel().settings().set(Breakpoints.PROFESSIONAL, false);
        held.set(SpeedReadingTest.drill(9, 5));
        assertEquals(16100L, get(Breakpoints.SPEED));
        game.kernel().settings().set(Breakpoints.LAPIDARY, false);
        assertEquals(16000L, get(Breakpoints.SPEED));
    }

    @Test
    void unknownAndInsufficientPower() {
        mine();
        held.set(SpeedReadingTest.drill(5, 0));
        assertEquals(2L, get(Breakpoints.POWER_MISSING));
        assertTrue(card().contains("Needs Breaking Power 7"));
        assertTrue(values.get(Breakpoints.TICKS).isEmpty());
        id = "minecraft:dirt";
        game.ticks(2);
        assertTrue(card().contains("No data for this block") && card().contains("Dirt"));
        assertEquals(id, get(Breakpoints.BLOCK));
        assertTrue(values.get(Breakpoints.TICKS).isEmpty());
        assertTrue(values.get(Breakpoints.POWER_MISSING).isEmpty());
    }

    @Test
    void gatedPoll() {
        game.ticks(10);
        assertEquals(0, reads);
        available = false;
        mine();
        assertEquals(0, reads);
        assertTrue(values.get(Breakpoints.BLOCK).isEmpty());
        available = true;
        game.ticks(6);
        assertEquals(3, reads);
        held.clear();
        assertTrue(values.get(Breakpoints.BLOCK).isEmpty());
        island("hub");
        mine();
        assertEquals(3, reads);
        assertTrue(values.get(Breakpoints.BLOCK).isEmpty());
    }

    @Test
    void expiresAndWithdraws() {
        mine();
        id = null;
        now = 2999;
        game.ticks(2);
        assertEquals(6L, get(Breakpoints.TICKS));
        now++;
        game.ticks(2);
        assertTrue(values.get(Breakpoints.BLOCK).isEmpty());
        id = "minecraft:stone";
        game.ticks(2);
        assertEquals(1L, get(Breakpoints.TICKS));
        assertTrue(values.get(Breakpoints.NEXT_TICKS).isEmpty());
        game.kernel().settings().set(Setting.toggle("mining.breakpoints.enabled", true), false);
        game.kernel().features().refresh();
        for (var key : List.of(Breakpoints.BLOCK, Breakpoints.TICKS, Breakpoints.MILLIS, Breakpoints.SPEED,
                Breakpoints.POWER_MISSING, Breakpoints.PARTIAL, Breakpoints.SOFTCAP, Breakpoints.CARD)) {
            assertTrue(values.get(key).isEmpty());
        }
    }

    @Test
    void sameTargetOnly() {
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("mining.breakpoint_reached"), events::add);
        mine();
        game.kernel().settings().set(Breakpoints.ALERT, true);
        stats("17,000");
        stats("17,100");
        assertEquals("Jade now 5 ticks", get(ValueKey.of("sbu.alert.line", String.class)));
        id = "minecraft:stone";
        game.ticks(2);
        stats("18,000");
        assertEquals(List.of(Map.of("block", "Jade", "previous", 6L, "ticks", 5L, "speed", 17000L)), events);
    }

    @Test
    void fallbackAndDisplay() {
        held.set(SpeedReadingTest.drill(9, 0));
        game.ticks(2);
        assertTrue(card().contains("Add Mining Speed to Stats in /tab"));
        assertTrue(values.get(Breakpoints.SPEED).isEmpty());
        assertTrue(values.get(Breakpoints.POWER_MISSING).isEmpty());
        game.kernel().settings().set(Breakpoints.SPEED_OVERRIDE, 21000L);
        assertTrue(get(Breakpoints.SOFTCAP));
        assertEquals(1L, get(Breakpoints.NEXT_TICKS));
        assertEquals(159000L, get(Breakpoints.NEXT_MISSING));
        game.kernel().settings().set(Breakpoints.PING_TICKS, 2L);
        assertTrue(card().contains("6 ticks with ping"));
        stats("16,000");
        assertEquals(6L, get(Breakpoints.TICKS));
        game.kernel().settings().set(Breakpoints.HUD, false);
        assertTrue(values.get(Breakpoints.CARD).isEmpty());
        assertEquals(6L, get(Breakpoints.TICKS));
    }

    @Test
    void theTableListsEveryBlockOfTheIsland() {
        var commands = game.services().modCommands();
        assertTrue(commands.run("ticks").text().startsWith("Add Mining Speed"));
        mine();
        String table = commands.run("ticks").text();
        assertTrue(table.startsWith("At 16,000 Mining Speed\n"), table);
        assertTrue(table.contains("\nJade: 6 ticks \u00b7 +364 for 5"), table);
        assertTrue(table.contains("\nHard Stone: instant"), table);
        assertTrue(commands.run("ticks 4000").text().contains("\nPure Coal: 5 ticks \u00b7 +1 for 4"));
        held.set(SpeedReadingTest.drill(5, 0));
        assertTrue(commands.run("ticks").text().contains("\nJade: needs BP 7"));
        assertEquals("Use /sbu ticks [mining speed]", commands.run("ticks fast").text());
    }

    @Test
    void thePrecisionSpotCountsOnOresAndMetalsOnly() {
        mine();
        var live = values.publish(PrecisionTarget.LIVE);
        live.set(true);
        assertTrue(values.get(Breakpoints.PRECISE).isEmpty(), "a gemstone has no spot");
        island("mining_3");
        id = "minecraft:polished_diorite";
        held.set(SpeedReadingTest.drill(9, 0));
        stats("4,000");
        game.ticks(2);
        assertEquals("Titanium", get(Breakpoints.BLOCK));
        long plain = TickMath.ticks(2000, 4000, 60);
        long aimed = TickMath.ticks(2000, 5200, 60);
        assertTrue(aimed < plain);
        assertEquals(plain, get(Breakpoints.TICKS));
        assertEquals(aimed, get(Breakpoints.PRECISE));
        assertTrue(card().contains("On the precision spot"), card());
        live.set(false);
        assertTrue(values.get(Breakpoints.PRECISE).isEmpty());
        assertFalse(card().contains("On the precision spot"));
    }

    @Test
    void cracksFollowTheTicksOnlyWhenAsked() {
        id = "minecraft:light_blue_wool";
        mine();
        var cracks = game.services().breakCracks();
        assertEquals(BreakCracks.Pace.NONE, cracks.current());
        game.kernel().settings().set(Breakpoints.CRACKS, true);
        assertEquals(new BreakCracks.Pace(id, get(Breakpoints.TICKS).intValue()), cracks.current());
        id = "minecraft:dirt";
        game.ticks(2);
        assertEquals(BreakCracks.Pace.NONE, cracks.current(), "no time known, no picture of ours");
        id = "minecraft:light_blue_wool";
        game.ticks(2);
        assertTrue(cracks.current().ticks() > 0);
        held.clear();
        assertEquals(BreakCracks.Pace.NONE, cracks.current());
    }
}
