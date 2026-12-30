package io.github.maltenn.skyblockultimate.features.foraging;

import static io.github.maltenn.skyblockultimate.features.foraging.SafariHelper.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.Values;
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

/** What the Safari marks by the biome the player stands in: bee nests and critters without a tag. */
class SafariBiomesTest {
    private static final String APPLE = "11111111-1111-1111-1111-111111111111";
    private static final String MOUND = "texture:5dbaab74d1acd0abe9d04abe9928725de5d4495fcb63b647228caf6944c20800";
    private static final Vec3 SPAWN = new Vec3(-49.5, 68, 22.5);
    private static final Vec3 NEAR = new Vec3(-52, 70, 24), FAR = new Vec3(2, 67, 30);

    private final FakeSurvey sight = new FakeSurvey();
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private Subscription learning, mapped;
    private Vec3 feet = SPAWN;
    private String biome = "hypixel:torrhus";
    private long now;

    @BeforeEach void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), new ModuleDescriptor(module.id(),
                module.dependsOn(), module.features().stream()
                .filter(f -> Set.of("foraging.safari", "foraging.shards").contains(f.id().value())).toList()));
        // Everything the marks can say. What the player gets by default is in the platform's MarksTest.
        game.kernel().settings().set(SafariHelper.THING_MARK, "name");
        game.kernel().settings().set(SafariHelper.SPOT_MARK, "both");
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.of(feet); }
            @Override public Optional<String> biome() { return Optional.ofNullable(biome); }
        });
        game.services().setVisibleBlocks(sight);
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().settings();
        var paths = game.kernel().services().get(WalkedPaths.class);
        learning = paths.learn(Id.of("test.paths"));
        mapped = paths.mapped(Id.of("test.paths"));
        warp("mini1A", "safari");
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    private void warp(String server, String mode) {
        game.warp(server, mode, "Apple", APPLE);
        in(biome);
    }

    private void in(String next) {
        biome = next;
        now += 1000;
        game.ticks(20);
    }

    private void read(SeenEntity... seen) {
        game.accept(new Facts.Entities("Me", feet.x(), feet.y(), feet.z(), List.of(seen)));
    }

    private void caught(String name) {
        game.accept(new Facts.Chat(GameText.of("CAPTURE! You caught a " + name + " and gained 2x " + name + " Shard!"), false));
    }

    private static SeenEntity shown(int id, String item, double x) {
        return new SeenEntity(id, SeenEntity.ITEM_DISPLAY, item, x, 68, 22.5, 0, 0);
    }

    private static SeenEntity body(int id, String type, String variant, double x) {
        return new SeenEntity(id, SeenEntity.BODY, type, x, 68, 22.5, 1, 1, variant, null);
    }

    private static SeenEntity tag(int id, String name, double x) {
        return new SeenEntity(id, SeenEntity.NAME_TAG, "\uE087 " + name, x, 69, 22.5, .5, 2);
    }

    private List<Shape> marks() { return game.services().worldShapes().shapes(); }

    private List<String> labels() {
        return marks().stream().filter(Shape.Label.class::isInstance).map(s -> ((Shape.Label) s).text()).toList();
    }

    private long boxes() { return marks().stream().filter(Shape.Outline.class::isInstance).count(); }

    private boolean line() { return marks().stream().anyMatch(s -> s instanceof Shape.Line || s instanceof Shape.Guide); }

    private void depthTested() {
        for (var shape : marks()) {
            if (shape instanceof Shape.Outline o) assertFalse(o.throughWalls());
            if (shape instanceof Shape.Label l) assertFalse(l.throughWalls());
            assertFalse(shape instanceof Shape.Beam);
        }
    }

    @Test void theGameNamesTheBiomeOnEntry() {
        assertTrue(values.get(BIOME).isEmpty(), "nothing lives in the centre");
        assertTrue(values.get(SafariCard.KEY).isEmpty());
        for (String id : List.of("cavern", "forest", "haunted", "icy_caves", "icy")) {
            in("hypixel:" + id);
            String name = id.startsWith("icy") ? "icy" : id;
            assertEquals(name, values.get(BIOME).orElseThrow().toLowerCase(Locale.ROOT), "without a critter near, and standing still");
        }
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("⏣ Haunted Biome"))));
        read(tag(1, "Macaw", -45));
        assertEquals("Icy", values.get(BIOME).orElseThrow(), "the sidebar comes late");
        in("minecraft:plains");
        assertEquals("Haunted", values.get(BIOME).orElseThrow(), "an id we do not know says nothing");
        in(null);
        assertEquals("Haunted", values.get(BIOME).orElseThrow());
        in("hypixel:torrhus");
        assertTrue(values.get(BIOME).isEmpty());
        assertTrue(values.get(BIOME_LEFT).isEmpty());
    }

    @Test void nestsAreMarkedOnceSeenAndGoOnceSearched() {
        assertEquals(0, sight.open, "no search outside the Forest");
        in("hypixel:forest");
        assertEquals(1, sight.open);
        assertEquals(Set.of("minecraft:bee_nest"), sight.ids);
        assertEquals(List.of(), marks());
        sight.see(SafariNests.NEST, "minecraft:air", 0, FAR, NEAR);
        game.ticks(5);
        assertEquals(2, boxes());
        assertEquals(List.of("Honeybug?"), labels(), "only the nearest is named");
        depthTested();
        assertFalse(line(), "nobody searches yet");
        click("minecraft:beehive", FAR);
        assertEquals(2, boxes());
        click(SafariNests.NEST, NEAR);
        game.ticks(20);
        assertEquals(1, boxes());
        assertTrue(line(), "on to the next one");
        depthTested();
        now += 3 * 60_000;
        game.ticks(5);
        assertFalse(line(), "the player does something else");
        assertEquals(1, boxes());
        click(SafariNests.NEST, FAR);
        game.ticks(5);
        assertEquals(List.of(), marks());
        in("hypixel:cavern");
        assertEquals(0, sight.open);
        in("hypixel:forest");
        assertEquals(List.of(), marks(), "still searched");
        warp("mini2A", "safari");
        assertEquals(2, boxes(), "a new visit");
    }

    private void click(String block, Vec3 at) { game.kernel().events().post(new BlockUsed(block, at, now)); }

    @Test void aCaughtHoneybugEndsTheNests() {
        in("hypixel:forest");
        sight.see(SafariNests.NEST, "minecraft:air", 0, FAR, NEAR);
        click(SafariNests.NEST, NEAR);
        game.ticks(20);
        assertTrue(line());
        caught("Honeybug");
        assertEquals(List.of(), marks());
        assertEquals(0, sight.open);
        settings.set(MARK, "all");
        game.ticks(20);
        assertEquals(1, boxes());
        settings.set(NESTS, false);
        assertEquals(List.of(), marks());
        assertEquals(0, sight.open);
        settings.set(NESTS, true);
        settings.set(Setting.toggle("foraging.safari.enabled", true), false);
        game.kernel().features().refresh();
        assertEquals(0, sight.open);
        assertEquals(List.of(), marks());
    }

    @Test void aMoundAtRestInTheCavern() {
        var mound = shown(5, MOUND, -45);
        in("hypixel:haunted");
        read(mound);
        read(mound);
        assertEquals(List.of(), marks(), "only where they live");
        in("hypixel:cavern");
        read(mound, shown(6, "texture:00", -44));
        read(mound, shown(6, "texture:00", -44));
        assertEquals(List.of("Rockmite mound"), labels());
        assertTrue(values.get(NEAREST_NEW).isEmpty(), "a wall may be between, so the card stays quiet");
        depthTested();
        read(new SeenEntity(5, SeenEntity.ITEM_DISPLAY, MOUND, -44, 68, 22.5, 0, 0, 3L));
        assertEquals(List.of(), marks(), "it moves");
        read(mound, tag(9, "Rockmite", -45));
        read(mound, tag(9, "Rockmite", -45));
        assertEquals(List.of(""), labels(), "one mark on the tag, which has the name");
        assertEquals(1, boxes());
        caught("Rockmite");
        now += 4000;
        read(mound);
        read(mound);
        assertEquals(List.of(), marks());
    }

    @Test void theGreenShulkerInTheForest() {
        in("hypixel:forest");
        var green = body(3, "minecraft:shulker", "green", -45);
        read(green, shown(4, "minecraft:green_shulker_box", -45), body(5, "minecraft:shulker", "purple", -42),
                body(6, "minecraft:bat", null, -41));
        assertEquals(List.of("Hideonfloor"), labels(), "body and box are one critter");
        read(shown(4, "minecraft:green_shulker_box", -45));
        assertEquals(List.of("Hideonfloor"), labels());
        settings.set(UNTAGGED, false);
        assertEquals(List.of(), marks());
        settings.set(UNTAGGED, true);
        read(green);
        assertEquals(1, boxes());
        settings.set(MARK, "off");
        assertEquals(List.of(), marks());
        settings.set(MARK, "uncaught");
        read(body(3, "minecraft:shulker", "green", -5));
        assertEquals(List.of(), marks(), "beyond the range");
    }

    /** Its display moves in three ticks where others take one or none. Only the game's code sees that. */
    @Test void aDisguisedDuplicoIsNotGivenAway() {
        in("hypixel:haunted");
        read(new SeenEntity(3, SeenEntity.ITEM_DISPLAY, "minecraft:painting", -45, 68, 22.5, 0, 0, 3L));
        assertEquals(List.of(), marks());
        assertTrue(values.get(NEAREST_NEW).isEmpty());
        assertEquals(Set.of(), game.session().mobs().watchedShown(), "item displays there are not even read");
        read(tag(4, "Duplico", -45));
        assertEquals(List.of(""), labels(), "found, its tag shows its name");
    }

    @Test void batsInTheHauntedBiome() {
        in("hypixel:haunted");
        read(body(3, "minecraft:bat", null, -45), body(4, "minecraft:bat", null, -41));
        assertEquals(List.of("Bloodbat", "Bloodbat"), labels());
        depthTested();
        settings.set(MAX_MARKS, 1L);
        assertEquals(1, labels().size());
        read();
        assertEquals(List.of(), marks());
        read(body(3, "minecraft:bat", null, -45));
        warp("mini2A", "safari");
        assertEquals(List.of(), marks());
        settings.set(UNTAGGED, false);
        read(body(3, "minecraft:bat", null, -45));
        assertEquals(List.of(), marks());
    }

    @Test void theCentreNamesTheWaysOut() {
        game.ticks(20);
        assertEquals(List.of("Cavern", "Forest", "Haunted", "Icy"), labels(), "nothing caught yet: only names");
        caught("Honeybug");
        in("hypixel:torrhus");
        long forest = SafariCritter.of(SafariCritter.Biome.FOREST).size() - 1;
        assertTrue(labels().contains("Forest · " + forest + " left"), labels().toString());
        assertTrue(values.get(SafariCard.KEY).orElseThrow().toString().contains("Forest " + forest));
        for (var critter : SafariCritter.of(SafariCritter.Biome.FOREST)) caught(critter.name());
        in("hypixel:torrhus");
        assertTrue(labels().contains("Forest · all caught"), labels().toString());
        in("hypixel:forest");
        assertEquals(List.of(), labels());
        in("hypixel:torrhus");
        settings.set(SIGNS, false);
        assertEquals(List.of(), labels());
    }

    private String shown() { return values.get(BIOME).orElse(""); }

    @Test void theSidebarAndTheCrittersComeAfterTheGame() {
        in("hypixel:icy");
        assertTrue(values.get(BIOME_LEFT).orElseThrow() > 0);
        assertEquals("Icy", values.get(SafariCard.KEY).orElseThrow().area().biome());
        in("minecraft:plains");
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("⏣ Critter Safari"))));
        read(tag(1, "Macaw", -45));
        in(null);
        assertEquals("Forest", shown(), "where the critter near lives");
    }

    @Test void aNewVisitForgetsTheLastBiome() {
        in("hypixel:cavern");
        biome = null;
        warp("mini2A", "safari");
        assertEquals("", shown());
        in("hypixel:forest");
        assertEquals("Forest", shown());
    }
}
