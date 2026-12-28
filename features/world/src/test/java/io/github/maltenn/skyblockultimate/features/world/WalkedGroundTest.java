package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import io.github.maltenn.skyblockultimate.testkit.Walker;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WalkedGroundTest {
    private static final int COLOR = 0xff7aa2f7, FAINT = 0x557aa2f7;
    private ReplayHarness game;
    private Walker player;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        player = new Walker(game, new Vec3(.5, 70, .5));
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.of(player.feet()); }
        });
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        // An L: forty blocks east, then forty south.
        player.teleport(.5, 70, .5).walk(40.5, .5).walk(40.5, 40.5).teleport(.5, 70, .5);
    }

    @AfterEach
    void clean() {
        assertEquals(List.of(), game.errors());
    }

    private void line(String text) {
        game.services().triggers().fire(GuideLine.COMMAND, Map.of("text", text));
    }

    /** The renderer works out the near end of the first stretch; here it stands as a plain line too. */
    private List<Shape.Line> lines() {
        var feet = game.kernel().services().get(PlayerPosition.class).feet().orElseThrow();
        return game.services().worldShapes().shapes().stream().<Shape.Line>mapMulti((shape, out) -> {
            if (shape instanceof Shape.Line line) out.accept(line);
            if (shape instanceof Shape.Guide g) out.accept(new Shape.Line(g.start(feet), g.to(), g.argb(), g.throughWalls()));
        }).toList();
    }

    private String paths(String input) {
        return game.services().modCommands().run(("paths " + input).strip()).text();
    }

    @Test
    void theGuideLineFollowsWalkedGroundThenGoesFaint() {
        line("40 70 50 vein");
        var lines = lines();
        assertTrue(lines.size() > 20, "" + lines);
        assertTrue(lines.stream().noneMatch(l -> l.from().x() < 38 && l.to().z() > 3), "no straight cut " + lines);
        for (var l : lines.subList(0, lines.size() - 1)) {
            assertEquals(COLOR, l.argb());
            assertFalse(l.throughWalls());
        }
        var rest = lines.getLast();
        assertEquals(40.5, rest.from().z(), 1);
        assertEquals(new Vec3(40.5, 70.5, 50.5), rest.to());
        assertEquals(FAINT, rest.argb());
        player.walk(40.5, .5);
        assertTrue(lines().size() < lines.size() - 8);
        player.walk(40.5, 40.5);
        assertEquals(1, lines().size(), "past the known part the line is straight again");
        assertEquals(COLOR, lines().getFirst().argb());
        line("off");
        assertTrue(game.services().worldShapes().shapes().isEmpty());
    }

    @Test
    void aColumnAndAnUnknownPlace() {
        game.kernel().settings().set(WalkedGround.MAPPED, false);
        line("40 40");
        assertTrue(lines().size() > 20);
        line("-60 70 0");
        assertEquals(1, lines().size());
    }

    @Test
    void switchedOffOrForgottenTheLineIsStraight() {
        game.kernel().settings().set(WalkedGround.MAPPED, false);
        var enabled = Setting.toggle("world.walked_paths.enabled", true);
        assertTrue(game.kernel().settings().get(enabled));
        line("40 70 40");
        assertTrue(lines().size() > 20);
        game.kernel().settings().set(enabled, false);
        game.kernel().features().refresh();
        line("40 70 40");
        assertEquals(1, lines().size());
        game.kernel().settings().set(enabled, true);
        game.kernel().features().refresh();
        assertTrue(paths("").matches("[78]\\d blocks of paths known here"), paths(""));
        assertEquals("Paths on this island forgotten", paths("forget"));
        assertEquals("No paths known here", paths("forget"));
        assertEquals("No paths known here yet, just walk", paths(""));
        line("40 70 40");
        assertEquals(1, lines().size());
        assertEquals("/sbu paths counts what is known here, /sbu paths clear starts over", paths("reset"));
    }

    @Test
    void onTheFirstVisitTheLineLeadsAroundTheWallsOverUnwalkedGround() {
        var settings = game.kernel().settings();
        assertEquals("Paths on this island forgotten", paths("forget"));
        assertEquals(List.of(), game.services().worldShapes().shapes(), "nothing before the player asks");
        line("85 72 -152 farms");
        var lines = lines();
        assertTrue(lines.size() > 20, "" + lines);
        for (int i = 2; i < lines.size() - 1; i++) {
            assertEquals(COLOR, lines.get(i).argb());
            assertFalse(lines.get(i).throughWalls());
        }
        assertTrue(lines.stream().filter(l -> l.ground() == io.github.maltenn.skyblockultimate.api.world.WalkedPaths.Ground.MAPPED).count() > 20, "nobody walked it " + lines);
        // Not the player's own: nothing to tell or forget.
        assertFalse(paths("").contains("blocks of paths"), paths(""));
        settings.set(WalkedGround.MAPPED, false);
        line("85 72 -152 farms");
        assertEquals(1, lines().size());
        settings.set(WalkedGround.MAPPED, true);
        line("85 72 -152 farms");
        assertEquals(lines.size(), lines().size());
        settings.set(Setting.toggle("world.walked_paths.enabled", true), false);
        game.kernel().features().refresh();
        line("85 72 -152 farms");
        assertEquals(1, lines().size(), "off is off");
    }

    @Test
    void waysThatComeLaterReachAPlayerWhoStandsStill() {
        paths("forget");
        game.kernel().settings().set(WalkedGround.MAPPED, false);
        line("85 72 -152 farms");
        game.ticks(20);
        assertEquals(1, lines().size());
        game.kernel().settings().set(WalkedGround.MAPPED, true);
        game.ticks(20);
        assertTrue(lines().size() > 20, "" + lines());
    }

    @Test
    void aWarpKeepsWhatWasLearned() {
        game.warp("mini7G", "garden", "Lemon", "1");
        assertEquals("Paths are not remembered on this island", paths(""));
        assertFalse(game.kernel().services().get(WalkedPaths.class).here());
        game.warp("mini8H", "hub", "Lemon", "1");
        player.teleport(.5, 70, .5);
        line("40 70 40");
        assertTrue(lines().size() > 20);
    }
}
