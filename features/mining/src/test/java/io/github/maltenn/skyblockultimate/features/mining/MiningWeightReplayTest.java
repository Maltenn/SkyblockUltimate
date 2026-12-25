package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.io.TempDir;

class MiningWeightReplayTest {
    private Instant now = Instant.parse("2026-12-14T12:00:00Z");
    private ReplayHarness game;
    private Values values;

    private void warp(String island) {
        game.accept(new Facts.Location("mini12B", "SKYBLOCK", null, island, null));
    }

    private void profile(int n) {
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-00000000000" + n), false));
    }

    private void open(String title, List<SlotItem> items) {
        game.menuInTwoParts(1, title, items);
    }

    private SlotItem icon(int slot, String id, String name, String line) {
        return new SlotItem(slot, "minecraft:stone", id, 1, GameText.of(name), List.of(GameText.of(line)));
    }

    private void powder() {
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of("               Info",
                "Area: Dwarven Mines", " Server: mini12B", "Powders:", " Mithril: 6,011", " Gemstone: 308,777",
                " Glacite: 3,766").stream().map(GameText::of).toList()));
    }

    private void xp(String total) {
        game.accept(new Facts.Chat(GameText.of("+5.1 Mining (" + total + "/0)"), true));
    }

    @Test
    void beforeIdentificationAndMiscCounters(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        var services = game.kernel().services();
        values = services.get(Values.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        warp("hub");
        game.accept(new Facts.Chat(GameText.of("+3.2 Mining (5,141,173.2/5.5M)"), true));
        profile(1);
        assertEquals(33.05, values.get(Id.of("mining.weight_experience")).orElseThrow());
        try (var family = values.publish(ValueKey.of("bestiary.family", String.class));
             var kills = values.publish(ValueKey.of("bestiary.kills", Long.class));
             var count = values.publish(Scatha.SCATHAS_SESSION);
             var runs = values.publish(CrystalNucleus.RUNS)) {
            count.set(4L);
            runs.set(2L);
            family.set("Scatha");
            kills.set(120L);
            open("Bestiary", List.of(icon(4, null, "Scatha", "")));
            assertEquals(15.0, values.get(Id.of("mining.weight_misc")).orElseThrow());
            count.set(5L);
            runs.set(3L);
            assertEquals(15.38, values.get(Id.of("mining.weight_misc")).orElseThrow());
            assertEquals(1, services.get(Trackers.class).tracker(Id.of("mining_weight")).total("nucleus"));
            assertTrue(values.get(Id.of("mining.weight_per_hour")).isEmpty());
        }
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    /** The Bestiary has one family for both worms, with one count (#1454). */
    @Test
    void theStonewormFamilyFillsBothWorms(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        String apple = "00000000-0000-0000-0000-000000000001";
        game.warp("mini1", "hub", "Apple", apple);
        try (var family = values.publish(ValueKey.of("bestiary.family", String.class));
             var kills = values.publish(ValueKey.of("bestiary.kills", Long.class))) {
            family.set("Stoneworm");
            kills.set(500L);
            open("Bestiary", List.of(icon(4, null, "Stoneworm", "")));
        }
        // 100 Scathas at 8 each and 400 worms at 12 each.
        assertEquals(12.5 + 33.34, (Double) values.get(Id.of("mining.weight_misc")).orElseThrow(), 0.001);
        assertFalse(values.get(Id.of("mining.weight_missing")).map(Object::toString).orElse("").contains("Scatha"));
        game.warp("mini2", "crystal_hollows", "Apple", apple);
        assertEquals(12.5 + 33.34, (Double) values.get(Id.of("mining.weight_misc")).orElseThrow(), 0.001);
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    @Test
    void menusLiveGainsWarpsAndProfiles(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        var services = game.kernel().services();
        values = services.get(Values.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        warp("hub");
        profile(1);
        var tracker = services.get(Trackers.class).tracker(Id.of("mining_weight"));
        var events = new ArrayList<String>();
        services.get(Triggers.class).listenAll((id, fields) -> {
            if (id.value().startsWith("mining.weight")) events.add(id.value());
        });
        services.get(Settings.class).set(MiningWeight.MISC, false);
        assertTrue(values.get(WeightCard.KEY).isEmpty());
        assertTrue(values.get(Id.of("mining.weight")).isEmpty());
        var items = new ArrayList<SlotItem>();
        for (var row : WeightCosts.DEFAULT.rows()) {
            if (row.group().equals("collection")) items.add(icon(items.size(), row.id(), row.name(), "0/50"));
        }
        open("Mining Collections", items);
        open("Your Skills", List.of(icon(22, null, "Mining LIV", "5,141,173.2/5.5M")));
        assertTrue(values.get(WeightCard.KEY).isEmpty());
        assertEquals(33.05, values.get(Id.of("mining.weight")).orElseThrow());
        warp("mining_3");
        powder();
        assertEquals("1,415.06", WeightCard.format(141_506));
        assertEquals("−1,000.10", WeightCard.format(-100_010));
        var card = values.get(WeightCard.KEY).orElseThrow();
        assertTrue(card.score().startsWith("at least "));
        assertTrue(MiningTest.plain(card.render(true)).contains("Open your HotM menu"));
        assertFalse(MiningTest.plain(card.render(false)).contains("Open your HotM menu"));
        var icons = new ArrayList<SlotItem>();
        HotmCosts.RULES.forEach((name, rule) -> icons.add(icon(icons.size(), null, name, "Level 0/" + rule.cap())));
        open("Heart of the Mountain", icons);
        assertEquals(List.of("mining.weight_complete"), events);
        assertEquals(true, values.get(Id.of("mining.weight_complete")).orElseThrow());
        assertEquals(0, tracker.session("live"));
        xp("120,000,000");
        now = now.plusSeconds(30);
        xp("120,024,000");
        assertEquals(1696, tracker.session("live"));
        assertTrue(values.get(Id.of("mining.weight_per_hour")).isPresent());
        assertEquals(values.get(Id.of("mining.weight_session")), values.get(Id.of("mining.weight_today")));
        assertTrue(values.get(Id.of("mining.weight_session")).isPresent());
        for (String island : List.of("hub", "mining_3", "mining_1", "mining_2", "crystal_hollows",
                "mineshaft", "dynamic", "garden")) {
            warp(island);
            if (island.equals("mining_3")) {
                powder();
                xp("120,024,000");
            }
            assertEquals(!List.of("hub", "dynamic", "garden").contains(island),
                    values.get(WeightCard.KEY).isPresent(), island);
        }
        assertEquals(1696, tracker.session("live"));
        assertEquals(List.of("mining.weight_complete", "mining.weight_milestone"), events);
        assertTrue(game.alerts().isEmpty(), game.alerts().toString());
        // Midnight passes while the player rests.
        now = now.plus(java.time.Duration.ofDays(1));
        game.ticks(1200);
        assertTrue(values.get(Id.of("mining.weight_today")).isEmpty());
        assertTrue(values.get(Id.of("mining.weight_session")).isPresent());
        profile(2);
        assertTrue(values.get(Id.of("mining.weight")).isEmpty());
        profile(1);
        assertEquals(50.01, values.get(Id.of("mining.weight_experience")).orElseThrow());
        assertTrue(values.get(Id.of("mining.weight_session")).isEmpty());
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    @Test
    void aHeartResetDoesNotDoubleThePowder(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        game.warp("mini12B", "mining_3", "Apple", "00000000-0000-0000-0000-000000000001");
        var icons = new ArrayList<SlotItem>();
        HotmCosts.RULES.forEach((name, rule) -> icons.add(icon(icons.size(), null, name, "Level " + rule.cap())));
        open("Heart of the Mountain", icons);
        powder();
        double before = values.get(Id.of("mining.weight_powder")).map(Double.class::cast).orElseThrow();
        long spent = values.get(ValueKey.of("mining.hotm_spent_gemstone", Long.class)).orElseThrow();
        now = now.plusSeconds(5);
        game.accept(new Facts.Chat(GameText.of(
                "Reset your Heart of the Mountain! Your Perks and Abilities have been reset."), false));
        now = now.plusSeconds(2);
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of("               Info",
                "Area: Dwarven Mines", " Server: mini12B", "Powders:", " Mithril: 6,011",
                " Gemstone: " + (308_777 + spent), " Glacite: 3,766").stream().map(GameText::of).toList()));
        assertEquals(before, values.get(Id.of("mining.weight_powder")).orElseThrow());
        // The same after the next warp, from the saved inputs.
        game.warp("mini13B", "mining_3", "Apple", "00000000-0000-0000-0000-000000000001");
        assertEquals(before, values.get(Id.of("mining.weight_powder")).orElseThrow());
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    @Test
    void experienceSavedOnItsOwnSurvivesAWarp(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        warp("mining_3");
        profile(1);
        for (String total : List.of("120,000,000", "120,012,000", "120,024,000")) {
            xp(total);
            now = now.plusMillis(100);
        }
        var before = values.get(Id.of("mining.weight_experience")).orElseThrow();
        warp("hub");
        profile(1);
        assertEquals(before, values.get(Id.of("mining.weight_experience")).orElseThrow());
        // The whole list, written later, wins over the single reading.
        powder();
        warp("mining_3");
        profile(1);
        assertEquals(before, values.get(Id.of("mining.weight_experience")).orElseThrow());
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }
}
