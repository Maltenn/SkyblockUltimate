package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.SoundHeard;
import io.github.maltenn.skyblockultimate.api.world.Sounds;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FishingNoticesTest {
    private static final String CHUM = "Automatically picked up the Chum Bucket you left back there!";
    private static final String GHAST = "minecraft:entity.ghast.ambient";
    private static final String PROFILE = "00000000-0000-0000-0000-000000000001";
    private final List<Map<String, Object>> buckets = new ArrayList<>();
    private final List<Map<String, Object>> changes = new ArrayList<>();
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private ValuePublisher<Long> bobber;
    private int watches;
    private int stopped;
    private long dolphin;

    @BeforeEach
    void start(@TempDir Path folder) {
        var m = new GeneratedModule().modules().getFirst();
        var ids = Set.of(Id.of("fishing.notices"), Id.of("fishing.mute"));
        game = ReplayHarness.withServices(folder, () -> now, new ModuleDescriptor(m.id(), m.dependsOn(),
                m.features().stream().filter(f -> ids.contains(f.id())).toList()));
        game.services().setSounds(new Sounds() {
            @Override public boolean available() { return true; }
            @Override public boolean quietAvailable() { return true; }
            @Override public Subscription watch(Set<String> ids) {
                assertEquals(Set.of(GHAST), ids);
                assertEquals(0, watches++);
                return () -> watches--;
            }
            @Override public void quietCurrent(SoundHeard play) { stopped++; }
            @Override public Subscription quiet(Sounds.Exact rule) {
                assertEquals(new Sounds.Exact(Set.of("minecraft:entity.parrot.ambient"), 0, Float.MAX_VALUE, 1.5f, 2, 3000), rule);
                return () -> {};
            }
            @Override public long quieted(Set<String> ids) { return dolphin; }
        });
        settings = game.kernel().settings();
        settings.set(Setting.toggle("fishing.mute.enabled", false), true);
        game.warp("mini1", "fishing_1", "Apple", PROFILE);
        values = game.kernel().services().get(Values.class);
        bobber = values.publish(SkyblockValues.BOBBER_TENTHS);
        game.services().triggers().listen(Id.of("fishing.bucket_returned"), buckets::add);
        game.services().triggers().listen(Id.of("fishing.light_changed"), changes::add);
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void cast() {
        bobber.set(1L);
        bobber.clear();
    }

    private void chat(String text) {
        game.accept(new Facts.Chat(GameText.of(text), false));
    }

    private void time(String clock) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                clock.isEmpty() ? List.of() : List.of(GameText.of(clock))));
    }

    private List<String> lines() {
        return game.said().stream().map(s -> s.substring(s.indexOf(": ") + 2)).toList();
    }

    @Test
    void bothBucketsAndRepeatedPickup() {
        chat(CHUM);
        assertTrue(lines().isEmpty());
        cast();
        chat("Player: " + CHUM);
        chat(CHUM);
        chat(CHUM);
        chat(CHUM.replace("Chum", "Chumcap"));
        assertEquals(List.of("Chum Bucket is back · place it again", "Chum Bucket is back · place it again",
                "Chumcap Bucket is back · place it again"), lines());
        assertEquals(Map.of("bucket", "Chumcap Bucket"), buckets.getLast());
        assertTrue(game.alerts().isEmpty());
        settings.set(FishingNotices.BUCKET, false);
        chat(CHUM);
        settings.set(FishingNotices.BUCKET, true);
        now = now.plusSeconds(300);
        chat(CHUM);
        assertEquals(6, buckets.size());
        assertEquals(3, lines().size());
    }

    @Test
    void clockBoundariesAndMissingSidebar() {
        settings.set(FishingNotices.LIGHT, "always");
        cast();
        time("6:00am ☀");
        time("12:00pm");
        assertFalse(values.get(FishingNotices.NIGHT).orElseThrow());
        time("6:50pm");
        time("7:00pm");
        time("12:00am");
        assertTrue(values.get(FishingNotices.NIGHT).orElseThrow());
        time("5:50am ☽");
        now = now.plusSeconds(60);
        time("6:10am ☀");
        time("");
        assertTrue(values.get(FishingNotices.NIGHT).isEmpty());
        now = now.plusSeconds(120);
        time("7:10pm");
        assertEquals(List.of("Night started", "Day started"), lines());
        assertEquals(List.of(Map.of("phase", "Night"), Map.of("phase", "Day")), changes);
    }

    @Test
    void allBaitChoices() {
        var bait = values.publish(FishingBait.TYPE);
        time("5:50am");
        time("6:00am");
        time("7:00pm");
        assertTrue(changes.isEmpty());
        cast();
        List<String> expected = new ArrayList<>();
        for (String mode : List.of("bait", "always", "off")) {
            settings.set(FishingNotices.LIGHT, mode);
            for (String name : List.of("Light Bait", "Dark Bait", "Fish Bait", "",
                    BaitReadings.name("LIGHT_BAIT"), BaitReadings.name("DARK_BAIT"))) {
                if (name.isEmpty()) bait.clear();
                else bait.set(name);
                time("5:50am");
                time("6:00am");
                time("6:50pm");
                time("7:00pm");
                if (!mode.equals("off")) {
                    if (name.equals("Dark Bait")) expected.add("Day · switch to Light Bait");
                    else if (mode.equals("always")) expected.add("Day started");
                    if (name.equals("Light Bait")) expected.add("Night · switch to Dark Bait");
                    else if (mode.equals("always")) expected.add("Night started");
                }
                assertEquals(expected, lines());
            }
        }
        assertEquals(36, changes.size());
    }

    @Test
    void warpAndProfileForgetCastAndClock() {
        settings.set(FishingNotices.LIGHT, "always");
        cast();
        time("6:50pm");
        game.warp("mini2", "fishing_1", "Apple", PROFILE);
        chat(CHUM);
        assertEquals(0, watches);
        cast();
        time("7:00pm");
        chat("Profile ID: 00000000-0000-0000-0000-000000000002");
        chat(CHUM);
        assertEquals(0, watches);
        cast();
        time("6:00am");
        assertTrue(changes.isEmpty());
        assertTrue(lines().isEmpty());
        settings.set(FishingNotices.SOUND, true);
        chat(CHUM);
        assertEquals(List.of("sound PING"), game.alerts());
    }

    private void play(String id, float pitch, float volume, boolean relative) {
        game.kernel().events().post(new SoundHeard(id, pitch, volume, new Vec3(1, 2, 3), relative, now.toEpochMilli()));
    }

    @Test
    void bansheeAndDolphinCountIndependently() {
        assertEquals(0, watches);
        play(GHAST, 12 / 63f, 1, false);
        cast();
        assertEquals(1, watches);
        assertTrue(values.get(FishMute.ACTIVE).orElseThrow());
        var pet = values.publish(ValueKey.of("pet.name", String.class));
        pet.set("Dolphin");
        dolphin = 2;
        for (int i = 12; i <= 31; i++) play(GHAST, i / 63f, 1, false);
        pet.clear();
        play(GHAST, 12 / 63f + 0.00049f, 1, false);
        for (float pitch : List.of(11 / 63f, 12.5f / 63, 32 / 63f, 1f, 12 / 63f + 0.00051f)) {
            play(GHAST, pitch, 1, false);
        }
        play(GHAST, 31 / 63f, 0.15f, false);
        play(GHAST, 31 / 63f, 1, true);
        play("minecraft:entity.ghast.hurt", 31 / 63f, 1, false);
        assertEquals(21, stopped);
        game.ticks(20);
        assertEquals(23L, values.get(FishMute.MUTED).orElseThrow());
        assertEquals(23L, values.get(FishMute.TOTAL).orElseThrow());
        assertTrue(values.get(FishMute.AVAILABLE).orElseThrow());
        settings.set(FishMute.BANSHEE, "keep");
        settings.set(FishMute.DOLPHIN, "keep");
        assertEquals(0, watches);
        assertFalse(values.get(FishMute.ACTIVE).orElseThrow());
        play(GHAST, 31 / 63f, 1, false);
        assertEquals(21, stopped);
    }

    @Test
    void clockReturnsAtSameTimeAndDamagedLabelsDoNotRestoreFishing() {
        game.services().trackers().tracker(Id.of("fishing.mute")).setLabel("muted", "damaged");
        cast();
        time("5:50am");
        time("");
        assertTrue(values.get(FishingNotices.NIGHT).isEmpty());
        time("5:50am");
        assertTrue(values.get(FishingNotices.NIGHT).orElseThrow());
        game.warp("mini3", "fishing_1", "Apple", PROFILE);
        time("6:00am");
        play(GHAST, 12 / 63f, 1, false);
        chat(CHUM);
        assertTrue(lines().isEmpty());
        assertTrue(changes.isEmpty());
        assertEquals(0, stopped);
        cast();
        play(GHAST, 12 / 63f, 1, false);
        assertEquals(1, stopped);
    }

    @Test
    void serverSwitchWithoutDisconnectNeedsAnotherCastAndBaseline() {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "fishing_1", null));
        cast();
        time("6:50pm");
        game.accept(new Facts.Location("mini2B", "SKYBLOCK", null, "fishing_1", null));
        assertTrue(values.get(FishingNotices.NIGHT).isEmpty());
        chat(CHUM);
        assertEquals(0, watches);
        cast();
        time("7:00pm");
        assertTrue(changes.isEmpty());
        assertTrue(lines().isEmpty());
    }

    @Test
    void expiresAndStaysLocalToBayou() {
        cast();
        now = now.plusSeconds(300);
        play(GHAST, 15 / 63f, 1, false);
        game.ticks(20);
        assertEquals(0, watches);
        assertFalse(values.get(FishMute.ACTIVE).orElseThrow());
        game.warp("mini2", "hub", "Apple", PROFILE);
        cast();
        assertEquals(0, watches);
        play(GHAST, 15 / 63f, 1, false);
        assertEquals(0, stopped);
    }

    @Test
    void namesTheCreatureThatKilledYou() {
        var deaths = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("fishing.killed"), deaths::add);
        chat(" ☠ You were killed by Jawbus Follower.");
        assertEquals(List.of("Jawbus Follower killed you"), lines());
        assertEquals(Map.of("name", "Jawbus Follower", "creature", "Lord Jawbus", "species", "lord_jawbus",
                "rarity", "mythic"), deaths.getLast());
        chat(" ☠ You were killed by Squid.");
        chat(" ☠ You were killed by Ashfang.");
        chat(" ☠ ZeroHazel was killed by Thunder.");
        chat("Player: ☠ You were killed by Thunder.");
        chat(" ☠ You were killed by Thunder and became a ghost.");
        assertEquals(1, deaths.size(), "a common name counts only after a cast");
        game.warp("mini2", "crimson_isle", "Apple", PROFILE);
        cast();
        chat(" ☠ You were killed by Squid.");
        settings.set(FishingNotices.KILLED, false);
        chat(" ☠ You were killed by Thunder.");
        assertEquals(List.of("Jawbus Follower killed you", "Squid killed you"), lines());
        assertEquals("thunder", deaths.getLast().get("species"));
        assertTrue(game.alerts().isEmpty());
    }

    @Test
    void wormTheFishIsReportedOnceAndOnlyWithADirtRod() {
        var seen = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("fishing.worm_the_fish"), seen::add);
        var ground = game.services().groundItems();
        var held = values.publish(SkyblockValues.HELD_ITEM);
        held.set(RodKindTest.item("ROD_OF_THE_SEA", "FISHING ROD"));
        assertFalse(ground.wanted());
        held.set(RodKindTest.item("DIRT_ROD", "FISHING ROD"));
        assertTrue(ground.wanted());
        var worm = new io.github.maltenn.skyblockultimate.api.world.GroundItem(7,
                RodKindTest.item("WORM_THE_FISH", ""), new Vec3(1, 64, 1));
        var dirt = new io.github.maltenn.skyblockultimate.api.world.GroundItem(8,
                RodKindTest.item("DIRT", ""), new Vec3(1, 64, 1));
        ground.update(List.of(dirt));
        game.ticks(5);
        assertTrue(lines().isEmpty());
        ground.update(List.of(worm, dirt));
        game.ticks(5);
        ground.update(List.of(worm));
        game.ticks(5);
        assertEquals(List.of("Worm the Fish · pick it up"), lines());
        assertEquals(1, seen.size());
        settings.set(FishingNotices.WORM, false);
        assertFalse(ground.wanted());
    }
}
