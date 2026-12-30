package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.MobDied;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalLong;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AshfangTest {
    private static final String SOUL = AshfangTextures.KNOWN_SOUL.iterator().next();
    private static final String ORB = AshfangTextures.KNOWN_ORB.iterator().next();
    private final List<String> events = new ArrayList<>();
    private ReplayHarness game;
    private Values values;
    private long now = 1000;

    @BeforeEach
    void boot(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        // Everything the marks can say. What the player gets by default is in the platform's MarksTest.
        game.kernel().settings().set(Ashfang.MARK, "name");
        values = game.kernel().services().get(Values.class);
        // Keep the independent damaged-mob percentage labels out of the shape assertions.
        game.kernel().settings().set(MobHealth.LABELS, false);
        game.kernel().settings().set(CrimsonMinibosses.SCOPE, "off");
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        visit();
        game.services().triggers().listenAll((id, fields) -> {
            if (id.value().startsWith("combat.ashfang_")) events.add(id.value().substring("combat.ashfang_".length()));
        });
    }

    @AfterEach
    void healthy() { assertEquals(List.of(), game.errors()); }

    private void visit() {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "crimson_isle", null));
        area("Ruins of Ashfang");
    }

    private void area(String name) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("12/14/26 mini1A"), GameText.of("⏣ " + name))));
    }

    private void chat(String text) { game.accept(new Facts.Chat(GameText.of(text), false)); }

    private SeenEntity head(int id, String hash, int x) {
        return new SeenEntity(id, SeenEntity.HEAD, "texture:" + hash, x, 137, -1016, .5, 2, 10L);
    }

    private void mob(List<SeenEntity> rows, int id, int x, String tag) {
        rows.add(new SeenEntity(id, SeenEntity.MOB, null, x, 137, -1016, 1, 1));
        rows.add(new SeenEntity(id + 1, SeenEntity.NAME_TAG, tag, x, 138.5, -1016, .5, 1.975));
    }

    private void read(int hp, boolean minions, SeenEntity... heads) {
        var rows = new ArrayList<>(List.of(heads));
        mob(rows, 1, -485, "☠ Ashfang " + hp + "M/50M❤");
        if (minions) {
            mob(rows, 3, -482, "[Lv200] Ashfang Follower 10M/10M❤");
            mob(rows, 5, -488, "[Lv200] Ashfang Underling 10M/10M❤");
            mob(rows, 7, -479, "[Lv200] Ashfang Acolyte 10M/10M❤");
        }
        game.accept(new Facts.Entities("Me", -485, 137, -1016, rows));
    }

    private AshfangCard card() { return values.get(Ashfang.CARD).orElseThrow(); }

    @Test
    void idleAndOutside() {
        read(50, false, head(10, ORB, -485));
        assertTrue(values.get(Ashfang.CARD).isEmpty());
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        area("Stronghold");
        read(48, true, head(10, ORB, -485));
        assertTrue(values.get(Ashfang.STATE).isEmpty());
        assertTrue(events.isEmpty());
    }

    @Test
    void arrivalAndReturnAreSilent() {
        for (int i = 0; i < 2; i++) {
            visit();
            for (int j = 0; j < 2; j++) read(48, true, head(10, ORB, -484), head(11, SOUL, -483));
            assertEquals(1, card().souls());
            assertTrue(events.isEmpty());
            assertTrue(values.get(ValueKey.of("sbu.alert.line", String.class)).isEmpty());
            game.accept(new Facts.Location("mini2A", "SKYBLOCK", null, "hub", null));
            assertTrue(values.get(Ashfang.CARD).isEmpty());
            assertTrue(game.services().worldShapes().shapes().isEmpty());
        }
    }

    @Test
    void fullFight() {
        read(50, false);
        game.kernel().settings().set(Ashfang.SOUL_TEXTURES, "other, " + "b".repeat(64));
        read(48, true, head(10, ORB, -490), head(11, SOUL, -484), head(12, "b".repeat(64), -492));
        assertEquals(48_000_000, card().hp());
        assertEquals(2, card().souls());
        assertEquals(1, card().followers());
        assertEquals(1, card().underlings());
        assertEquals(1, card().acolytes());
        var shapes = game.services().worldShapes().shapes();
        assertEquals(9, shapes.size(), shapes::toString);
        var limits = game.services().renderLimits();
        assertTrue(limits.current().local().particles().isEmpty());
        game.kernel().settings().set(Ashfang.HIDE_PARTICLES, true);
        assertEquals(24, limits.current().local().particles().iterator().next().radius());
        var fills = new ArrayList<Integer>();
        for (var shape : shapes) {
            if (shape instanceof Shape.Label label) {
                assertTrue(label.showDistance());
                assertFalse(label.throughWalls());
            } else if (shape instanceof Shape.Outline box) {
                assertFalse(box.throughWalls());
                if (box.filled()) fills.add(box.argb() >>> 24);
            }
        }
        assertEquals(2, fills.stream().distinct().count());
        now += 2000;
        read(46, true, head(10, ORB, -489));
        assertEquals(1, card().delivered());
        assertEquals(1_000_000, card().dps());
        assertEquals(46, card().ttk());
        read(46, true, head(10, ORB, -490));
        read(46, true, head(10, ORB, -487));
        String freeze = AshfangPatterns.FREEZE.examples().getFirst();
        game.accept(new Facts.Chat(new GameText(freeze, "§c" + freeze), false));
        assertEquals(3000, card().frozenMs());
        chat(" ☠ You were killed by Ashfang.");
        assertEquals(1, card().deaths());
        now += 44_100;
        read(46, true);
        assertEquals(0, card().recallMs());
        assertTrue(AshfangCard.content(values).toString().contains("any moment"), "sources say 46 and 50 seconds");
        chat("    ASHFANG DOWN!");
        death(1, "Ashfang");
        assertTrue(limits.current().local().particles().isEmpty());
        assertEquals(List.of("started", "soul_delivered", "orb_close", "frozen", "recall", "killed"), events);
        assertEquals("Killed in 46s · best 46s", card().recap());
        assertEquals(1L, values.get(ValueKey.of("combat.ashfang_kills", Long.class)).orElseThrow());
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        now += 8000;
        game.ticks(20);
        assertTrue(values.get(Ashfang.CARD).isEmpty());
    }

    private void death(int id, String name) {
        game.kernel().events().post(new MobDied(id, name, OptionalLong.empty(), List.of(), false));
    }

    @Test
    void freezeStartsAloneAndExpiresWithoutAnotherRead() {
        read(50, false);
        chat(AshfangPatterns.FREEZE.examples().getLast());
        assertEquals(List.of("started", "frozen"), events);
        assertTrue(values.get(ValueKey.of("combat.ashfang_frozen", Boolean.class)).orElseThrow());
        now += 3000;
        game.ticks(60);
        assertFalse(values.get(ValueKey.of("combat.ashfang_frozen", Boolean.class)).orElseThrow());
        now += 17_000;
        game.ticks(20);
        assertTrue(values.get(Ashfang.CARD).isEmpty());
    }

    @Test
    void observedRecallAndCustomOrb() {
        game.kernel().settings().set(Ashfang.ORB_TEXTURES, "d".repeat(64));
        read(48, true, head(15, "d".repeat(64), -490));
        assertEquals(1L, values.get(ValueKey.of("combat.ashfang_orbs", Long.class)).orElseThrow());
        var rows = new ArrayList<SeenEntity>();
        mob(rows, 1, -485, "☠ Ashfang 48M/50M❤");
        mob(rows, 3, -482, "[Lv200] Ashfang Follower 10M/10M❤");
        game.accept(new Facts.Entities("Me", -485, 137, -1016, rows));
        now += 46_100;
        read(48, false);
        assertEquals(List.of("recall"), events);
        assertEquals(46_100, card().recallMs());
    }

    @Test
    void candidateIsNeverMarkedAndDeathCanLeadChat() {
        read(49, true);
        death(3, "Ashfang Follower");
        String hash = "c".repeat(64);
        read(49, false, head(10, hash, -482));
        assertEquals(hash, values.get(ValueKey.of("combat.ashfang_soul_candidate", String.class)).orElseThrow());
        assertEquals(0, card().souls());
        assertEquals(List.of(), game.services().worldShapes().shapes());
        death(1, "Ashfang");
        chat("ASHFANG DOWN!");
        assertEquals(List.of("killed"), events);
    }
}
