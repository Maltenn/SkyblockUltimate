package io.github.maltenn.skyblockultimate.bench;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.core.hud.HudSpace;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The login after a night, with the real features: the card tells it, and their own notices stay silent. */
class SessionCardTest {
    private static final String PROFILE = "00000000-0000-0000-0000-000000000001";

    private ReplayHarness game;
    private Instant now = Instant.parse("2026-12-14T12:00:00Z");
    private final List<String> lines = new ArrayList<>();
    private int server;

    @BeforeEach
    void start(@TempDir Path folder) {
        var modules = Stream.of(new io.github.maltenn.skyblockultimate.features.everyday.GeneratedModule().modules(),
                new io.github.maltenn.skyblockultimate.features.items.GeneratedModule().modules(),
                new io.github.maltenn.skyblockultimate.features.mining.GeneratedModule().modules())
                .flatMap(List::stream).toArray(ModuleDescriptor[]::new);
        game = ReplayHarness.withServices(folder, () -> now, modules);
        game.services().alerts().log().listen(entry -> lines.add(entry.text()));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        join();
        tab("Forges:", " 1) Refined Diamond: 2h 5m", " 2) EMPTY", " 3) EMPTY");
        chat("[NPC] Kat: ✆ Hi! I've finished training your Tiger!");
        seconds(2);
        tab();
        lines.clear();
    }

    @AfterEach
    void healthy() { assertEquals(List.of(), game.errors()); }

    private void join() { game.warp("mini" + ++server + "A", "hub", "Apple", PROFILE); }

    private void chat(String line) { game.accept(new Facts.Chat(GameText.of(line), false)); }

    private void tab(String... rows) {
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, Stream.concat(
                Stream.of("               Info", "Area: Hub", " Server: mini1"), Stream.of(rows)).map(GameText::of).toList()));
    }

    private void seconds(int count) {
        for (int i = 0; i < count; i++) {
            now = now.plusSeconds(1);
            game.ticks(20);
        }
    }

    private boolean said(String part) {
        return lines.stream().anyMatch(line -> line.contains(part));
    }

    private boolean shown() {
        return game.session().values().get(Id.of("everyday.waiting_shown")).map(Boolean.TRUE::equals).orElse(false);
    }

    @Test
    void theCardSpeaksForTheForge() {
        now = now.plusSeconds(8 * 3_600);
        join();
        seconds(10);
        assertTrue(shown());
        assertFalse(said("Refined Diamond"), lines::toString);
        assertEquals(2L, game.session().values().get(Id.of("mining.forge_free")).orElseThrow());
        assertEquals("Tiger", game.session().values().get(Id.of("items.kat_waiting")).orElseThrow());
    }

    @Test
    void forgeFinishesBetweenVisits() {
        // One ready at login, one during each visit. Only the last two need a notice.
        game.kernel().settings().set(Setting.wholeNumber("everyday.waiting.seconds", 20, 10, 600), 60L);
        tab("Forges:", " 1) Refined Diamond: 2h 5m", " 2) Refined Mithril: 1h 5m", " 3) Golden Plate: 2h 5m 20s");
        seconds(2);
        tab();
        now = now.plusSeconds(2 * 3600 + 4 * 60 + 30);
        join();
        seconds(8);
        assertTrue(shown());
        game.hud().frame(new TextCanvas(400, 300), new HudSpace(1200, 900, 1, 1), Map.of(), null);
        seconds(2);
        guest();
        seconds(30);
        assertEquals(2L, game.session().values().get(Id.of("mining.forge_ready")).orElseThrow());
        assertFalse(said("Refined Diamond"), lines::toString);
        guest();
        seconds(150);
        join();
        seconds(8);
        assertFalse(shown());
        assertEquals(1, lines.stream().filter(line -> line.contains("Forge · 3 items ready")).count(), lines::toString);
        assertFalse(said("Refined Diamond") || said("Golden Plate"), lines::toString);
    }

    private void guest() {
        game.warp("mini" + ++server + "A", "dynamic", "Apple", PROFILE);
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK GUEST"), List.of()));
    }

    @Test
    void withoutTheCardTheForgeSpeaksItself() {
        game.kernel().settings().set(Setting.toggle("everyday.waiting.enabled", true), false);
        now = now.plusSeconds(8 * 3_600);
        join();
        seconds(10);
        assertFalse(shown());
        assertTrue(said("Refined Diamond"), lines::toString);
    }

    @Test
    void afterAShortBreakTheForgeSpeaksItself() {
        now = now.plusSeconds(20 * 60);
        join();
        tab("Forges:", " 1) Refined Diamond: Ready!", " 2) EMPTY", " 3) EMPTY");
        seconds(10);
        assertFalse(shown());
        assertTrue(said("Refined Diamond"), lines::toString);
    }
}
