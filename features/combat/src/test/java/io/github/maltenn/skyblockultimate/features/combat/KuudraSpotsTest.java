package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.KuudraSpots.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.testkit.SafeMarks;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class KuudraSpotsTest {
    private static final SkyblockItem PEARL = new SkyblockItem("ENDER_PEARL", Optional.empty(),
            "Ender Pearl", List.of(), 1, Optional.empty(), "", false, Optional.empty(), 0, 0, false,
            Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
    private final List<Map<String, Object>> thrown = new ArrayList<>(), learned = new ArrayList<>();
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private ValuePublisher<SkyblockItem> held;
    private Look look = new Look(0, 0);
    private Vec3 feet = new Vec3(.5, 1, .5);
    private int reads;
    private long now;

    @BeforeEach
    void setup(@TempDir Path dir) {
        game = ReplayHarness.withServices(dir, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.session().values();
        settings = game.kernel().settings();
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.of(feet); }
            public Optional<Look> look() { reads++; return Optional.ofNullable(look); }
        });
        game.services().triggers().listen(Id.of("combat.kuudra_pearl_thrown"), thrown::add);
        game.services().triggers().listen(Id.of("combat.kuudra_spot_learned"), learned::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("mini1", "kuudra");
        held = values.publish(SkyblockValues.HELD_ITEM);
    }

    @AfterEach
    void healthy() { assertEquals(List.of(), game.errors()); }

    private void location(String server, String island) {
        game.accept(new Facts.Location(server, "SKYBLOCK", null, island, null));
    }

    private SeenEntity tag(int id, int x, int z, boolean done) {
        return new SeenEntity(id, SeenEntity.NAME_TAG, done ? "Supply received!" : "Place a supply chest here!",
                x, 0, z, 0, 0);
    }

    private void scan(SeenEntity... tags) {
        game.accept(new Facts.Entities("Me", feet.x(), feet.y(), feet.z(), List.of(tags)));
    }

    private List<Shape> shapes() { return game.services().worldShapes().shapes(); }

    private void start() {
        scan(tag(1, 0, 20, false));
        held.set(PEARL);
    }

    @Test
    void guideAndScope() {
        scan(tag(1, 0, 20, false));
        assertEquals(List.of(Map.of("known", 1L)), learned);
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(CARD).isEmpty());
        game.ticks(8);
        assertEquals(0, reads);
        held.set(PEARL);
        assertEquals(3, shapes().size());
        assertFalse(assertInstanceOf(Shape.Outline.class, shapes().getFirst()).filled());
        assertTrue(assertInstanceOf(Shape.Outline.class, shapes().getLast()).filled());
        assertEquals(20, values.get(DISTANCE).orElseThrow(), .01);
        assertTrue(values.get(FLIGHT).orElseThrow() > 0);
        assertFalse(values.get(ALIGNED).orElseThrow());
        settings.set(ALIGNED_SOUND, true);
        look = new Look(0, values.get(PITCH).orElseThrow().floatValue());
        game.ticks(6);
        assertTrue(values.get(ALIGNED).orElseThrow());
        assertEquals(1, game.alerts().size());
        settings.set(ARC, "both");
        assertEquals(4, shapes().size());
        settings.set(PITCH_OFFSET, 3.0);
        assertFalse(values.get(ALIGNED).orElseThrow());
        feet = feet.add(0, 0, -60);
        game.ticks(2);
        assertEquals(2, shapes().size());
        assertTrue(PearlCard.content(values).toString().contains("Out of reach"));
        location("mini2", "hub");
        assertTrue(shapes().isEmpty());
        for (var key : List.of(DISTANCE, FLIGHT, PITCH, ALIGNED, CARD, LANDING, KNOWN)) {
            assertTrue(values.get(key).isEmpty());
        }
    }

    @Test
    void targetAndPersistence() {
        scan(tag(1, 0, 20, false), tag(2, 10, 0, false), tag(3, 0, 3, false));
        held.set(PEARL);
        assertEquals(20, values.get(DISTANCE).orElseThrow(), .01);
        settings.set(TARGET, "nearest");
        assertEquals(10, values.get(DISTANCE).orElseThrow(), .01);
        settings.set(TARGET, "look");
        look = null;
        game.ticks(2);
        assertEquals(10, values.get(DISTANCE).orElseThrow(), .01);
        assertTrue(PearlCard.content(values).toString().contains("Pitch"));
        scan(tag(2, 10, 0, true));
        assertEquals(20, values.get(DISTANCE).orElseThrow(), .01);
        location("mini2", "kuudra");
        // SERVER comes from the sidebar, independently of the mode packet.
        values.publish(SkyblockValues.SERVER).set("mini2");
        held.set(PEARL);
        assertEquals(3L, values.get(KNOWN).orElseThrow());
        assertEquals(10, values.get(DISTANCE).orElseThrow(), .01);
    }

    @Test
    void separatesTiersAndProfiles() {
        var area = values.publish(SkyblockValues.AREA);
        var profile = values.publish(SkyblockValues.PROFILE_ID);
        profile.set("first");
        area.set("Kuudra's Hollow (T5)");
        start();
        area.set("Kuudra's Hollow (T2)");
        assertEquals(0L, values.get(KNOWN).orElseThrow());
        area.set("Kuudra's Hollow (T5)");
        assertEquals(1L, values.get(KNOWN).orElseThrow());
        profile.set("second");
        assertEquals(0L, values.get(KNOWN).orElseThrow());
        profile.set("first");
        assertEquals(1L, values.get(KNOWN).orElseThrow());
        game.accept(new Facts.Chat(GameText.of("Alex recovered one of Elle's supplies! (6/6)"), false));
        assertTrue(values.get(CARD).isEmpty());
    }

    @Test
    void feedbackAndExpiry() {
        start();
        var eye = feet.add(0, 1.62, 0);
        var direction = PearlArc.direction(0, values.get(PITCH).orElseThrow());
        game.kernel().events().post(new ItemUsed(PEARL, eye, direction, now));
        assertEquals(true, thrown.getFirst().get("on_target"));
        long left = values.get(LANDING).orElseThrow();
        now += 100;
        game.ticks(2);
        assertEquals(left - 1, values.get(LANDING).orElseThrow());
        game.kernel().events().post(new ItemUsed(PEARL, eye, new Vec3(0, 0, 1), now));
        assertEquals(false, thrown.getLast().get("on_target"));
        assertTrue(PearlCard.content(values).toString().contains("short"));
        held.clear();
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(CARD).isPresent());
        now += 2000;
        scan();
        assertTrue(values.get(CARD).isEmpty());
        assertTrue(values.get(LANDING).isEmpty());
        assertTrue(values.get(Id.of("sbu.alert.line")).orElseThrow().toString().contains("short"));
        assertEquals(1L, values.get(Id.of("sbu.alert.line_count")).orElseThrow());
    }

    private void chat(String text) { game.accept(new Facts.Chat(GameText.of(text), false)); }

    private List<String> labels() {
        return shapes().stream().filter(Shape.Label.class::isInstance).map(s -> ((Shape.Label) s).text()).toList();
    }

    @Test
    void noFarThrowingPlaceWhileOneIsUnderTheSafeMark() {
        feet = new Vec3(-139.5, 78, -89.5);
        held.set(PEARL);
        scan();
        assertEquals(List.of("Safe (maybe)"), labels().stream().filter(s -> s.endsWith("(maybe)")).distinct().toList());
        SafeMarks.check(game, 0x71EFAC, Tone.SUCCESS);
        settings.set(SAFE_SPOTS, false);
        assertTrue(labels().contains("Throw · Square (maybe)"), "Without that mark the place gets its own");
        assertTrue(shapes().stream().anyMatch(s -> s instanceof Shape.Outline o && o.box().equals(Box.block(-140, 78, -90))));
    }

    @Test
    void bundledSpotsAreQuietAndSurviveAWarp() {
        feet = new Vec3(-100, 78, -110);
        scan();
        assertEquals(List.of("Safe (maybe)", "Safe (maybe)"), labels());
        held.set(PEARL);
        assertEquals(List.of("Equals", "Safe (maybe)", "Safe (maybe)", "Throw · Shop (maybe)"), labels(),
                "The pile aimed at, and only the nearest place to throw from");
        assertTrue(values.get(PITCH).isPresent(), "The first run needs no learned place");
        game.accept(new Facts.Chat(GameText.of("[NPC] Elle: Okay adventurers, I will go and fish up Kuudra!"), false));
        assertTrue(values.get(PITCH).isEmpty(), "Nothing to throw towards before the supplies fall");
        game.accept(new Facts.Chat(GameText.of("[NPC] Elle: ARGH! All of the supplies fell into the lava! You need to retrieve them quickly!"), false));
        assertTrue(values.get(PITCH).isPresent());
        settings.set(STAND_SPOTS, false);
        assertEquals(List.of("Equals", "Safe (maybe)", "Safe (maybe)"), labels());
        settings.set(STAND_SPOTS, true);
        settings.set(OWN_SPOTS, "-90 78 -128 Mine");
        assertEquals(List.of("Equals", "Mine", "Safe (maybe)", "Throw · Shop (maybe)"), labels());
        game.accept(new Facts.Chat(GameText.of("[NPC] Elle: OMG! Great work collecting my supplies!"), false));
        assertTrue(shapes().isEmpty(), "Nothing after supplies");
        location("mini2", "hub");
        assertTrue(shapes().isEmpty());
        held.clear();
        location("mini3", "kuudra");
        held.clear();
        scan();
        assertTrue(labels().containsAll(List.of("Mine", "Safe (maybe)")), labels().toString());
        settings.set(SAFE_SPOTS, false);
        settings.set(STAND_SPOTS, false);
        assertTrue(shapes().isEmpty());
        assertEquals(List.of(), game.alerts());
    }

    @Test
    void phasesAndPersonalSpots() {
        start();
        settings.set(ADD_HERE, true);
        assertFalse(settings.get(ADD_HERE));
        assertEquals("0 1 0 Spot 1", settings.get(OWN_SPOTS));
        assertEquals(5, shapes().size());
        game.accept(new Facts.Chat(GameText.of("[NPC] Elle: OMG! Great work collecting my supplies!"), false));
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(CARD).isEmpty());
        settings.set(SUPPLIES_ONLY, false);
        assertEquals(5, shapes().size());
        settings.set(CLEAR_OWN, true);
        assertFalse(settings.get(CLEAR_OWN));
        assertEquals("", settings.get(OWN_SPOTS));
        settings.set(OWN_SPOTS, "1 2 3;".repeat(16));
        assertTrue(shapes().size() <= 16);
        settings.set(Setting.toggle("combat.kuudra_spots.enabled", true), false);
        game.kernel().features().refresh();
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(CARD).isEmpty());
    }

    @Test
    void aStandingPlaceAimsAtItsOwnPileFromTheFirstRun() {
        feet = new Vec3(-66.5, 78, -121.5);
        look = new Look((float) PearlArc.bearing(feet, new Vec3(-97.5, 79, -98.5)), 0);
        held.set(PEARL);
        scan();
        assertTrue(labels().contains("Triangle"), "Not Equals, which is looked at: " + labels());
        settings.set(TARGET, "look");
        assertTrue(labels().contains("Equals"), labels().toString());
        settings.set(TARGET, "place");
        // Its tag says the pile is full: another one then.
        scan(new SeenEntity(1, SeenEntity.NAME_TAG, "Supply received!", -94, 81, -106, 0, 0));
        assertFalse(labels().contains("Triangle"), labels().toString());
        assertTrue(values.get(DISTANCE).isPresent());
    }

    @Test
    void squareTakesThePileOfCratePriority() {
        held.set(PEARL);
        chat("[NPC] Elle: Okay adventurers, I will go and fish up Kuudra!");
        feet = CrateSpot.EQUALS.pickup;
        scan();
        chat("[NPC] Elle: Head over to the main platform, I will join you when I get a bite!");
        chat("[NPC] Elle: Not again!");
        chat("Party > Alex: No Shop!");
        assertEquals("shop", values.get(KuudraPriority.DROP).orElseThrow());
        feet = new Vec3(-139.5, 79, -89.5);
        scan();
        assertTrue(labels().contains("Shop"), labels().toString());
    }
}
