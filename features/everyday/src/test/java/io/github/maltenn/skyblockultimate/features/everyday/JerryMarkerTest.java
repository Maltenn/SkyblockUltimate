package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.Election;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class JerryMarkerTest {
    @TempDir Path folder;
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private boolean enabled = true;
    private Values values;
    private Vec3 feet = new Vec3(0, 64, 0);
    private final List<String> events = new ArrayList<>();
    private final List<Map<String, Object>> payloads = new ArrayList<>();

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> now,
                feature -> enabled && feature.enabledByDefault() && feature.id().value().equals("everyday.jerry_marker"),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        // Everything the marks can say. What the player gets by default is in the platform's MarksTest.
        game.kernel().settings().set(JerryMarker.MARK, "name");
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.of(feet); }
            public Optional<Look> look() { return Optional.of(new Look(0, 0)); }
        });
        values = game.session().values();
        game.services().triggers().listenAll((id, fields) -> {
            events.add(id.value());
            payloads.add(fields);
        });
        island("hub");
    }

    private void perk(boolean active) {
        var term = Election.Term.at(now);
        game.election(Optional.of(new Election.Snapshot("Derpy", "", active ? List.of(new Election.Perk("Jerrypocalypse", "")) : List.of(),
                Optional.empty(), term.year(), now, List.of(), term.open(now))));
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
        assertTrue(game.alerts().isEmpty());
    }

    private void island(String mode) {
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, mode, null));
    }

    private void scan(String... names) {
        var bodies = new ArrayList<SeenEntity>();
        int id = 0;
        for (String name : names) {
            double z = 12 + id * 3;
            bodies.add(new SeenEntity(++id, SeenEntity.MOB, "minecraft:villager", 0, 64, z, 1, 1));
            bodies.add(new SeenEntity(id + 100, SeenEntity.NAME_TAG, "[Lv1]  " + name, 0, 65.2, z, 0, 0));
        }
        game.accept(new Facts.Entities("Me", feet.x(), feet.y(), feet.z(), bodies));
    }

    private List<Shape> shapes() { return game.services().worldShapes().shapes(); }

    private void empty() {
        assertEquals(List.of(), shapes());
        assertEquals(Element.EMPTY, JerryMarker.content(values));
        assertTrue(values.get(JerryMarker.VISIBLE).isEmpty());
        assertTrue(values.get(JerryMarker.COLOUR).isEmpty());
        assertTrue(values.get(JerryMarker.HITS).isEmpty());
        assertTrue(values.get(JerryMarker.DISTANCE).isEmpty());
        assertTrue(values.get(JerryMarker.DIRECTION).isEmpty());
    }

    private void green() {
        scan("Me's Green Jerry 3 Hits");
        var pos = new Vec3(0, 64, 12);
        var box = Box.around(pos, 1, 1);
        int green = 0xFF55FF55;
        assertEquals(List.of(new Shape.Outline(box, green, false, false),
                new Shape.Line(feet.add(0, 1, 0), box.center(), green, false),
                new Shape.Label(pos.add(0, 1.2, 0), "Green Jerry", green, false, true)), shapes());
        assertTrue(game.services().worldShapes().tagged().getFirst().living(), "no look shows it through walls");
        assertTrue(values.get(JerryMarker.ARMED).orElseThrow());
        assertEquals(1L, values.get(JerryMarker.VISIBLE).orElseThrow());
        assertEquals("green", values.get(JerryMarker.COLOUR).orElseThrow());
        assertEquals(3L, values.get(JerryMarker.HITS).orElseThrow());
        assertEquals(12.0, values.get(JerryMarker.DISTANCE).orElseThrow());
        assertEquals("ahead", values.get(JerryMarker.DIRECTION).orElseThrow());
        assertEquals(Ui.card(Ui.row("Green Jerry", "12 m ahead", Tone.NEUTRAL),
                Ui.row("Hits", "3", Tone.NEUTRAL), Element.EMPTY), JerryMarker.content(values));
    }

    @Test
    void perkAndDemand() {
        assertFalse(game.session().mobs().wanted());
        scan("Me's Green Jerry 3 Hits");
        empty();
        assertTrue(values.get(JerryMarker.ARMED).isEmpty());
        perk(true);
        assertTrue(game.session().mobs().wanted());
        green();
        perk(false);
        assertTrue(game.session().mobs().wanted());
        scan();
        empty();
        assertFalse(game.session().mobs().wanted());
        assertTrue(values.get(JerryMarker.ARMED).isEmpty());
    }

    @Test
    void chatWithoutTimerAndExpiry() {
        game.accept(new Facts.Chat(GameText.of("☺ There is a Green Jerry!"), false));
        green();
        scan();
        now = now.plusSeconds(599);
        game.ticks(20);
        assertTrue(game.session().mobs().wanted());
        now = now.plusSeconds(1);
        game.ticks(20);
        assertFalse(game.session().mobs().wanted());
        empty();
    }

    @Test
    void settingsTakeEffectWithoutAnotherRead() {
        perk(true);
        scan("Other's Golden Jerry 7 Hits");
        empty();
        var settings = game.kernel().settings();
        settings.set(JerryMarker.OTHERS, true);
        assertInstanceOf(Shape.Outline.class, shapes().getFirst());
        assertEquals(1, shapes().size());
        assertEquals(Element.EMPTY, JerryMarker.content(values));
        settings.set(JerryMarker.OTHERS, false);
        empty();
        scan("Me's Golden Jerry 7 Hits", "Me's Blue Jerry 1 Hit");
        assertTrue(shapes().contains(new Shape.Outline(Box.around(new Vec3(0, 64, 12), .3, 5), 0x59FFAA00, true, false)),
                "walls hide a mob, also a golden one");
        assertEquals(Ui.card(Ui.row("Golden Jerry", "12 m ahead", Tone.WARNING),
                Ui.row("Hits", "7", Tone.NEUTRAL), Ui.hint("1 more")), JerryMarker.content(values));
        settings.set(JerryMarker.OUTLINE, false);
        assertEquals(3, shapes().size());
        assertTrue(shapes().stream().noneMatch(s -> s instanceof Shape.Outline o && !o.filled()));
        settings.set(JerryMarker.BEAM, false);
        assertEquals(2, shapes().size());
        settings.set(JerryMarker.LINE, false);
        assertInstanceOf(Shape.Label.class, shapes().getFirst());
        assertEquals(1, shapes().size());
        settings.set(JerryMarker.MARK, "outline");
        assertTrue(shapes().isEmpty());
        settings.set(JerryMarker.HUD, false);
        assertEquals(Element.EMPTY, JerryMarker.content(values));
        settings.set(JerryMarker.HUD, true);
        assertNotEquals(Element.EMPTY, JerryMarker.content(values));
    }

    private void death(int id) {
        game.kernel().events().post(new MobDied(id, "Jerry", OptionalLong.empty(), List.of(), false));
    }

    @Test
    void onlyNewOwnIdsTrigger() {
        perk(true);
        game.kernel().settings().set(JerryMarker.OTHERS, true);
        green();
        death(1);
        empty();
        assertTrue(events.isEmpty());
        scan("Other's Green Jerry 3 Hits", "Me's Golden Jerry 7 Hits");
        scan("Other's Green Jerry 3 Hits", "Me's Golden Jerry 6 Hits");
        death(1);
        assertEquals(List.of("jerry.spotted"), events);
        assertEquals(Map.of("colour", "golden", "distance", 15L), payloads.getFirst());
        death(2);
        empty();
        assertEquals(List.of("jerry.spotted", "jerry.killed"), events);
        assertEquals(Map.of("colour", "golden"), payloads.getLast());
    }

    @Test
    void changesResetBaselineAndFeatureShutdownReleasesEverything() {
        perk(true);
        scan();
        green();
        for (String mode : List.of("garden", "hub")) {
            island(mode);
            empty();
            green();
        }
        game.kernel().events().post(new ProfileChanged(Optional.of("Apple"), "Pear"));
        empty();
        green();
        assertEquals(List.of("jerry.spotted"), events);
        enabled = false;
        game.kernel().features().refresh();
        empty();
        assertFalse(game.session().mobs().wanted());
        assertTrue(values.get(JerryMarker.ARMED).isEmpty());
    }

    @Test
    void halfMetreStepsAndZeroHits() {
        perk(true);
        green();
        var original = shapes();
        feet = feet.add(0, 0, .4);
        scan("Me's Green Jerry 2 Hits");
        assertSame(original, shapes());
        assertEquals(12.0, values.get(JerryMarker.DISTANCE).orElseThrow());
        feet = feet.add(0, 0, .1);
        scan("Me's Green Jerry 0 Hits");
        assertNotSame(original, shapes());
        assertEquals(11.5, values.get(JerryMarker.DISTANCE).orElseThrow());
        assertEquals(Ui.card(Ui.row("Green Jerry", "12 m ahead", Tone.NEUTRAL),
                Element.EMPTY, Element.EMPTY), JerryMarker.content(values));
    }
}
