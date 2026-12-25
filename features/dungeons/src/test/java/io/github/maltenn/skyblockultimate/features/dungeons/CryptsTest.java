package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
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

class CryptsTest {
    private Instant now = Instant.parse("2026-12-24T18:00:00Z");
    private ReplayHarness game;
    private Values values;
    private ValuePublisher<RoomInfo> info;
    private ValuePublisher<Long> count;
    private ValuePublisher<Boolean> blood;
    private ValuePublisher<String> stage;

    @BeforeEach
    void setup(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        game = ReplayHarness.withServices(folder, () -> now, new ModuleDescriptor(module.id(), module.dependsOn(),
                module.features().stream().filter(f -> f.id().equals(Id.of("dungeons.crypts"))).toList()));
        values = game.kernel().services().get(Values.class);
        info = values.publish(DungeonRooms.INFO);
        count = values.publish(DungeonRun.CRYPTS);
        blood = values.publish(DungeonCard.BLOOD_DONE);
        stage = values.publish(DungeonCard.STAGE);
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.of(new Vec3(-185, 70, -185)); }
        });
        join("mini1DV", 60);
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void join(String server, int elapsed) {
        info.clear();
        count.clear();
        game.warp(server, "dungeon", "Apple", "one");
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(
                GameText.of("12/22/26 m" + server.substring(4)), GameText.of(" ⏣ The Catacombs (F7)"),
                GameText.of("Time Elapsed: " + elapsed + "s"))));
        game.ticks(20);
    }

    private void enter(String name, int cell) {
        info.set(new RoomInfo(name, "normal", "1x1", Set.of(cell), null));
    }

    private String hint() {
        return values.get(Crypts.HINT).orElse("");
    }

    @Test
    void saysWhatTheRoomHasAndLaterWhereMoreAre() {
        enter("Altar", 1);
        assertEquals("", hint(), "no count from the tab list yet");
        count.set(3L);
        assertEquals("3 here", hint());
        assertEquals(3L, values.get(Crypts.HERE).orElseThrow());
        count.set(4L);
        assertEquals("2 here", hint());
        info.clear();
        game.ticks(20);
        assertEquals("", hint(), "quiet while the rooms are being cleared");
        blood.set(true);
        game.ticks(20);
        assertEquals("Altar 2", hint());
        assertEquals("Altar", values.get(Crypts.ROOM).orElseThrow());
        count.set(5L);
        assertEquals("", hint());
        count.set(4L);
        enter("Altar", 1);
        stage.set("boss");
        game.ticks(20);
        assertEquals("", hint());
    }

    @Test
    void keepsTheRunAfterADisconnect() {
        enter("Altar", 1);
        count.set(1L);
        count.set(2L);
        assertEquals("2 here", hint());
        now = now.plusSeconds(30);
        join("mini1DV", 90);
        count.set(4L);
        enter("Altar", 1);
        assertEquals("2 here", hint());
        now = now.plusSeconds(300);
        join("mini2DV", 1);
        count.set(0L);
        enter("Altar", 1);
        assertEquals("3 here", hint());
    }
}
