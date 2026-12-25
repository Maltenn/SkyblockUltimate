package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.EntityAttacked;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.PlayerVitals;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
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

class QuietCommonTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("fishing.quiet_common.enabled", false);
    private Instant now = Instant.EPOCH;
    private ReplayHarness replay;
    private Settings settings;
    private ValuePublisher<SkyblockItem> held;
    private float health = 20;

    @BeforeEach
    void start(@TempDir Path folder) {
        replay = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().getFirst());
        replay.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.of(new Vec3(0, 64, 0)); }
            @Override public Optional<PlayerVitals> vitals() {
                return Optional.of(new PlayerVitals(health, 20, 0, 300, 300, false));
            }
        });
        replay.accept(new Facts.HypixelHello("PRODUCTION"));
        island("mini1A", "hub");
        settings = replay.kernel().settings();
        held = replay.kernel().services().get(Values.class).publish(SkyblockValues.HELD_ITEM);
        assertFalse(settings.get(ENABLED));
        settings.set(ENABLED, true);
        replay.kernel().features().refresh();
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), replay.errors());
    }

    private void island(String server, String mode) {
        replay.accept(new Facts.Location(server, "SKYBLOCK", null, mode, null));
    }

    private void rod() {
        held.set(RodKindTest.item("ROD_OF_THE_SEA", "LEGENDARY FISHING ROD"));
    }

    /** Bodies 10, 20, 30... in a row, each with its tag. */
    private void see(String... names) {
        List<Facts.SeenEntity> rows = new ArrayList<>();
        for (int i = 0; i < names.length; i++) {
            double x = 8 + 4 * i;
            rows.add(new Facts.SeenEntity(10 * (i + 1), Facts.SeenEntity.MOB, null, x, 64, 0, .6, 1.8));
            rows.add(new Facts.SeenEntity(10 * (i + 1) + 1, Facts.SeenEntity.NAME_TAG,
                    "[Lv4] " + names[i] + " 100/100❤", x, 66, 0, .5, 1.975));
        }
        replay.accept(new Facts.Entities("Me", 0, 64, 0, rows));
    }

    private Map<Integer, Integer> fades() {
        return replay.services().bodyFades().current();
    }

    @Test
    void fadesTheCrowdOnlyWithARodInHand() {
        see("Squid", "Squid", "Sea Emperor", "Sea Walker");
        assertEquals(Map.of(), fades());
        rod();
        see("Squid", "Squid", "Sea Emperor", "Sea Walker");
        assertEquals(Map.of(10, 30, 20, 30, 40, 30), fades());
        settings.set(QuietCommon.OPACITY, 50L);
        assertEquals(50, fades().get(10));
        held.clear();
        assertEquals(Map.of(), fades());
    }

    @Test
    void staysForThirtySecondsWithAWeaponWhenAsked() {
        settings.set(QuietCommon.WITH_WEAPON, true);
        rod();
        see("Squid", "Squid", "Squid");
        held.clear();
        assertEquals(3, fades().size());
        now = now.plusSeconds(30);
        replay.ticks(20);
        assertEquals(Map.of(), fades());
    }

    @Test
    void theOneYouHitTurnsSolid() {
        rod();
        see("Squid", "Squid", "Squid");
        replay.kernel().events().post(new EntityAttacked(20, new Vec3(12, 64, 0), 0));
        assertEquals(Map.of(10, 30, 30, 30), fades());
    }

    @Test
    void whoeverMayHaveHurtYouTurnsSolidForFiveSeconds() {
        rod();
        see("Squid", "Squid", "Squid", "Squid", "Squid");
        replay.ticks(4);
        assertEquals(5, fades().size());
        health = 15;
        replay.ticks(4);
        // Nobody is close, so it came from within 20 blocks. Only the last one stands further away.
        assertEquals(Map.of(50, 30), fades());
        now = now.plusSeconds(5);
        health = 18;
        replay.ticks(20);
        assertEquals(5, fades().size());
    }

    @Test
    void lessHealthAfterAWarpIsNoAttack() {
        rod();
        see("Squid", "Squid", "Squid");
        replay.ticks(4);
        health = 12;
        island("mini2B", "crimson_isle");
        see("Squid", "Squid", "Squid");
        replay.ticks(4);
        assertEquals(Map.of(10, 30, 20, 30, 30, 30), fades());
    }

    @Test
    void aWarpStartsOver() {
        rod();
        see("Squid", "Squid", "Squid");
        assertEquals(3, fades().size());
        island("mini2B", "crimson_isle");
        replay.accept(new Facts.Entities("Me", 0, 64, 0, List.of()));
        assertEquals(Map.of(), fades());
        island("m3C", "dungeon");
        see("Squid", "Squid", "Squid");
        assertEquals(Map.of(), fades());
    }

    @Test
    void switchingOffGivesEveryBodyBack() {
        rod();
        see("Squid", "Squid", "Squid");
        settings.set(ENABLED, false);
        replay.kernel().features().refresh();
        assertEquals(Map.of(), fades());
    }
}
