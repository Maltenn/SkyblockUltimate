package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.core.hud.VanillaMoves;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The feature that lets the HUD editor move the game's own parts: what it offers, and that it lets go of it. */
class VanillaHudTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("everyday.vanilla_hud.enabled", true);
    private static final String PROFILE = "00000000-0000-0000-0000-000000000001";
    private ReplayHarness game;
    private VanillaMoves moves;

    @BeforeEach
    void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().iterator().next();
        var own = module.features().stream().filter(f -> f.id().value().equals("everyday.vanilla_hud")).toList();
        assertEquals(1, own.size());
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new ModuleDescriptor(module.id(), module.dependsOn(), own));
        moves = game.services().hudParts();
    }

    @AfterEach
    void quiet() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
        assertTrue(game.alerts().isEmpty());
    }

    @Test
    void offersSixPartsAndNeverTheOthers() {
        assertTrue(moves.offered().isEmpty(), "nothing before SkyBlock");
        game.warp("mini1", "hub", "Apple", PROFILE);
        assertEquals(VanillaMoves.PARTS, moves.offered());
        assertEquals(VanillaMoves.PARTS, VanillaHud.PARTS);
        // What the brief leaves where it is.
        for (VanillaElement left : List.of(VanillaElement.CHAT, VanillaElement.TAB_LIST, VanillaElement.BOSS_BAR)) {
            assertTrue(!moves.offered().contains(left));
        }
    }

    /** A warp is a restart: the parts are offered once after it, on every island, never twice and never lost. */
    @Test
    void everyIslandOffersThemOnce() {
        for (String mode : List.of("hub", "mining_3", "dynamic", "garden", "hub")) {
            game.warp("mini" + mode, mode, "Apple", PROFILE);
            assertEquals(VanillaMoves.PARTS, moves.offered(), mode);
        }
        // Switched off, one close takes every part away: no offer of an earlier island is left behind.
        game.kernel().settings().set(ENABLED, false);
        game.kernel().features().refresh();
        assertTrue(moves.offered().isEmpty());
        game.kernel().settings().set(ENABLED, true);
        game.kernel().features().refresh();
        assertEquals(VanillaMoves.PARTS, moves.offered());
    }

    /** It writes nothing and shows nothing: a new player gets no card, no line and no saved row from it. */
    @Test
    void quietByItself() {
        game.warp("mini1", "hub", "Apple", PROFILE);
        game.ticks(40);
        var hud = (io.github.maltenn.skyblockultimate.core.hud.HudRuntime) game.kernel().services()
                .get(io.github.maltenn.skyblockultimate.api.hud.Hud.class);
        assertEquals(List.of(), hud.widgets().stream()
                .filter(id -> id.value().startsWith("everyday.vanilla_hud")).toList());
    }
}
