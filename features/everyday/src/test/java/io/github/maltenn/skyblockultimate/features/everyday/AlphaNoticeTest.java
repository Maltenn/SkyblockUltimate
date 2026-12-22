package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AlphaNoticeTest {
    private final List<Object> environments = new ArrayList<>();
    private ReplayHarness game;

    @BeforeEach void start(@TempDir Path folder) {
        AlphaNotice.resetForTests();
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.services().triggers().listen(AlphaNotice.ENTERED, fields -> environments.add(fields.get("environment")));
    }

    @AfterEach void quiet() {
        AlphaNotice.resetForTests();
        assertTrue(game.errors().isEmpty(), game.errors().toString());
        assertTrue(game.alerts().isEmpty(), game.alerts().toString());
        assertTrue(game.session().values().get(Id.of("sbu.alert.title")).isEmpty());
    }

    private void island(String mode) {
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, mode, null));
    }

    private void noLine() {
        assertTrue(game.session().values().get(Id.of("sbu.alert.line")).isEmpty());
    }

    @Test void announceOnceButTriggerEveryConnection() {
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        island("hub");
        noLine();
        assertTrue(environments.isEmpty());
        game.accept(new Facts.Connection(false));
        game.accept(new Facts.HypixelHello("BETA"));
        noLine();
        assertEquals(List.of("beta"), environments);
        island("hub");
        assertEquals("Alpha Network: stats kept apart",
                game.session().values().get(Id.of("sbu.alert.line")).orElseThrow());
        game.ticks(110);
        noLine();
        island("garden");
        noLine();
        game.accept(new Facts.Connection(false));
        game.accept(new Facts.HypixelHello("TEST"));
        island("hub");
        assertEquals(List.of("beta", "test"), environments);
        noLine();
        var enabled = Setting.toggle("everyday.alpha_notice.enabled", true);
        game.kernel().settings().set(enabled, false);
        game.kernel().settings().set(enabled, true);
        assertEquals(List.of("beta", "test"), environments);
        noLine();
    }

    @Test void footerWithoutHelloFiresOnceEvenWhenHelloFollows() {
        island("hub");
        var board = new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("alpha.hypixel.net")));
        game.accept(board);
        game.accept(board);
        game.accept(new Facts.HypixelHello("BETA"));
        assertEquals(List.of("sidebar"), environments);
        assertEquals(1L, game.session().values().get(Id.of("sbu.alert.line_count")).orElseThrow());
    }

    @Test void lineOffStillFires() {
        game.kernel().settings().set(AlphaNotice.LINE, false);
        game.accept(new Facts.HypixelHello("BETA"));
        island("hub");
        noLine();
        assertEquals(List.of("beta"), environments);
    }
}
