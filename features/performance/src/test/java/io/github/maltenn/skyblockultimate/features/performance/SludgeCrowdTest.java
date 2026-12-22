package io.github.maltenn.skyblockultimate.features.performance;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.render.RenderLimitRegistry;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.world.MobState;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SludgeCrowdTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("performance.sludge.enabled", false);
    private ReplayHarness game;
    private RenderLimitRegistry render;
    private Settings settings;
    private Values values;
    private MobState mobs;
    private long now;
    private boolean positioned = true;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return positioned; }
            @Override public Optional<Vec3> feet() { return Optional.of(new Vec3(0, 64, 0)); }
        });
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        var services = game.kernel().services();
        render = (RenderLimitRegistry) services.get(RenderLimits.class);
        settings = services.get(Settings.class);
        values = services.get(Values.class);
        mobs = (MobState) services.get(Mobs.class);
        render.reportProps(true, 0, 0);
        visit("mini1A", "crystal_hollows");
    }

    private void visit(String server, String mode) {
        game.accept(new Facts.Location(server, "SKYBLOCK", null, mode, null));
        game.ticks(20);
    }

    private void enable(boolean enabled) {
        settings.set(ENABLED, enabled);
        game.kernel().features().refresh();
    }

    private Set<Integer> read(long time) {
        now = time;
        var entities = new ArrayList<SeenEntity>();
        String[] hp = {"5,000", "10k", "25,000"};
        for (int i = 0; i < 30; i++) {
            int x = 16 + 3 * (i / 5), z = 3 * (i % 5);
            entities.add(new SeenEntity(i * 2, SeenEntity.MOB, null, x, 64, z, 1, 2));
            // Made-up level. Health variants from SkyHanni HighlightMiningCommissionMobs.kt.
            String tag = "[Lv90] Sludge " + hp[i % 3] + "/" + hp[i % 3] + "❤";
            entities.add(new SeenEntity(i * 2 + 1, SeenEntity.NAME_TAG, tag, x, 66.4, z, .5, 1.975));
        }
        entities.add(new SeenEntity(100, SeenEntity.MOB, null, 35, 64, 0, 1, 2));
        game.accept(new Facts.Entities("Me", 0, 64, 0, entities));
        return render.current().props().ids();
    }

    @AfterEach
    void quiet() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
        assertTrue(game.alerts().isEmpty());
    }

    @Test
    void demandTimingValuesAndIndependentPropIds() {
        assertFalse(mobs.wanted());
        var other = render.apply(SludgeCrowd.limits(Set.of(999)));
        enable(true);
        assertTrue(mobs.wanted());
        assertEquals(Set.of(999), read(0));
        assertEquals(30L, values.get(SludgeCrowd.NEAR).orElseThrow());
        assertTrue(values.get(SludgeCrowd.HIDDEN).isEmpty());
        var ids = read(1000);
        assertEquals(49, ids.size());
        assertTrue(ids.containsAll(Set.of(58, 59, 999)));
        assertFalse(ids.contains(100));
        assertTrue(values.get(SludgeCrowd.ACTIVE).orElseThrow());
        assertEquals(24L, values.get(SludgeCrowd.HIDDEN).orElseThrow());
        long version = render.version();
        read(1200);
        assertEquals(version, render.version());
        enable(false);
        assertFalse(mobs.wanted());
        assertEquals(Set.of(999), render.current().props().ids());
        assertTrue(values.get(SludgeCrowd.ACTIVE).isEmpty());
        other.close();
    }

    @Test
    void islandAndServerChangesRestartDelay() {
        enable(true);
        read(0);
        assertFalse(read(1000).isEmpty());
        visit("mini2A", "mining_3");
        assertFalse(mobs.wanted());
        assertTrue(read(3000).isEmpty());
        visit("mini3A", "crystal_hollows");
        assertTrue(read(5000).isEmpty());
        assertTrue(read(5999).isEmpty());
        assertFalse(read(6000).isEmpty());
        visit("mini4A", "crystal_hollows");
        assertTrue(render.current().props().ids().isEmpty());
        assertTrue(read(8000).isEmpty());
        assertFalse(read(9000).isEmpty());
    }

    @Test
    void commissionPausesUntilDoneOrOptedOut() {
        enable(true);
        read(0);
        assertFalse(read(1000).isEmpty());
        var commissions = values.publish(SludgeCrowd.COMMISSIONS);
        commissions.set("Other: DONE\nSludge Slayer: 40% ~3m");
        assertTrue(render.current().props().ids().isEmpty());
        assertTrue(read(2000).isEmpty());
        assertTrue(read(3000).isEmpty());
        commissions.set("Sludge Slayer: DONE");
        read(4000);
        assertFalse(read(5000).isEmpty());
        commissions.set("Sludge Slayer: 40%");
        settings.set(SludgeCrowd.COMMISSION_PAUSE, false);
        read(6000);
        assertFalse(read(7000).isEmpty());
        commissions.close();
    }

    @Test
    void missingPositionAndFailedHookClearEverything() {
        enable(true);
        read(0);
        assertFalse(read(1000).isEmpty());
        positioned = false;
        assertTrue(read(1200).isEmpty());
        positioned = true;
        assertTrue(read(2400).isEmpty());
        assertFalse(read(3400).isEmpty());
        render.reportProps(false, 0, 0);
        assertTrue(read(3500).isEmpty());
        assertFalse(values.get(SludgeCrowd.AVAILABLE).orElseThrow());
    }
}
