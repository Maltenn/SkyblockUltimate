package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.KuudraFresh.*;
import static io.github.maltenn.skyblockultimate.features.combat.KuudraFreshPatternsTest.OWN;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Party;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class KuudraFreshTest {
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private long now;
    private final List<Map<String, Object>> starts = new ArrayList<>(), ends = new ArrayList<>();
    private final List<String> lines = new ArrayList<>();

    @BeforeEach
    void setup(@TempDir Path dir) {
        game = ReplayHarness.withServices(dir, () -> Instant.ofEpochSecond(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        game.services().triggers().listen(Id.of("combat.kuudra_fresh_started"), starts::add);
        game.services().triggers().listen(Id.of("combat.kuudra_fresh_ended"), ends::add);
        values.observe(ValueKey.of("sbu.alert.line", String.class), line -> line.ifPresent(lines::add));
        game.services().setParty(new Party() {
            @Override public Optional<String> localName() { return Optional.of("Me"); }
            @Override public boolean available() { return false; }
            @Override public boolean refresh() { throw new AssertionError("Unexpected request"); }
            @Override public Optional<String> name(String uuid) { return Optional.empty(); }
            @Override public Optional<String> uuid(String name) { return Optional.empty(); }
            @Override public Optional<Vec3> position(String uuid) { return Optional.empty(); }
        });
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("kuudra");
    }

    @AfterEach
    void clean() {
        assertEquals(List.of(), game.errors());
    }

    private void location(String island) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, island, null));
    }

    private void chat(String text) {
        game.accept(new Facts.Chat(GameText.of(text), false));
    }

    private void empty() {
        for (var key : List.of(COUNT, SECONDS, PARTY_SECONDS, LIST)) assertTrue(values.get(key).isEmpty());
    }

    @Test
    void countdownAndLocalEcho() {
        chat(OWN.replace("10", "5"));
        assertEquals(5L, values.get(SECONDS).orElseThrow());
        now++;
        chat("Party > mE: FRESH");
        assertEquals(List.of(Map.of("self", true, "seconds", 5L)), starts);
        chat("Party > [VIP]Alex: Fresh!");
        assertEquals(2L, values.get(COUNT).orElseThrow());
        assertEquals("You 4s · Alex 5s", values.get(LIST).orElseThrow());
        assertTrue(lines.isEmpty());
        now = 5;
        game.ticks(20);
        assertTrue(values.get(SECONDS).isEmpty());
        assertEquals(1L, values.get(PARTY_SECONDS).orElseThrow());
        now++;
        game.ticks(20);
        empty();
        assertEquals(List.of(Map.of("self", true), Map.of("self", false)), ends);
    }

    @Test
    void buildEndsAtFuel() {
        chat("[NPC] Elle: The supplies are in the lava!");
        for (int i = 1; i <= 6; i++) chat("Alex recovered one of Elle's supplies! (" + i + "/6)");
        chat(OWN.replace("10", "5"));
        chat("Party > Alex: FRESH");
        assertEquals(2L, values.get(COUNT).orElseThrow());
        chat("[NPC] Elle: The ballista is ready!");
        assertEquals("fuel", values.get(KuudraSupplies.PHASE).orElseThrow());
        empty();
        chat("Party > Sam: FRESH");
        assertEquals(5L, values.get(PARTY_SECONDS).orElseThrow());
        assertFalse(KuudraBuild.content(values).toString().contains("Fresh"));
    }

    @Test
    void islandChangesAreSilent() {
        chat(OWN.replace("10", "5"));
        for (String island : List.of("crimson_isle", "dungeon")) {
            location(island);
            chat(OWN);
            chat("Party > Alex: FRESH");
            empty();
        }
        location("kuudra");
        now = 12;
        game.ticks(20);
        empty();
        assertEquals(1, starts.size());
        assertTrue(ends.isEmpty());
        settings.set(DURATION, 12L);
        chat("Party > Alex: FRESH");
        assertEquals(12L, values.get(PARTY_SECONDS).orElseThrow());
    }

    @Test
    void partyAndLineAreIndependent() {
        settings.set(PARTY, false);
        settings.set(ALERT_SELF, true);
        chat("Party > Alex: FRESH");
        empty();
        chat(OWN);
        assertEquals(List.of("Fresh Tools · 10s"), lines);
    }
}
