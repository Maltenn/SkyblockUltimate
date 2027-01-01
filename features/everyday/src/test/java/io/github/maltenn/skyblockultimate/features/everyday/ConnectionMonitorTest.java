package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import java.util.List;
import static io.github.maltenn.skyblockultimate.features.everyday.ConnectionMonitor.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.io.TempDir;

class ConnectionMonitorTest {
    @TempDir Path folder;
    private ReplayHarness game;
    private Values values;
    private final List<String> events = new ArrayList<>();
    private long time;
    private int second;

    @BeforeEach void start() {
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.session().values();
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("lobby1", "LOBBY", null, null, null));
        game.services().triggers().listenAll((id, fields) -> {
            if (id.value().startsWith("connection.")) events.add(id.value());
        });
        game.kernel().settings().set(ALERT, true);
    }

    @AfterEach void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void sample(int delta, Integer latency, long gap, long client) {
        time += delta;
        long at = second++ * 1000L;
        game.accept(new Facts.Network(at, 1000, delta, gap, 0L, null, null, time, at, null, latency, client));
    }

    private void run(int n, int delta, int latency) {
        for (int i = 0; i < n; i++) sample(delta, latency, 50, 50);
    }

    @Test void sustainedAndRearmed() {
        run(5, 10, 550);
        assertTrue(events.isEmpty());
        assertEquals(10, values.get(TPS).orElseThrow());
        assertEquals("slow_server", values.get(STATE).orElseThrow());
        String hud = content(values).toString();
        assertTrue(hud.contains(Ui.row("Server", "10.0 TPS", Tone.WARNING).toString()));
        assertTrue(hud.contains(Ui.value("550 ms from tab list", Tone.DANGER).toString()));
        run(16, 10, 550);
        assertEquals(List.of("connection.server_lag", "connection.high_ping"), events);
        assertTrue(game.alerts().stream().anyMatch(a -> a.contains("Slow server: 10.0 of 20 TPS")));
        run(25, 20, 40);
        assertFalse(happening(values));
        run(25, 10, 550);
        assertEquals(2, Collections.frequency(events, "connection.server_lag"));
        assertEquals(2, Collections.frequency(events, "connection.high_ping"));
        assertEquals(2, Collections.frequency(game.alerts(), "sound WARNING"));
    }

    @Test void diagnosisAndCooldown() {
        run(6, 20, 45);
        for (int i = 0; i < 2; i++) {
            sample(20, 45, 1300, 50);
            sample(20, 45, 50, 50);
        }
        assertEquals(2, values.get(NETWORK_STALLS).orElseThrow());
        assertEquals("network", values.get(STATE).orElseThrow());
        assertEquals(2, events.size());
        assertTrue(content(values).toString().contains("1.3s · 0s ago"));
        assertTrue(game.alerts().stream().anyMatch(a -> a.contains("Froze 1.3s · your network")));
        assertEquals(2, game.alerts().size());
        run(31, 20, 45);
        sample(20, 45, 50, 800);
        assertEquals("client", values.get(LAST_CAUSE).orElseThrow());
        assertEquals(2, game.alerts().size());
        // An hour later in the same lobby nobody reads 3600s.
        run(3600, 20, 45);
        String card = content(values).toString();
        assertTrue(card.contains(" · 1h ago") || card.contains(" · 59m "), card);
        sample(10, 45, 1300, 50);
        sample(10, 45, 50, 50);
        assertTrue(game.alerts().stream().anyMatch(a -> a.contains("Froze 1.3s · the server")));
        game.accept(new Facts.Location("lobby2", "LOBBY", null, null, null));
        sample(10, 45, 1300, 50);
        assertTrue(values.get(LAST_CAUSE).isEmpty());
    }

    @Test void noTiming() {
        game.accept(new Facts.Network(1000, 1000, null, null, null, null, null, null, null, null, null, 800));
        String card = content(values).toString();
        assertTrue(card.contains("Server speed cannot be read · /sbu status"));
        assertTrue(card.contains("Open F3 network chart for exact ping"));
        assertTrue(card.contains("Not known yet"));
        assertFalse(happening(values));
        assertTrue(values.get(PING).isEmpty());
        assertTrue(values.get(TPS).isEmpty());
    }
}
