package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.core.hud.HudSpace;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class RiftUbikTest {
    private ReplayHarness game;
    private long now = 1_000_000;
    private final List<Map<String, Object>> starts = new ArrayList<>();
    private int ready;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.showEveryCard();
        game.services().triggers().listen(Id.of("world.ubik_started"), starts::add);
        game.services().triggers().listen(Id.of("world.ubik_ready"), fields -> ready++);
        warp("rift", 1);
    }

    @AfterEach
    void healthy() { assertEquals(List.of(), game.errors()); }

    private void warp(String island, int profile) {
        game.warp("mini2B", island, profile == 1 ? "Apple" : "Pear",
                "00000000-0000-0000-0000-00000000000" + profile);
    }

    private void menu() {
        game.accept(new Facts.MenuOpened(1, GameText.of("Split or Steal"), 54));
        game.accept(new Facts.MenuClosed(1));
    }

    private void waitLine() {
        game.accept(new Facts.Chat(GameText.of("SPLIT! You need to wait 12s before you can play again."), false));
    }

    private long left() { return game.session().values().get(RiftUbik.LEFT).orElseThrow(); }

    private long lines() {
        return game.services().alerts().log().since(0).stream()
                .filter(e -> e.kind().equals("line") && e.text().equals("Ubik's Cube ready")).count();
    }

    private String card() {
        game.accept(new Facts.Chat(GameText.of("1,000/1,000\uE010     9m1s\uE020 Left     22/100\uE003"), true));
        var canvas = new TextCanvas(200, 100);
        game.hud().frame(canvas, new HudSpace(1200, 900, 1, 1), Map.of(), null);
        return game.hud().text(Id.of("world.rift_time"));
    }

    @Test
    void onlyInRiftAndOnlyAfterFirstGame() {
        warp("hub", 1);
        menu();
        assertTrue(starts.isEmpty());
        warp("rift", 1);
        String before = card();
        assertTrue(before.contains("Rift Time"), before);
        assertFalse(before.contains("Ubik"));
        menu();
        assertEquals(7200, left());
        String estimate = card();
        assertTrue(estimate.contains("Ubik's Cube") && estimate.contains("~2h"), estimate);
        now += 60_000;
        menu();
        game.ticks(20);
        assertEquals(7140, left());
        assertEquals(List.of(Map.of("seconds", 7200L, "exact", false)), starts);
        waitLine();
        assertEquals(12, left());
        assertTrue(game.session().values().get(RiftUbik.EXACT).orElseThrow());
        assertEquals(Map.of("seconds", 12L, "exact", true), starts.getLast());
        assertTrue(card().contains("12s"));
        now += 12000;
        game.ticks(20);
        assertTrue(card().contains("Ready"));
        assertEquals(1, lines());
        game.kernel().services().get(Settings.class).set(RiftUbik.ROW, false);
        assertFalse(card().contains("Ubik"));
        assertEquals(0, left());
    }

    @Test
    void profilesAndRunningWarp() {
        waitLine();
        now += 2000;
        warp("rift", 2);
        assertTrue(game.session().values().get(RiftUbik.LEFT).isEmpty());
        menu();
        assertEquals(7200, left());
        warp("hub", 1);
        assertEquals(10, left());
        now += 1000;
        game.ticks(20);
        assertEquals(9, left());
        now += 9000;
        game.ticks(40);
        assertEquals(0, left());
        assertEquals(1, lines());
        warp("rift", 1);
        assertEquals(1, lines());
        assertEquals(1, ready);
        assertTrue(game.session().values().get(RiftUbik.READY).orElseThrow());
    }

    @Test
    void endsDuringLoad() {
        waitLine();
        now += 13_000;
        warp("hub", 1);
        assertEquals(1, lines());
        warp("rift", 1);
        assertEquals(1, ready);
        assertEquals(1, lines());
    }

    @Test
    void staleOnLogin() {
        waitLine();
        now += 132_001;
        warp("hub", 1);
        assertEquals(0, left());
        assertEquals(0, ready);
        assertEquals(0, lines());
    }

    @Test
    void noDelayedLineAfterRestrictedAreaOrMutedCycle() {
        for (String island : List.of("dungeon", "kuudra", "hub")) {
            waitLine();
            if (island.equals("hub")) game.kernel().services().get(Settings.class).set(RiftUbik.READY_LINE, false);
            warp(island, 1);
            now += 12_000;
            game.ticks(20);
            warp("rift", 1);
            assertEquals(0, lines());
        }
        assertEquals(3, ready);
    }
}
