package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.BlockBroken;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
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
import java.util.function.Predicate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MineshaftsTest {
    @TempDir Path folder;
    private Instant now = Instant.parse("2026-12-16T15:00:00Z");
    private ReplayHarness harness;
    private Values values;

    @BeforeEach
    void start() {
        harness = ReplayHarness.withServices(folder, (InstantSource) () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = harness.kernel().services().get(Values.class);
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        location("mining_3");
        profile(1);
    }

    private void location(String island) {
        harness.accept(new Facts.Location("mini12B", "SKYBLOCK", null, island, null));
    }

    private void profile(int id) {
        chat("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b1" + id);
    }

    private void chat(String text) {
        harness.accept(new Facts.Chat(GameText.of(text), false));
    }

    private void tab(int n) {
        var lines = List.of("               Info", "Area: Dwarven Mines", " Server: mini12B",
                "Pity:", " Glacite Mineshafts: " + n + "/2,000");
        harness.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, lines.stream().map(GameText::of).toList()));
    }

    private void later(int seconds) {
        now = now.plusSeconds(seconds);
        harness.ticks(20);
        assertTrue(harness.errors().isEmpty(), harness.errors().toString());
    }

    private List<Map<String, Object>> listen(String key) {
        List<Map<String, Object>> events = new ArrayList<>();
        harness.services().triggers().listen(Id.of("mining." + key), events::add);
        return events;
    }

    private String hud() {
        return MiningTest.plain(MiningHud.content(values));
    }

    private static boolean has(Element element, Predicate<Element> test) {
        if (test.test(element)) return true;
        if (element instanceof Element.Box box) return has(box.child(), test);
        return element instanceof Element.Flow flow && flow.children().stream().anyMatch(e -> has(e, test));
    }

    @Test
    void observedPortalReachesBothListenersOnce() {
        var rare = listen("rare");
        var spawns = listen("mineshaft_spawned");
        tab(124);
        chat("WOW! You found a Glacite Mineshaft portal!");
        assertEquals(1, rare.size());
        assertEquals(1, spawns.size());
        assertEquals(0, values.get(Mineshafts.PITY).orElseThrow());
    }

    @Test
    void sharedPortalAndHighestStepOnly() {
        var steps = listen("mineshaft_pity");
        var spawns = listen("mineshaft_spawned");
        var rare = listen("rare");
        var closing = listen("mineshaft_portal_closing");
        tab(640);
        assertEquals(640, values.get(Mineshafts.PITY).orElseThrow());
        assertTrue(hud().contains("Shaft pity 640/2,000"), hud());
        assertTrue(has(MiningHud.content(values), e -> e instanceof Element.Bar));
        later(60);
        tab(1800);
        tab(1801);
        assertEquals(1, steps.size());
        assertEquals(List.of("title Mineshaft pity 90%", "sound PING"), harness.alerts());
        chat("MINESHAFT! A mineshaft portal spawned nearby!");
        assertEquals(1, rare.size());
        assertEquals(List.of(Map.of("known", true, "progress", 1801L, "session", 1L, "total", 1L)), spawns);
        assertEquals(1801, values.get(Mineshafts.AVERAGE).orElseThrow());
        assertEquals(0, values.get(Mineshafts.PITY).orElseThrow());
        assertTrue(hud().contains("Mineshaft closes in 30s"), hud());
        later(20);
        later(1);
        assertEquals(List.of(Map.of("seconds", 10L)), closing);
        later(9);
        assertTrue(values.get(Mineshafts.PORTAL).isEmpty());
        harness.services().triggers().fire(Id.of("mining.mineshaft_reset"), Map.of());
        assertEquals(0, values.get(Mineshafts.SESSION).orElseThrow());
        assertEquals(1, values.get(Mineshafts.TOTAL).orElseThrow());
        tab(1802);
        assertEquals(2, steps.size());
    }

    @Test
    void aSpawnTheModDidNotSeeArmsTheStepsAgain() {
        var steps = listen("mineshaft_pity");
        tab(1900);
        assertEquals(1, steps.size());
        // Found a mineshaft while the mod was off: progress is low again without the portal line.
        tab(100);
        tab(1850);
        assertEquals(2, steps.size());
        assertEquals(List.of("title Mineshaft pity 90%", "sound PING", "title Mineshaft pity 90%", "sound PING"), harness.alerts());
    }

    @Test
    void profileStorageAndLore() {
        tab(600);
        later(10);
        tab(500);
        harness.services().trackers().flush();
        now = now.plusSeconds(7200);
        start();
        assertEquals("stale", values.get(Mineshafts.STATE).orElseThrow());
        assertEquals("down", values.get(Mineshafts.DIRECTION).orElseThrow());
        assertEquals(1500, values.get(Mineshafts.PITY).orElseThrow());
        assertTrue(hud().contains("Pity seen 2h ago"), hud());
        profile(2);
        assertTrue(values.get(Mineshafts.PITY).isEmpty());
        harness.accept(new Facts.MenuOpened(1, GameText.of("My PITY"), 54));
        harness.accept(new Facts.MenuContents(1, List.of(new SlotItem(2, "minecraft:stone", null, 1,
                GameText.of("Progress"), List.of(GameText.of("Glacite Mineshafts: 123/3,000"))))));
        assertEquals(123, values.get(Mineshafts.PITY).orElseThrow());
        profile(1);
        assertEquals(1500, values.get(Mineshafts.PITY).orElseThrow());
    }

    @Test
    void missingWidget() {
        harness.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("⏣ Glacite Tunnels"))));
        later(10);
        assertEquals("no_widget", values.get(Mineshafts.STATE).orElseThrow());
        assertEquals("Turn on the Pity widget in /tab", hud());
        tab(42);
        assertEquals("live", values.get(Mineshafts.STATE).orElseThrow());
    }

    @Test
    void blockEstimatesRefreshWhenOnlyWeightOrderChanges() {
        var settings = harness.kernel().services().get(Settings.class);
        settings.set(Mineshafts.WEIGHTS, "ore=2, gem=4");
        tab(640);
        assertEquals("Ore: 680\nGem: 340", values.get(Mineshafts.BLOCKS).orElseThrow());
        settings.set(Mineshafts.WEIGHTS, "gem=4, ore=2");
        later(1);
        assertEquals("Gem: 340\nOre: 680", values.get(Mineshafts.BLOCKS).orElseThrow());
    }

    @Test
    void perksAndDebugBreaksDoNotChangeProgress() {
        harness.kernel().services().get(Settings.class).set(Mineshafts.COUNT_BREAKS, true);
        harness.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("⏣ Glacite Tunnels"))));
        tab(640);
        harness.kernel().events().post(new BlockBroken("stone", new Vec3(0, 1, 2), now.toEpochMilli()));
        assertEquals(1L, values.get(Mineshafts.BREAKS).orElseThrow());
        assertEquals(640L, values.get(Mineshafts.PITY).orElseThrow());
        assertTrue(hud().contains("1/1360 per block or better"), hud());
        harness.accept(new Facts.MenuOpened(1, GameText.of("Heart of the Mountain"), 54));
        harness.accept(new Facts.MenuContents(1, List.of(
                new SlotItem(2, "minecraft:stone", null, 1, GameText.of("Surveyor"), List.of(GameText.of("Level 20"))),
                new SlotItem(3, "minecraft:stone", null, 1, GameText.of("Core of the Mountain"),
                        List.of(GameText.of("Level 9"))))));
        assertEquals(1088, values.get(Mineshafts.CHANCE).orElseThrow());
        assertEquals(false, values.get(Mineshafts.PARTIAL).orElseThrow());
        chat("You used your Tunnel Vision Pickaxe Ability!");
        assertTrue(hud().contains("1/1088 per block · Tunnel Vision"), hud());
        later(30);
        assertEquals(false, values.get(Mineshafts.VISION).orElseThrow());
    }

    @Test
    void sameServerAndLateProfileDoNotRestartEntrance() {
        location("mineshaft");
        var first = new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/16/26 m1A")));
        harness.accept(first);
        later(12);
        profile(2);
        harness.accept(first);
        assertEquals(48, values.get(Mineshafts.CAVE_IN).orElseThrow());
        harness.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/16/26 m2B"))));
        assertEquals(60, values.get(Mineshafts.CAVE_IN).orElseThrow());
        later(2);
        harness.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("Cold: -10❄"))));
        later(5);
        harness.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("Cold: -20❄"))));
        assertEquals(40L, values.get(Mineshafts.TIME_LEFT).orElseThrow());
    }

    @Test
    void entranceAndExit() {
        var edges = listen("mineshaft_cave_in");
        var left = listen("mineshaft_left");
        harness.kernel().services().get(Settings.class).set(Mineshafts.CAVE_IN_ALERT, true);
        location("mineshaft");
        later(45);
        location("mineshaft");
        assertTrue(hud().contains("Entrance closes in 15s"), hud());
        later(1);
        assertTrue(has(MiningHud.content(values), e -> e instanceof Element.Text t
                && t.spans().stream().anyMatch(s -> Tone.DANGER.text().equals(s.color()))));
        later(14);
        later(1);
        assertEquals(List.of(Map.of("state", "warn", "seconds", 15L),
                Map.of("state", "closed", "seconds", 0L)), edges);
        assertEquals(List.of("title Entrance closes in 15s", "sound WARNING"), harness.alerts());
        assertTrue(hud().contains("Entrance Closed"), hud());
        location("hub");
        assertEquals(List.of(Map.of("seconds", 61L)), left);
        assertEquals(1, harness.services().trackers().tracker(Id.of("mining_mineshaft")).total("mineshafts_entered"));
    }

    @Test
    void blocksTheServerBreaksCountOnlyWhenDug() {
        harness.kernel().services().get(Settings.class).set(Mineshafts.COUNT_BREAKS, true);
        harness.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("⏣ Glacite Tunnels"))));
        ServerMining.gone(harness, "minecraft:clay", new Vec3(0, 1, 2), now.toEpochMilli());
        ServerMining.own(harness, "minecraft:clay", new Vec3(1, 1, 2), now.toEpochMilli());
        assertEquals(1L, values.get(Mineshafts.BREAKS).orElseThrow());
    }

    void aTabListBeforeTheProfileIdStaysLive() {
        harness.accept(new Facts.Connection(true));
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        location("mining_3");
        tab(1_200);
        assertEquals("live", values.get(Mineshafts.STATE).orElseThrow());
        profile(1);
        assertEquals("live", values.get(Mineshafts.STATE).orElseThrow());
        assertEquals(1_200L, values.get(Mineshafts.PITY).orElseThrow());
        // A profile that was never here before.
        harness.accept(new Facts.Connection(true));
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        location("mining_3");
        tab(1_300);
        profile(2);
        assertEquals("live", values.get(Mineshafts.STATE).orElseThrow());
        assertEquals(1_300L, values.get(Mineshafts.PITY).orElseThrow());
    }
}
