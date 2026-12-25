package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Party;
import io.github.maltenn.skyblockultimate.api.skyblock.PartyChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.PartyInfo;
import io.github.maltenn.skyblockultimate.api.skyblock.PartyMember;
import io.github.maltenn.skyblockultimate.api.skyblock.PartyRole;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FishingClutterTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("fishing.clutter.enabled", false);
    private Instant now = Instant.EPOCH;
    private ReplayHarness replay;
    private Settings settings;
    private Values values;
    private RenderLimits limits;

    @BeforeEach
    void start(@TempDir Path folder) {
        replay = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().getFirst());
        replay.accept(new Facts.HypixelHello("PRODUCTION"));
        replay.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        values = replay.kernel().services().get(Values.class);
        settings = replay.kernel().services().get(Settings.class);
        limits = replay.services().renderLimits();
        assertFalse(settings.get(ENABLED));
        settings.set(ENABLED, true);
        replay.kernel().features().refresh();
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), replay.errors());
    }

    @Test
    void lingerStartsWhenBothSignalsEnd() {
        var bobber = values.publish(SkyblockValues.BOBBER_TENTHS);
        assertTrue(limits.current().none());
        assertFalse(values.get(FishingClutter.ACTIVE).orElseThrow());
        bobber.set(0L);
        assertTrue(limits.current().hideOtherBobbers());
        assertTrue(values.get(FishingClutter.ACTIVE).orElseThrow());
        bobber.clear();
        now = now.plusSeconds(21);
        replay.ticks(100);
        assertTrue(limits.current().hideChum());
        now = now.plus(FishingTracker.IDLE);
        replay.ticks(100);
        assertFalse(values.get(FishingTracker.ACTIVE).orElseThrow());
        now = now.plusSeconds(19);
        replay.ticks(1);
        assertTrue(limits.current().hideChum());
        now = now.plusSeconds(1);
        replay.ticks(1);
        assertTrue(limits.current().none());
        assertFalse(values.get(FishingClutter.ACTIVE).orElseThrow());
    }

    @Test
    void bobberAloneAndZeroLinger() {
        settings.set(Setting.toggle("fishing.tracker.enabled", true), false);
        replay.kernel().features().refresh();
        replay.ticks(1);
        var bobber = values.publish(SkyblockValues.BOBBER_TENTHS);
        bobber.set(1L);
        assertTrue(limits.current().hideChum());
        bobber.clear();
        assertTrue(limits.current().hideChum());
        settings.set(FishingClutter.LINGER_SECONDS, 0L);
        assertTrue(limits.current().hideChum(), "between two casts you still fish, as with the panel on");
        now = now.plus(FishingTracker.IDLE);
        replay.ticks(100);
        assertTrue(limits.current().none());
    }

    @Test
    void strangersAtTheBobberAreHiddenAndFriendsStay() {
        String friend = "00000000-0000-4000-8000-000000000002";
        var bobber = new java.util.concurrent.atomic.AtomicReference<Vec3>();
        var requests = new java.util.concurrent.atomic.AtomicInteger();
        replay.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.of(new Vec3(0, 64, 0)); }
            @Override public Optional<Vec3> bobber() { return Optional.ofNullable(bobber.get()); }
        });
        replay.services().setParty(new Party() {
            @Override public boolean available() { return true; }
            @Override public boolean refresh() { return requests.incrementAndGet() > 0; }
            @Override public Optional<String> uuid(String name) { return Optional.empty(); }
            @Override public Optional<String> name(String uuid) {
                return uuid.equals(friend) ? Optional.of("Friend") : Optional.empty();
            }
            @Override public Optional<Vec3> position(String uuid) { return Optional.empty(); }
        });
        bobber.set(new Vec3(10, 64, 0));
        replay.ticks(60);
        assertTrue(limits.current().local().players().isEmpty());
        assertEquals(0, requests.get());
        settings.set(FishingClutter.PLAYERS, true);
        replay.ticks(30);
        assertEquals(1, requests.get());
        // Nobody disappears before the party is known or the request had its two seconds.
        assertTrue(limits.current().local().players().isEmpty());
        replay.kernel().events().post(new PartyChanged(new PartyInfo(true,
                List.of(new PartyMember(friend, PartyRole.LEADER, false)), 0)));
        replay.ticks(5);
        assertEquals(Set.of(new Box(new Vec3(5, 59, -5), new Vec3(15, 69, 5))), limits.current().local().players());
        assertEquals(Set.of("friend"), limits.current().local().keepPlayers());
        bobber.set(new Vec3(10.2, 64.1, 0));
        replay.ticks(5);
        assertEquals(1, limits.current().local().players().size());
        assertTrue(limits.current().local().players().contains(new Box(new Vec3(5, 59, -5), new Vec3(15, 69, 5))));
        bobber.set(null);
        replay.ticks(50);
        assertFalse(limits.current().local().players().isEmpty());
        replay.ticks(15);
        assertTrue(limits.current().local().players().isEmpty());
        bobber.set(new Vec3(20, 64, 0));
        replay.ticks(5);
        assertFalse(limits.current().local().players().isEmpty());
        assertEquals(1, requests.get());
        // Fishing again a minute later asks who is in the party now.
        bobber.set(null);
        replay.ticks(1200);
        bobber.set(new Vec3(20, 64, 0));
        replay.ticks(5);
        assertEquals(2, requests.get());
        // And so does fishing on without a break: a friend can have joined meanwhile.
        replay.ticks(1300);
        assertEquals(3, requests.get());
        settings.set(FishingClutter.PLAYERS, false);
        replay.ticks(5);
        assertTrue(limits.current().local().players().isEmpty());
    }

    @Test
    void alwaysAndLiveSwitchesComposeWithMarker() {
        settings.set(FishingClutter.WHEN, "always");
        assertTrue(limits.current().hideOtherBobbers());
        settings.set(BiteAlert.HIDE_MARKER, true);
        settings.set(FishingClutter.OTHER_BOBBERS, false);
        assertFalse(limits.current().hideOtherBobbers());
        assertTrue(limits.current().hideChum());
        assertTrue(limits.current().hideBiteMarker());
        settings.set(ENABLED, false);
        replay.kernel().features().refresh();
        assertFalse(limits.current().hideChum());
        assertTrue(limits.current().hideBiteMarker());
        settings.set(BiteAlert.HIDE_MARKER, false);
        assertTrue(limits.current().none());
    }

    @Test
    void tadgangTagsGoOnGalateaOnly() {
        settings.set(FishingClutter.WHEN, "always");
        var tag = new Facts.SeenEntity(7, Facts.SeenEntity.NAME_TAG, "[Lv1] Tadgang 100/100❤", 3, 66, 0, .5, 2);
        replay.accept(new Facts.Entities("Me", 0, 64, 0, List.of(tag)));
        assertTrue(limits.current().props().ids().isEmpty());
        replay.accept(new Facts.Location("mini2B", "SKYBLOCK", null, "foraging_2", null));
        replay.accept(new Facts.Entities("Me", 0, 64, 0, List.of(tag)));
        assertEquals(Set.of(7), limits.current().props().ids());
        settings.set(ENABLED, false);
        replay.kernel().features().refresh();
        assertTrue(limits.current().none());
    }
}
