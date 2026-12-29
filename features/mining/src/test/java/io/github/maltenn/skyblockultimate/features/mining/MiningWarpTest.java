package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Leaves the mines and comes back, the way the game does it: with a new connection. */
class MiningWarpTest {
    private static final String ONE = "00000000-0000-0000-0000-000000000001";
    private static final String TWO = "00000000-0000-0000-0000-000000000002";

    private Instant now = Instant.parse("2026-12-16T12:00:00Z");
    private ReplayHarness game;
    private Values values;
    private Settings settings;

    @BeforeEach void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.session().values();
        settings = game.kernel().settings();
        game.warp("mini1", "mining_3", "Apple", ONE);
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    private void wait(int seconds) {
        now = now.plusSeconds(seconds);
        game.ticks(20);
    }

    private void tab(String... rows) {
        var all = new ArrayList<>(List.of("               Info", "Area: Dwarven Mines", " Server: mini1"));
        all.addAll(Arrays.asList(rows));
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, all.stream().map(GameText::of).toList()));
    }

    private void chat(String text) { game.accept(new Facts.Chat(GameText.of(text), false)); }

    private List<Map<String, Object>> listen(String id) {
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of(id), events::add);
        return events;
    }

    private long said(String alert) {
        return game.alerts().stream().filter(alert::equals).count();
    }

    private void open(String title, List<SlotItem> items) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(1, items));
    }

    private static SlotItem icon(int slot, String id, String name, String line) {
        return new SlotItem(slot, "minecraft:stone", id, 1, GameText.of(name), List.of(GameText.of(line)));
    }

    @Test void forgeReadyIsNotRepeatedByAnEarlyTabList() {
        tab("Forges:", " 1) Refined Mithril: Ready!");
        assertEquals(1, said("title Refined Mithril ready"));
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "mining_3", null));
        tab("Forges:", " 1) Refined Mithril: Ready!");
        chat("You are playing on profile: Apple");
        chat("Profile ID: " + ONE);
        wait(30);
        assertEquals(1, said("title Refined Mithril ready"));
        tab("Forges:", " 1) Refined Diamond: Ready!");
        assertEquals(1, said("title Refined Diamond ready"), "a new item still counts");
    }

    /** Hours away: every slot is ready on joining. One notice names them, and own rules still hear of each. */
    @Test void aForgeThatFinishedWhileAwayIsOneNotice() {
        var ready = listen("mining.forge_ready");
        tab("Forges:", " 1) Refined Diamond: 1h", " 2) Refined Mithril: 2h", " 3) Refined Mithril: 2h",
                " 4) Refined Titanium: 3h", " 5) Bejeweled Handle: 30s");
        game.accept(new Facts.Connection(false));
        now = now.plusSeconds(20_000);
        game.warp("mini9", "hub", "Apple", ONE);
        wait(1);
        assertEquals(5, ready.size());
        assertEquals(List.of("title Refined Diamond, 2x Refined Mithril +2 more ready",
                "sound BELL"), game.alerts());
    }

    @Test void abilityReadyComesOnceFromChatAndTab() {
        settings.set(PickaxeAbility.READY_ALERT, true);
        List<String> lines = new ArrayList<>();
        var line = ValueKey.of("sbu.alert.line", String.class);
        values.observe(line, ignored -> values.get(line).ifPresent(lines::add));
        chat("You used your Mining Speed Boost Pickaxe Ability!");
        tab("Pickaxe Ability:", " Mining Speed Boost: 3s");
        wait(3);
        chat("Mining Speed Boost is now available!");
        tab("Pickaxe Ability:", " Mining Speed Boost: 1s");
        tab("Pickaxe Ability:", " Mining Speed Boost: Available");
        assertEquals(List.of("Mining Speed Boost ready"), lines);
        for (int i = 0; i < 3; i++) wait(1);
        chat("You used your Mining Speed Boost Pickaxe Ability!");
        tab("Pickaxe Ability:", " Mining Speed Boost: 1s");
        tab("Pickaxe Ability:", " Mining Speed Boost: Available");
        assertEquals(2, lines.size(), lines.toString());
    }

    @Test void raidsOfTheSessionSurviveAWarp() {
        chat("GOBLIN RAID STARTED!");
        tab("Mining Event: Goblin Raid", "Ends in: 30s");
        chat("GOBLIN RAID ENDED!");
        assertEquals(1L, values.get(Goblins.RAIDS_SESSION).orElseThrow());
        game.warp("mini2", "mining_3", "Apple", ONE);
        assertEquals(1L, values.get(Goblins.RAIDS_SESSION).orElseThrow());
        game.warp("mini3", "mining_3", "Pear", TWO);
        assertEquals(0L, values.get(Goblins.RAIDS_SESSION).orElseThrow());
        chat("GOBLIN RAID STARTED!");
        chat("GOBLIN RAID ENDED!");
        assertEquals(1L, values.get(Goblins.RAIDS_SESSION).orElseThrow());
        settings.set(Setting.toggle("mining.goblins.enabled", true), false);
        game.kernel().features().refresh();
        settings.set(Setting.toggle("mining.goblins.enabled", true), true);
        game.kernel().features().refresh();
        assertEquals(0L, values.get(Goblins.RAIDS_SESSION).orElseThrow());
    }

    @Test void powderOfTheSessionIsNoMilestoneAfterAWarp() {
        settings.set(GemProfit.POWDER_COINS, 1000.0);
        settings.set(GemProfit.MILESTONE_EVERY, 1_000_000L);
        tab("Powders:", " Gemstone: 100");
        wait(60);
        tab("Powders:", " Gemstone: 5,100");
        var milestones = listen("mining.gem_milestone");
        game.warp("mini2", "crystal_hollows", "Apple", ONE);
        tab("Powders:", " Gemstone: 5,100");
        assertEquals(List.of(), milestones);
        wait(60);
        tab("Powders:", " Gemstone: 10,100");
        assertFalse(milestones.isEmpty(), "mined powder still counts");
    }

    @Test void correctedWeightIsNoGain() {
        settings.set(MiningWeight.MISC, false);
        var milestones = listen("mining.weight_milestone");
        collections("0/50");
        open("Your Skills", List.of(icon(22, null, "Mining LIV", "5,141,173.2/5.5M")));
        tab("Powders:", " Mithril: 6,011", " Gemstone: 308,777", " Glacite: 3,766");
        var perks = new ArrayList<SlotItem>();
        HotmCosts.RULES.forEach((name, rule) -> perks.add(icon(perks.size(), null, name, "Level 0/" + rule.cap())));
        open("Heart of the Mountain", perks);
        double before = values.get(WEIGHT).orElseThrow();
        collections("60,000,000/50");
        assertTrue(values.get(WEIGHT).orElseThrow() > before + 100);
        assertTrue(values.get(Id.of("mining.weight_today")).isEmpty());
        assertTrue(values.get(Id.of("mining.weight_session")).isEmpty());
        assertEquals(List.of(), milestones);
        game.accept(new Facts.Chat(GameText.of("+5.1 Mining (120,000,000/0)"), true));
        assertTrue(values.get(Id.of("mining.weight_today")).isPresent(), "live XP still counts");
    }

    private static final ValueKey<Double> WEIGHT =
            ValueKey.of("mining.weight", Double.class);

    private void collections(String line) {
        var items = new ArrayList<SlotItem>();
        for (var row : WeightCosts.DEFAULT.rows()) {
            if (row.group().equals("collection")) items.add(icon(items.size(), row.id(), row.name(), line));
        }
        open("Mining Collections", items);
    }
}
