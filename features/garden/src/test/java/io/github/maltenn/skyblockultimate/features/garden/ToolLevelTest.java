package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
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

class ToolLevelTest {
    private static final String ONE = "00000000-0000-0000-0000-000000000001";
    private static final String TWO = "00000000-0000-0000-0000-000000000002";
    private static final String CANE = "00000000-0000-0000-0000-0000000000c1";
    private static final String MELON = "00000000-0000-0000-0000-0000000000c2";
    private static final String LINE = ToolLevelPatterns.CAPSULE.examples().getFirst();

    private final List<String> lines = new ArrayList<>();
    private long now = 1_800_000_000_000L;
    private ReplayHarness game;
    private Values values;
    private ValuePublisher<SkyblockItem> hand;

    @BeforeEach void start(@TempDir Path folder) {
        game = open(folder);
    }

    private ReplayHarness open(Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), new ModuleDescriptor(module.id(),
                module.dependsOn(), module.features().stream().filter(f -> f.id().equals(Id.of("garden.tool_level"))).toList())).showNotices();
        values = game.session().values();
        values.observe(ValueKey.of("sbu.alert.line", String.class), line -> line.ifPresent(lines::add));
        warp("garden", ONE);
        return game;
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    private void warp(String mode, String profile) {
        if (hand != null) hand.close();
        hand = null;
        game.warp("mini" + now++ % 1000, mode, "Apple", profile);
        hand = values.publish(SkyblockValues.HELD_ITEM);
    }

    private static SkyblockItem tool(String uuid, int level, double xp) {
        return ItemReader.read(Map.of("id", "THEORETICAL_HOE_CANE_3", "uuid", uuid, "levelable_lvl", level,
                "levelable_exp", xp), uuid.equals(CANE) ? "Blessed Turing Sugar Cane Hoe Mk. III" : "Melon Dicer",
                List.of(), 1).orElseThrow();
    }

    private void hold(int level, double xp) { hand.set(tool(CANE, level, xp)); }

    private void second() {
        now += 1_000;
        game.ticks(20);
    }

    /** One gain a second; ends at {@code from + seconds * each}. */
    private void farm(int level, double from, int seconds, double each) {
        for (int i = 0; i <= seconds; i++) {
            if (i > 0) second();
            hold(level, from + i * each);
        }
        second();
    }

    private void chat(String text) { game.accept(new Facts.Chat(GameText.of(text), false)); }

    private List<Map<String, Object>> listen(String id) {
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of(id), events::add);
        return events;
    }

    private String card() { return values.get(ToolLevelCard.KEY).orElseThrow().render().toString(); }

    @Test void levelXpAndPercent() {
        hold(41, 375_000.9);
        assertEquals(41L, values.get(ToolLevel.LEVEL).orElseThrow());
        assertEquals(375_000L, values.get(ToolLevel.XP).orElseThrow());
        assertEquals(1_500_000L, values.get(ToolLevel.NEEDED).orElseThrow());
        assertEquals(25L, values.get(ToolLevel.PERCENT).orElseThrow());
        for (var absent : List.of(ToolLevel.SECONDS, ToolLevel.STUCK, ToolLevel.CAPSULES)) {
            assertTrue(values.get(absent).isEmpty(), absent.toString());
        }
        assertFalse(card().contains("Level 42"));
        hand.set(ItemReader.read(Map.of("id", "ASPECT_OF_THE_VOID"), "Void", List.of(), 1).orElseThrow());
        assertTrue(values.get(ToolLevel.LEVEL).isEmpty());
        assertTrue(values.get(ToolLevelCard.KEY).isEmpty());
    }

    @Test void levelInTheCapsuleLineAndACorrectedCount() {
        hold(41, 10);
        String line = ToolLevelPatterns.CAPSULE.examples().getFirst();
        var insert = game.services().chatFilter().decide(line).inserts().getFirst();
        assertEquals(" (level 41)", insert.spans().getFirst().text());
        assertEquals("Mk. III", line.substring(insert.at() - 7, insert.at()));
        game.kernel().settings().set(ToolLevel.CHAT, false);
        assertTrue(game.services().chatFilter().decide(line).keeps());
        chat(line);
        var commands = game.services().modCommands();
        assertTrue(commands.run("capsules 40").text().endsWith("has dropped 40"));
        assertEquals(40L, values.get(ToolLevel.CAPSULES).orElseThrow());
        chat(line);
        assertEquals(41L, values.get(ToolLevel.CAPSULES).orElseThrow());
        assertTrue(commands.run("capsules many").text().contains("/sbu capsules 40"));
    }

    @Test void damagedDataShowsNothing() {
        for (var data : List.of(Map.<String, Object>of("levelable_lvl", 3), Map.<String, Object>of("levelable_exp", 3),
                Map.<String, Object>of("levelable_lvl", 0, "levelable_exp", 3),
                Map.<String, Object>of("levelable_lvl", 3, "levelable_exp", -1),
                Map.<String, Object>of("levelable_lvl", 3, "levelable_exp", Double.NaN),
                Map.<String, Object>of("levelable_lvl", "3", "levelable_exp", "3"))) {
            var all = new java.util.HashMap<>(data);
            all.put("id", "HOE");
            assertEquals(Optional.empty(), ToolReading.of(ItemReader.read(all, "Hoe", List.of(), 1).orElseThrow()));
        }
    }

    @Test void timeOnlyOnceMeasured() {
        farm(1, 0, 15, 10);
        assertTrue(values.get(ToolLevel.SECONDS).isEmpty());
        farm(1, 160, 10, 10);
        // 740 XP left at 10 a second.
        assertEquals(74L, values.get(ToolLevel.SECONDS).orElseThrow());
        assertTrue(card().contains("1m 14s"));
    }

    @Test void noTimeAfterAPauseASwapOrALevelUp() {
        farm(40, 0, 25, 100);
        assertTrue(values.get(ToolLevel.SECONDS).isPresent());
        for (int i = 0; i < 11; i++) second();
        assertTrue(values.get(ToolLevel.SECONDS).isEmpty());
        farm(40, 5_000, 25, 100);
        assertTrue(values.get(ToolLevel.SECONDS).isPresent());
        hand.set(tool(MELON, 40, 7_600));
        assertTrue(values.get(ToolLevel.SECONDS).isEmpty());
        farm(39, 1_240_000, 25, 100);
        assertTrue(values.get(ToolLevel.SECONDS).isPresent());
        hold(40, 12);
        assertTrue(values.get(ToolLevel.SECONDS).isEmpty());
        farm(40, 112, 10, 100);
        assertTrue(values.get(ToolLevel.SECONDS).isEmpty());
    }

    @Test void levelUpFiresForTheSameToolOnly() {
        var ups = listen("garden.tool_level_up");
        hold(39, 1_249_999);
        hold(40, 3);
        hand.set(tool(MELON, 45, 0));
        hold(40, 3);
        assertEquals(List.of(Map.of("tool", "Blessed Turing Sugar Cane Hoe Mk. III", "level", 40L)), ups);
        assertEquals(List.of(), lines);
    }

    @Test void saysOnceWhatAStuckToolNeeds() {
        game.prices().bazaar("OVERCLOCKER_3000", 1_200_000, 1_000_000);
        var stopped = listen("garden.tool_stopped");
        farm(40, 1_299_700, 2, 100);
        assertEquals(List.of(), lines);
        farm(40, 1_300_000, 5, 100);
        assertEquals(List.of("Tool stuck at level 40 · needs Overclocker 3000 (1.2M)"), lines);
        assertEquals(1, stopped.size());
        assertEquals("overclock", stopped.getFirst().get("needs"));
        assertEquals("overclock", values.get(ToolLevel.STUCK).orElseThrow());
        assertTrue(values.get(ToolLevel.SECONDS).isEmpty());
        assertTrue(card().contains("Overclocker 3000"));
        assertTrue(card().contains("1.2M"));
        // Overclocked, then full again: news.
        hold(41, 500);
        assertTrue(values.get(ToolLevel.STUCK).isEmpty());
        farm(41, 1_499_900, 5, 100);
        assertEquals(2, lines.size());
    }

    @Test void belowFortyTheToolNeedsAnUpgradeAndIronmanSeesNoPrice() {
        farm(39, 1_249_900, 4, 100);
        assertEquals(List.of("Tool stuck at level 39 · needs an upgrade"), lines);
        assertEquals("upgrade", values.get(ToolLevel.STUCK).orElseThrow());
        lines.clear();
        game.prices().bazaar("OVERCLOCKER_3000", 1_200_000, 1_000_000).valuation(Valuation.NPC);
        farm(49, 5_499_900, 4, 100);
        assertEquals(List.of("Tool stuck at level 49 · needs Overclocker 3000"), lines);
    }

    @Test void noNewsWhenItLevelsWithTheNextReading() {
        hold(39, 1_249_900);
        hold(39, 1_250_000);
        second();
        hold(40, 0);
        for (int i = 0; i < 5; i++) second();
        assertEquals(List.of(), lines);
    }

    @Test void noNewsForAToolThatWasAlreadyStuck() {
        farm(40, 1_400_000, 5, 100);
        hand.set(tool(MELON, 12, 5));
        farm(40, 1_500_000, 5, 100);
        warp("garden", ONE);
        farm(40, 1_600_000, 5, 100);
        warp("garden", TWO);
        farm(40, 1_600_000, 5, 100);
        assertEquals(List.of(), lines);
        assertEquals("overclock", values.get(ToolLevel.STUCK).orElseThrow());
    }

    @Test void theAlertCanBeOff() {
        game.kernel().settings().set(ToolLevel.ALERT, false);
        var stopped = listen("garden.tool_stopped");
        farm(40, 1_299_900, 5, 100);
        assertEquals(1, stopped.size());
        assertEquals(List.of(), lines);
        assertFalse(game.alerts().contains("sound PING"));
        game.kernel().settings().set(ToolLevel.SOUND, true);
        farm(41, 1_499_900, 5, 100);
        assertTrue(game.alerts().contains("sound PING"));
    }

    @Test void lastLevelLeadsToACapsule() {
        farm(50, 100_000, 25, 100);
        assertEquals(200_000L, values.get(ToolLevel.NEEDED).orElseThrow());
        assertEquals(975L, values.get(ToolLevel.SECONDS).orElseThrow());
        assertTrue(card().contains("Next capsule"));
        farm(50, 250_000, 25, 100);
        assertTrue(values.get(ToolLevel.SECONDS).isEmpty());
        assertTrue(values.get(ToolLevel.STUCK).isEmpty());
        assertEquals(100L, values.get(ToolLevel.PERCENT).orElseThrow());
        assertEquals(List.of(), lines);
    }

    @Test void capsulesPerToolAndProfileAcrossWarpsAndRestarts(@TempDir Path folder) {
        open(folder);
        var dropped = listen("garden.tool_capsule");
        hold(50, 199_000);
        chat(LINE);
        hold(50, 10);
        chat("[MVP+] Name: " + LINE);
        assertEquals(1L, values.get(ToolLevel.CAPSULES).orElseThrow());
        // The line comes after the swap.
        hand.set(tool(MELON, 50, 0));
        chat(LINE);
        assertTrue(values.get(ToolLevel.CAPSULES).isEmpty());
        chat("OVERFLOW! Your Cactus Knife has just dropped a Tool Exp Capsule!");
        assertEquals(List.of(1L, 2L, 0L), dropped.stream().map(e -> e.get("count")).toList());

        warp("hub", ONE);
        warp("garden", ONE);
        hold(50, 10);
        assertEquals(2L, values.get(ToolLevel.CAPSULES).orElseThrow());
        assertTrue(card().contains("Capsules seen"));
        warp("garden", TWO);
        hold(50, 10);
        assertTrue(values.get(ToolLevel.CAPSULES).isEmpty());

        game.services().trackers().flush();
        hand.close();
        hand = null;
        open(folder);
        hold(50, 10);
        assertEquals(2L, values.get(ToolLevel.CAPSULES).orElseThrow());
    }
}
