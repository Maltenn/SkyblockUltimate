package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ShaftTypeTest {
    private static final String PROFILE = "00000000-0000-0000-0000-000000000001";
    private final List<Map<String, Object>> entered = new ArrayList<>();
    private ReplayHarness game;
    private Values values;
    private long now = 1_000_000;

    @BeforeEach
    void setup(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.session().values();
        game.services().triggers().listen(ShaftType.ENTERED, entered::add);
        game.warp("mini9Z", "mining_3", "Apple", PROFILE);
    }

    @AfterEach
    void clean() {
        assertEquals(List.of(), game.errors());
    }

    private void shaft(String server, String layout) {
        game.warp("mini" + server, "mineshaft", "Apple", PROFILE);
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/22/26 m" + server + " " + layout))));
    }

    private boolean said(String text) {
        return game.said().stream().anyMatch(line -> line.contains(text));
    }

    @Test
    void countsKindsAndTellsTheHistory() {
        shaft("1A", "TOPA_1");
        assertEquals("Topaz", values.get(ShaftType.NAME).orElseThrow());
        assertTrue(values.get(ShaftType.SINCE).isEmpty());
        assertTrue(said("Topaz mineshaft · your first"), game.said().toString());
        now += 600_000;
        shaft("2B", "JASP_C");
        now += 600_000;
        shaft("3C", "TOPA_2");
        assertTrue(said("Topaz mineshaft · 1 other since the last, 20m 0s ago"), game.said().toString());
        assertEquals(2L, values.get(ShaftType.COUNT).orElseThrow());
        assertEquals(1L, values.get(ShaftType.SINCE).orElseThrow());
        assertEquals(66.7, values.get(ShaftType.PERCENT).orElseThrow());
        assertEquals(1200L, entered.getLast().get("seconds"));
        int before = game.said().size();
        shaft("3C", "TOPA_2");
        assertEquals(3, entered.size(), "a relog into the same shaft");
        assertEquals(before, game.said().size());
        assertEquals(1L, values.get(ShaftType.SINCE).orElseThrow());
        game.warp("mini9Z", "mining_3", "Apple", PROFILE);
        assertTrue(values.get(ShaftType.NAME).isEmpty());
    }

    @Test
    void withoutAProfileItStillAnswers() {
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini4D", "SKYBLOCK", null, "mineshaft", null));
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/22/26 m4D NEWW_1"))));
        assertTrue(values.get(ShaftType.NAME).isEmpty());
        game.ticks(101);
        assertEquals("NEWW_1", values.get(ShaftType.NAME).orElseThrow());
    }

    @Test
    void wantedTypesStandOut() {
        game.kernel().settings().set(ShaftType.LINE, false);
        shaft("1A", "RUBY_1");
        assertFalse(said("Ruby"));
        game.kernel().settings().set(ShaftType.BANNER, true);
        shaft("2B", "FAIR_1");
        assertTrue(game.alerts().stream().anyMatch(a -> a.contains("Vanguard mineshaft")), game.alerts().toString());
    }

    @Test
    void namesAndLists() {
        assertEquals("Littlefoot's Den", ShaftKind.of("LITT_L").title());
        assertEquals("Ruby Crystal mineshaft", ShaftKind.of("RUBY_C").title());
        assertEquals(ShaftKind.of("SAPP_1").id(), ShaftKind.of("SAPP_2").id());
        assertNotEquals(ShaftKind.of("OPAL_1").id(), ShaftKind.of("OPAL_C").id());
        assertTrue(ShaftKind.of("JASP_C").in("umber, jasper crystal"));
        assertFalse(ShaftKind.of("JASP_1").in("umber, jasper crystal"));
        assertTrue(ShaftKind.of("JASP_1").in("jasp_1"));
        assertFalse(ShaftKind.of("JASP_1").in(" , "));
        assertEquals("two in a row", ShaftType.history(0, 50));
        assertEquals("43 others since the last, 3 days ago", ShaftType.history(43, 260_000));
    }
}
