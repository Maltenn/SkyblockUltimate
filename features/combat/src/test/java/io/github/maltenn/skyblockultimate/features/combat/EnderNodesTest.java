package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.EnderNodes.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class EnderNodesTest {
    private static final String PROFILE = "Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b11";
    private static final String NEST = "ENDER NODE! You found Endermite Nest!";
    private static final String PEARLS = "ENDER NODE! You found 5x Enchanted Ender Pearl!";
    private final Map<String, List<Map<String, Object>>> events = new HashMap<>();
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private Tracker tracker;
    private long now;
    private int watches;
    private int blocks;
    private boolean available = true;
    private Vec3 feet = new Vec3(.5, 64.5, .5);
    private TargetBlock target;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.services().setParticles(new Particles() {
            public boolean available() { return true; }
            public Subscription watch(Set<String> ids) { return () -> {}; }
            public boolean sentAvailable() { return available; }
            public Subscription watchSent(Set<String> ids) {
                assertEquals(Set.of("minecraft:portal", "minecraft:witch"), ids);
                watches++;
                return () -> watches--;
            }
        });
        game.services().setBlockChanges(new BlockChanges() {
            public boolean available() { return true; }
            public Subscription watch(Set<String> ids) {
                if (!ids.contains("minecraft:end_stone")) return () -> {};
                assertTrue(ids.contains("minecraft:obsidian"));
                blocks++;
                return () -> blocks--;
            }
        });
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.of(feet); }
            public boolean targetAvailable() { return true; }
            public Optional<TargetBlock> target() { return Optional.ofNullable(target); }
        });
        settings = game.kernel().services().get(Settings.class);
        values = game.kernel().services().get(Values.class);
        tracker = game.kernel().services().get(Trackers.class).tracker(Id.of("ender_nodes"));
        game.services().triggers().listenAll((id, fields) ->
                events.computeIfAbsent(id.value(), ignored -> new ArrayList<>()).add(fields));
        game.prices().name("PEARL", "Enchanted Ender Pearl").lowestBin("PEARL", 120).npc("PEARL", 10);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("hub");
    }

    @AfterEach
    void healthy() { assertEquals(List.of(), game.errors()); }

    private void location(String island) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, island, null));
    }

    private void chat(String line) { game.accept(new Facts.Chat(GameText.of(line), false)); }

    private void enter() {
        location("combat_3");
        chat(PROFILE);
    }

    @Test
    void gauntletUsesOnlyGuaranteedProceedsAtTheTimeOfEachDrop() {
        enter();
        String found = "ENDER NODE! You found Ender Gauntlet!";
        game.prices().name("ENDER_GAUNTLET", "Ender Gauntlet").bazaar("ESSENCE_DRAGON", 9000, 4000);
        chat(found); // No price for the piece itself.
        assertEquals(11850L, values.get(PROFIT).orElseThrow());
        assertFalse(values.get(UNPRICED).orElseThrow());
        game.prices().npc("ENDER_GAUNTLET", 5000);
        chat(found);
        assertEquals(11850L, events.get("ender_nodes.mined").getLast().get("value"));
        chat(PEARLS);
        now = 30000;
        game.ticks(10);
        assertEquals(24300L, values.get(PROFIT).orElseThrow());
        assertEquals(2916000L, values.get(PROFIT_PER_HOUR).orElseThrow());
        location("hub");
        enter();
        assertTrue(NodeCard.content(values).toString().contains("incl. altar"));
        game.prices().bazaar("ESSENCE_DRAGON", 9000, 1000);
        chat(found);
        assertEquals(29300L, values.get(PROFIT).orElseThrow());
        assertEquals(5000L, events.get("ender_nodes.mined").getLast().get("value"));
    }

    @Test
    void missingEssenceAndIronmanKeepTheNpcPrice() {
        enter();
        game.prices().name("ENDER_GAUNTLET", "Ender Gauntlet").npc("ENDER_GAUNTLET", 5000);
        chat("ENDER NODE! You found Ender Gauntlet!");
        game.prices().bazaar("ESSENCE_DRAGON", 9000, 4000).valuation(Valuation.NPC);
        chat("ENDER NODE! You found Ender Gauntlet!");
        assertEquals(10000L, values.get(PROFIT).orElseThrow());
        assertFalse(NodeCard.content(values).toString().contains("altar"));
    }

    private void packet(String type, Vec3 p) {
        game.kernel().events().post(new ParticleSent(type, p, new Vec3(3, 2, 1), 50, true, now));
    }

    private void burst(Vec3 p, int count) {
        for (int i = 0; i < count; i++) {
            packet(NodeWatch.PORTAL, p);
            packet(NodeWatch.WITCH, p);
        }
    }

    private void node(int x) { burst(new Vec3(x + .5, 65.25, .5), 5); }

    private List<Shape> shapes() { return game.services().worldShapes().shapes(); }

    @Test
    void pausedTrackersCountNoNode() {
        enter();
        chat(PEARLS);
        double coins = tracker.session("coins");
        assertTrue(coins > 0);
        game.services().trackers().setPaused(true);
        chat(PEARLS);
        assertEquals(1, tracker.session("nodes"));
        assertEquals(coins, tracker.total("coins"));
        game.services().trackers().setPaused(false);
        chat(PEARLS);
        assertEquals(2 * coins, tracker.session("coins"));
    }

    @Test
    void previewOffIslandAndFeatureToggle() {
        game.kernel().features().setEverywhere(true);
        assertEquals(0, watches);
        chat(PROFILE);
        chat(PEARLS);
        assertEquals(0, tracker.session("nodes"));
        game.kernel().features().setEverywhere(false);
        enter();
        chat(PEARLS);
        node(1);
        assertEquals(1, watches);
        var enabled = Setting.toggle("combat.ender_nodes.enabled", true);
        settings.set(enabled, false);
        game.kernel().features().refresh();
        assertEquals(0, watches);
        assertEquals(0, blocks);
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(NEAR).isEmpty());
        assertTrue(values.get(MINED).isEmpty());
        settings.set(enabled, true);
        game.kernel().features().refresh();
        assertEquals(1L, values.get(TOTAL).orElseThrow());
    }

    @Test
    void thresholdsExpiryAndStyles() {
        assertEquals(0, watches);
        enter();
        assertEquals(1, watches);
        assertEquals(1, blocks);
        burst(new Vec3(.13, 64.44, .7), 20);
        node(33);
        var p = new Vec3(3.5, 65.25, .5);
        burst(p, 4);
        assertTrue(shapes().isEmpty());
        burst(p, 2);
        assertEquals(List.of(new Shape.Outline(Box.block(3, 64, 0).grow(.002), 0xFFC77DFF, false, false)), shapes());
        assertEquals(1, events.get("ender_nodes.found").size());
        assertEquals(1L, values.get(NEAR).orElseThrow());
        assertEquals(3.0, values.get(NEAREST).orElseThrow());
        settings.set(FILLED, true);
        settings.set(COLOR, "FF112233");
        assertEquals(List.of(new Shape.Outline(Box.block(3, 64, 0).grow(.002), 0xFF112233, true, false)), shapes());
        settings.set(COLOR, "bad");
        assertEquals(0xFFC77DFF, ((Shape.Outline) shapes().getFirst()).argb());
        now = 4999;
        game.ticks(10);
        assertEquals(1, shapes().size());
        now++;
        game.ticks(10);
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(NEAREST).isEmpty());
        node(3);
        settings.set(HOLD, 2L);
        now += 2000;
        game.ticks(10);
        assertTrue(shapes().isEmpty());
        assertEquals(2, events.get("ender_nodes.found").size());
    }

    @Test
    void confirmedTargetThenNearestThenBlockThenServer() {
        enter();
        node(2);
        node(4);
        node(8);
        target = new TargetBlock("minecraft:end_stone", new Vec3(4, 64, 0));
        chat(NEST);
        assertEquals(2, shapes().size());
        assertEquals(2.0, values.get(NEAREST).orElseThrow());
        chat(PEARLS);
        assertEquals(8.0, values.get(NEAREST).orElseThrow());
        target = null;
        chat(NEST);
        assertEquals(1, shapes().size());
        game.kernel().events().post(new BlockChanged("minecraft:obsidian", "minecraft:air", new Vec3(8, 64, 0), now));
        assertTrue(shapes().isEmpty());
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of()));
        node(2);
        assertEquals(1, shapes().size());
        game.accept(new Facts.Location("mini2B", "SKYBLOCK", null, "combat_3", null));
        assertTrue(shapes().isEmpty());
        node(3);
        // The location already named the server, so its sidebar is no news.
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/14/26 m2B"))));
        assertEquals(1, shapes().size());
    }

    @Test
    void limitsMotionAndLifecycle() {
        location("the_end");
        for (int i = 20; i > 0; i--) node(i);
        assertEquals(16, shapes().size());
        assertEquals(Box.block(1, 64, 0).grow(.002), ((Shape.Outline) shapes().getFirst()).box());
        settings.set(RANGE, 8L);
        assertEquals(8, shapes().size());
        feet = feet.add(80, 0, 0);
        game.ticks(10);
        assertTrue(shapes().isEmpty());
        settings.set(OUTLINE, false);
        assertEquals(0, watches);
        assertEquals(0, blocks);
        location("hub");
        enter();
        node(80);
        assertEquals(0, watches);
        assertTrue(shapes().isEmpty());
        chat(NEST);
        assertEquals(1L, values.get(MINED).orElseThrow());
        settings.set(OUTLINE, true);
        node(80);
        assertEquals(1, shapes().size());
        location("hub");
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(NEAR).isEmpty());
        assertEquals(0, watches);
        assertEquals(0, blocks);
    }

    @Test
    void unavailableAndLostHook() {
        available = false;
        enter();
        node(1);
        assertEquals(0, watches);
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(NEAR).isEmpty());
        chat(PEARLS);
        assertEquals(1L, values.get(MINED).orElseThrow());
        available = true;
        game.ticks(10);
        node(1);
        assertFalse(shapes().isEmpty());
        available = false;
        game.ticks(10);
        assertEquals(0, watches);
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(NEAR).isEmpty());
        assertTrue(values.get(NEAREST).isEmpty());
    }

    @Test
    void lootAndQuietCard() {
        location("combat_3");
        chat(PEARLS);
        assertEquals(0, tracker.session("nodes"));
        chat(PROFILE);
        assertEquals(Element.EMPTY, NodeCard.content(values));
        chat(PEARLS);
        chat(NEST);
        chat("ENDER NODE! You found Enderman!");
        assertEquals(3L, values.get(MINED).orElseThrow());
        assertEquals(1L, values.get(NESTS).orElseThrow());
        assertEquals(5, tracker.session("drop_enchanted_ender_pearl"));
        assertEquals(600L, values.get(PROFIT).orElseThrow());
        assertEquals("Enchanted Ender Pearl 5 · Enderman Pet 1", values.get(DROPS).orElseThrow());
        assertTrue(values.get(UNPRICED).orElseThrow());
        assertEquals(1, tracker.session("unpriced"));
        assertEquals(3, events.get("ender_nodes.mined").size());
        assertEquals(-1L, events.get("ender_nodes.mined").getLast().get("value"));
        assertEquals(1L, events.get("ender_nodes.nest").getFirst().get("session"));
        assertTrue(NodeCard.content(values).toString().contains("1 without a price"));
        now = 30000;
        game.ticks(10);
        assertEquals(360.0, values.get(PER_HOUR).orElseThrow());
        assertEquals(72000L, values.get(PROFIT_PER_HOUR).orElseThrow());
        settings.set(HUD, false);
        assertEquals(Element.EMPTY, NodeCard.content(values));
        game.prices().valuation(Valuation.NPC);
        chat(PEARLS);
        assertEquals(650L, values.get(PROFIT).orElseThrow());
        settings.set(HUD, true);
        assertTrue(NodeCard.content(values).toString().contains("NPC prices"));
        settings.set(TRACKER, false);
        chat(NEST);
        assertTrue(values.get(MINED).isEmpty());
        settings.set(TRACKER, true);
        assertEquals(4L, values.get(MINED).orElseThrow());
        tracker.resetSession();
        game.ticks(10);
        assertEquals(Element.EMPTY, NodeCard.content(values));
        assertEquals(4L, values.get(TOTAL).orElseThrow());
        assertTrue(game.alerts().isEmpty());
    }

    @Test
    void profileSwitch() {
        enter();
        chat(PEARLS);
        node(3);
        chat("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b12");
        assertTrue(shapes().isEmpty());
        assertEquals(0L, values.get(TOTAL).orElseThrow());
        chat(NEST);
        chat(NEST);
        assertEquals(2L, values.get(TOTAL).orElseThrow());
        chat(PROFILE);
        assertEquals(1L, values.get(TOTAL).orElseThrow());
        assertEquals(0L, values.get(MINED).orElseThrow());
        assertEquals(5, tracker.total("drop_enchanted_ender_pearl"));
    }

    private void sackLine(int count) {
        game.accept(new Facts.Chat(GameText.of("[Sacks] +" + count + " items. (Last 30s.)"), false,
                List.of("Added items:\n  +" + count + " Mite Gel (Combat Sack)")));
    }

    @Test
    void miteGelCountsAfterANest() {
        enter();
        game.prices().name("MITE_GEL", "Mite Gel").npc("MITE_GEL", 7).lowestBin("MITE_GEL", 50);
        var gain = new io.github.maltenn.skyblockultimate.api.item.ItemGained("MITE_GEL", "MITE_GEL", "Mite Gel", 2);
        game.kernel().events().post(gain);
        assertEquals(0, tracker.session("drop_mite_gel"));
        chat(NEST);
        game.kernel().events().post(gain);
        assertEquals(2, tracker.session("drop_mite_gel"));
        game.accept(new Facts.Chat(GameText.of("[Sacks] +3 items. (Last 30s.)"), false,
                List.of("Added items:\n  +3 Mite Gel (Combat Sack)")));
        assertEquals(5, tracker.session("drop_mite_gel"));
        // Four go from the bag into the sack: the sack line is no new drop, the fifth in it is.
        game.kernel().events().post(new io.github.maltenn.skyblockultimate.api.item.InventoryShifted(Map.of("MITE_GEL", -3)));
        game.kernel().events().post(new io.github.maltenn.skyblockultimate.api.item.ItemLost("MITE_GEL", "MITE_GEL", "Mite Gel", 1));
        sackLine(4);
        assertEquals(5, tracker.session("drop_mite_gel"));
        game.kernel().events().post(new io.github.maltenn.skyblockultimate.api.item.ItemLost("MITE_GEL", "MITE_GEL", "Mite Gel", 1));
        sackLine(2);
        assertEquals(6, tracker.session("drop_mite_gel"));
        now += 200_000;
        game.kernel().events().post(gain);
        assertEquals(6, tracker.session("drop_mite_gel"));
    }

    @Test
    void soldOrDroppedMiteGelDoesNotHideNewGel() {
        enter();
        chat(NEST);
        game.kernel().events().post(new io.github.maltenn.skyblockultimate.api.item.InventoryShifted(Map.of("MITE_GEL", -3)));
        game.kernel().events().post(new io.github.maltenn.skyblockultimate.api.item.ItemLost("MITE_GEL", "MITE_GEL", "Mite Gel", 1));
        now += 30_000;
        sackLine(1);
        assertEquals(0, tracker.session("drop_mite_gel"));
        // No sack ever told of the other three.
        now += 30_000;
        sackLine(3);
        assertEquals(3, tracker.session("drop_mite_gel"));
    }
}
