package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class DistanceEnchantsTest {
    @TempDir Path folder;
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private Values values;
    private ValuePublisher<SkyblockItem> hand;
    private List<ValuePublisher<SkyblockItem>> armor;
    private final List<String> events = new ArrayList<>();

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.session().values();
        hand = values.publish(SkyblockValues.HELD_ITEM);
        armor = List.of(SkyblockValues.ARMOR_HELMET, SkyblockValues.ARMOR_CHESTPLATE,
                SkyblockValues.ARMOR_LEGGINGS, SkyblockValues.ARMOR_BOOTS).stream().map(values::publish).toList();
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        for (String id : List.of("legion.cap_reached", "legion.cap_lost", "legion.changed", "bobbin.cap_reached",
                "chumcap.cap_reached", "chumcap.cap_lost")) {
            game.services().triggers().listen(Id.of(id), fields -> events.add(id));
        }
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private SkyblockItem piece(DistanceEnchant kind) {
        return ItemReader.read(Map.of("id", "TEST", "enchantments", Map.of(kind.enchantId(), 5)),
                "Armor", List.of(), 1).orElseThrow();
    }

    private void scan(int players, double distance, int hooks) {
        var bodies = new ArrayList<SeenEntity>();
        for (int i = 0; i < players + 3; i++) {
            bodies.add(new SeenEntity(i, SeenEntity.BODY, "minecraft:player", distance, 64, 0, 1, 2,
                    i < players ? "real" : "npc", 1L));
        }
        for (int i = 0; i < hooks; i++) {
            bodies.add(new SeenEntity(100 + i, SeenEntity.BODY, "minecraft:fishing_bobber",
                    1, 64, 1, 1, 1, i == 0 ? "own" : null, 1L));
        }
        game.accept(new Facts.Entities("Me", 0, 64, 0, bodies));
    }

    private long count(String key) {
        return values.get(ValueKey.of(key, Long.class)).orElse(-1L);
    }

    private double bonus(String key) {
        return values.get(ValueKey.of(key, Double.class)).orElseThrow();
    }

    @Test
    void armorAndEdgesFollowCurrentScan() {
        armor.forEach(slot -> slot.set(piece(DistanceEnchant.LEGION)));
        scan(12, 10, 4);
        assertEquals(12, count("legion.players"));
        assertEquals(8, count("legion.needed"));
        assertEquals(20, count("legion.levels"));
        assertEquals(16.8, bonus("legion.bonus"));
        assertEquals(28, bonus("legion.bonus_max"));
        assertEquals(-1, count("bobbin.bobbers"));
        scan(12, 32, 0);
        assertEquals(0, count("legion.players"));
        scan(25, 1, 0);
        scan(25, 1, 0);
        assertEquals(20, count("legion.players"));
        assertEquals(25, count("legion.players_seen"));
        now = now.plusSeconds(1);
        scan(16, 1, 0);
        scan(16, 1, 0);
        assertEquals(List.of("legion.changed", "legion.cap_reached", "legion.cap_lost", "legion.changed"), events);
        assertEquals(0, alerts());
        armor.forEach(ValuePublisher::clear);
        assertEquals(-1, count("legion.players"));
        assertTrue(values.get(ValueKey.of("legion.bonus", Double.class)).isEmpty());
        assertTrue(game.session().mobs().watchedBodies().isEmpty());
        game.kernel().settings().set(DistanceEnchants.ALWAYS, true);
        scan(5, 1, 0);
        assertEquals(5, count("legion.players"));
        assertEquals(0, bonus("legion.bonus"));
    }

    private void buckets(int n) {
        var tags = new ArrayList<SeenEntity>();
        for (int i = 0; i < n; i++) {
            tags.add(new SeenEntity(i, SeenEntity.NAME_TAG, (i == 0 ? "Me" : "Sam") + "'s Chumcap Bucket",
                    3, 64, 0, 1, 1, null, 1L));
        }
        game.accept(new Facts.Entities("Me", 0, 64, 0, tags));
    }

    private void hold(String id) {
        hand.set(ItemReader.read(Map.of("id", id), "Rod", List.of(), 1).orElseThrow());
    }

    @Test
    void rodWindowAndOptInControlDemand() {
        hold("FISHING_ROD");
        buckets(3);
        assertFalse(game.session().mobs().wanted());
        assertEquals(-1, count("chumcap.buckets"));
        game.kernel().settings().set(DistanceEnchants.CHUMCAP, true);
        assertTrue(game.session().mobs().wanted());
        buckets(3);
        assertEquals(12, count("chumcap.speed"));
        assertTrue(values.get(ValueKey.of("chumcap.own", Boolean.class)).orElseThrow());
        assertNotEquals(Element.EMPTY, DistanceEnchants.content(values));
        hold("WEAPON");
        now = now.plusSeconds(60);
        buckets(2);
        assertEquals(2, count("chumcap.buckets"));
        now = now.plusMillis(1);
        buckets(4);
        assertFalse(game.session().mobs().wanted());
        assertEquals(-1, count("chumcap.speed"));
        for (String id : List.of("DIRT_ROD", "BLAZE_ROD", "ENCHANTED_BLAZE_ROD")) {
            hold(id);
            assertFalse(game.session().mobs().wanted());
        }
        hold("THE_SHREDDER");
        buckets(4);
        assertTrue(events.isEmpty());
        assertEquals(4, count("chumcap.buckets"));
        game.kernel().settings().set(DistanceEnchants.CHUMCAP, false);
        assertFalse(game.session().mobs().wanted());
        assertEquals(Element.EMPTY, DistanceEnchants.content(values));
    }

    @Test
    void capTransitionsAreQuietOnWarpAndIslandChange() {
        game.kernel().settings().set(DistanceEnchants.CHUMCAP, true);
        assertFalse(game.session().mobs().wanted());
        hold("ROD_OF_THE_SEA");
        buckets(0);
        buckets(4);
        buckets(6);
        assertEquals(6, count("chumcap.buckets_seen"));
        assertEquals(16, count("chumcap.speed"));
        buckets(0);
        buckets(0);
        assertEquals(Element.EMPTY, DistanceEnchants.content(values));
        assertEquals(List.of("chumcap.cap_reached", "chumcap.cap_lost"), events);
        events.clear();
        game.warp("mini2", "fishing_1", "Apple", "00112233445566778899aabbccddeeff");
        hold("ROD_OF_THE_SEA");
        buckets(4);
        assertEquals(4, count("chumcap.buckets"));
        game.accept(new Facts.Location("mini3", "SKYBLOCK", null, "crimson_isle", null));
        hold("FISHING_ROD");
        buckets(4);
        assertEquals(-1, count("chumcap.buckets"));
        assertFalse(game.session().mobs().wanted());
        assertTrue(events.isEmpty());
    }

    @Test
    void bucketOnlyCardSurvivesBodyFailure() {
        game.session().mobs().bodiesAvailable(false);
        game.kernel().settings().set(DistanceEnchants.CHUMCAP, true);
        hold("FISHING_ROD");
        buckets(2);
        var unavailable = ValueKey.of("everyday.distance_enchants.unavailable", Boolean.class);
        assertTrue(values.get(unavailable).isEmpty());
        assertNotEquals(Element.EMPTY, DistanceEnchants.content(values));
        armor.getFirst().set(piece(DistanceEnchant.LEGION));
        buckets(3);
        assertTrue(values.get(unavailable).orElseThrow());
        assertEquals(3, count("chumcap.buckets"));
        game.kernel().settings().set(DistanceEnchants.CHUMCAP, false);
        assertTrue(game.session().mobs().wanted());
        assertEquals(-1, count("chumcap.buckets"));
    }

    private long alerts() {
        return values.get(ValueKey.of("sbu.alert.line", String.class)).filter("Legion is full"::equals)
                .map(line -> count("sbu.alert.line_count")).orElse(0L);
    }

    @Test
    void alertRearmsOnlyThreeBelowCap() {
        game.kernel().settings().set(DistanceEnchants.ALERT, true);
        armor.getFirst().set(piece(DistanceEnchant.LEGION));
        for (int n : List.of(19, 20, 18, 20, 17, 20)) scan(n, 1, 0);
        assertEquals(2, alerts());
        assertEquals(3, Collections.frequency(events, "legion.cap_reached"));
    }

    @Test
    void hookOwnershipChangesImmediately() {
        armor.getLast().set(piece(DistanceEnchant.BOBBIN));
        scan(2, 1, 4);
        assertEquals(4, count("bobbin.bobbers"));
        assertEquals(4.0, bonus("bobbin.bonus"));
        game.kernel().settings().set(DistanceEnchants.OWN, false);
        assertEquals(3, count("bobbin.bobbers"));
        scan(0, 1, 13);
        assertEquals(12, count("bobbin.bobbers_seen"));
        assertEquals(5, count("bobbin.bobbers"));
        assertEquals(List.of("bobbin.cap_reached"), events);
        game.kernel().settings().set(DistanceEnchants.BOBBIN, false);
        assertEquals(-1, count("bobbin.bobbers"));
        assertTrue(game.session().mobs().watchedBodies().isEmpty());
    }

    @Test
    void warpForgetsEdgeAndCaptureFailureClearsValues() {
        armor.getFirst().set(piece(DistanceEnchant.LEGION));
        scan(1, 30, 0);
        scan(1, 30.5, 0);
        assertEquals(1, count("legion.players"));
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "garden", null));
        scan(1, 30.5, 0);
        assertEquals(0, count("legion.players"));
        game.session().mobs().bodiesAvailable(false);
        scan(3, 1, 0);
        assertEquals(-1, count("legion.players"));
        assertNotEquals(Element.EMPTY, DistanceEnchants.content(values));
    }

    @Test
    void previewOnlyWithoutArmor() {
        assertEquals(Element.EMPTY, DistanceEnchants.content(values));
        assertNotEquals(Element.EMPTY, DistanceEnchants.content(DistanceEnchants.widget().previewReader()));
    }
}
