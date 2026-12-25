package io.github.maltenn.skyblockultimate.features.performance;

import static io.github.maltenn.skyblockultimate.features.performance.SmoothTeleport.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.world.ItemUsed;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SmoothTeleportTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("performance.smooth_teleport.enabled", false);
    private int distance;

    private static ItemUsed use(String id, boolean sneaking) {
        return use(id, sneaking, List.of("IMPLOSION_SCROLL", "WITHER_SHIELD_SCROLL", "SHADOW_WARP_SCROLL"));
    }

    private static ItemUsed use(String id, boolean sneaking, List<String> scrolls) {
        var item = ItemReader.read(Map.of("id", id, "tuned_transmission", 3, "ethermerge", 1,
                "ability_scroll", scrolls), "", List.of(), 1).orElseThrow();
        return new ItemUsed(item, new Vec3(0, 1, 0), new Vec3(1, 0, 0), 0, sneaking);
    }

    @Test
    void abilitiesAndVariants() {
        for (String id : List.of("ASPECT_OF_THE_END", "ASPECT_OF_THE_VOID")) {
            assertEquals(11, range(use(id, false), false));
            assertEquals(60, range(use(id, true), true));
            assertEquals(0, range(use(id, true), false));
        }
        assertEquals(0, range(use("ETHERWARP_CONDUIT", false), false));
        assertEquals(60, range(use("ETHERWARP_CONDUIT", false), true));
        assertEquals(3, range(use("ASPECT_OF_THE_LEECH_1", false), true));
        assertEquals(4, range(use("ASPECT_OF_THE_LEECH_2", false), true));
        assertEquals(5, range(use("ASPECT_OF_THE_LEECH_3", false), true));
        assertEquals(7, range(use("SINSEEKER_SCYTHE", false), true));
        for (String id : List.of("NECRON_BLADE", "ASTRAEA", "HYPERION", "SCYLLA", "VALKYRIE")) {
            assertEquals(10, range(use(id, false), false));
            assertEquals(0, range(use(id, false, List.of("IMPLOSION_SCROLL")), false), "no Wither Impact, no jump");
        }
        assertEquals(0, range(use("SPIRIT_LEAP", false), true));
    }

    @Test
    void scopedLiveSettingsAndWarp(@TempDir Path folder) {
        var module = new GeneratedModule().modules().iterator().next();
        var features = module.features().stream().filter(f -> f.id().value().equals("performance.smooth_teleport")).toList();
        var game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new ModuleDescriptor(module.id(), module.dependsOn(), features));
        String profile = "00000000-0000-0000-0000-000000000001";
        game.warp("mini1", "hub", "Apple", profile);
        var settings = game.kernel().settings();
        var glides = game.services().cameraGlides();
        glides.listen((use, range) -> distance = range);
        assertEquals(0, glides.duration());
        settings.set(ENABLED, true);
        game.kernel().features().refresh();
        assertEquals(80, glides.duration());
        settings.set(DURATION, 145L);
        assertEquals(145, glides.duration());
        var click = use("ASPECT_OF_THE_VOID", true);
        game.kernel().events().post(click);
        assertEquals(60, distance);
        settings.set(ETHERWARP, false);
        game.kernel().events().post(click);
        assertEquals(0, distance);
        for (var ability : Map.of("ASPECT_OF_THE_END", ASPECT, "HYPERION", WITHER, "SINSEEKER_SCYTHE", OTHER).entrySet()) {
            var ordinary = use(ability.getKey(), false);
            game.kernel().events().post(ordinary);
            assertTrue(distance > 0);
            settings.set(ability.getValue(), false);
            game.kernel().events().post(ordinary);
            assertEquals(0, distance);
        }
        settings.set(REDUCE, true);
        assertEquals(0, glides.duration());
        settings.set(REDUCE, false);
        glides.report(true);
        game.ticks(20);
        assertTrue(game.session().values().get(AVAILABLE).orElseThrow());
        long revision = glides.revision();
        game.warp("mini2", "dynamic", "Apple", profile);
        assertTrue(glides.revision() > revision);
        assertEquals(145, glides.duration());
        settings.set(ENABLED, false);
        game.kernel().features().refresh();
        assertEquals(0, glides.duration());
        assertTrue(game.session().values().get(AVAILABLE).isEmpty());
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }
}
