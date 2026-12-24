package io.github.maltenn.skyblockultimate.features.mining;

import static io.github.maltenn.skyblockultimate.features.mining.HollowsVeins.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.domain.world.AreaFact;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class HollowsVeinsTest {
    private static final Vec3 P = new Vec3(300, 100, 300);
    private static final String RED = "minecraft:red_stained_glass";
    private static final String MODE = "crystal_hollows";
    private ReplayHarness game;
    private Settings settings;
    private String clipboard, name = "Miner";
    private boolean blocked;
    private final Set<String> watched = new HashSet<>();
    private TargetBlock target;
    private Vec3 feet = P.add(-3, 0, 0);

    @BeforeEach void start(@TempDir Path folder) {
        assertEquals(MODE, Islands.id(MiningTab.CRYSTAL_HOLLOWS));
        assertEquals(MiningTab.CRYSTAL_HOLLOWS, Islands.id(MODE));
        var module = new GeneratedModule().modules().getFirst();
        var feature = module.features().stream().filter(f -> f.id().equals(Id.of(ID))).findFirst().orElseThrow();
        assertFalse(feature.enabledByDefault());
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new ModuleDescriptor(module.id(), module.dependsOn(), List.of(feature)));
        settings = game.kernel().settings();
        game.services().setParty(new Party() {
            @Override public Optional<String> localName() { return Optional.of(name); }
            @Override public boolean available() { return false; }
            @Override public boolean refresh() { throw new AssertionError(); }
            @Override public Optional<String> name(String uuid) { return Optional.empty(); }
            @Override public Optional<String> uuid(String player) { return Optional.empty(); }
            @Override public Optional<Vec3> position(String uuid) { return Optional.empty(); }
        });
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.of(feet); }
            @Override public boolean targetAvailable() { return true; }
            @Override public Optional<TargetBlock> target() { return Optional.ofNullable(target); }
        });
        game.services().setBlockChanges(new BlockChanges() {
            @Override public boolean available() { return true; }
            @Override public io.github.maltenn.skyblockultimate.api.event.Subscription watch(Set<String> ids) {
                watched.addAll(ids);
                return () -> watched.removeAll(ids);
            }
        });
        game.services().modCommands().installClipboard(() -> clipboard, text -> clipboard = text);
        enter("mini1A");
        mine(RED, 0);
        assertTrue(shapes().isEmpty());
        settings.set(Setting.toggle(ID + ".enabled", false), true);
        game.kernel().features().refresh();
        assertTrue(command("count").startsWith("No veins remembered yet"));
    }

    private void enter(String server) {
        game.warp(server, MODE, "Apple", "12345678123412341234123456789abc");
        area(server, "Jungle");
    }

    private void area(String server, String area) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("12/14/26 m" + server.substring(4)), GameText.of("⏣ " + area))));
    }

    private void mine(String id, int x) {
        game.kernel().events().post(new BlockBroken(id, P.add(x, 0, 0), 1));
    }

    private void serverChange(String from, String to, int x) {
        if (watched.contains(from) || watched.contains(to))
            game.kernel().events().post(new BlockChanged(from, to, P.add(x, 0, 0), 1));
    }

    private List<Shape> shapes() {
        game.ticks(11);
        return game.services().worldShapes().shapes();
    }

    private String command(String input) { return game.services().modCommands().run("veins " + input).text(); }

    @AfterEach void quiet() {
        assertEquals(List.of(), game.errors());
        assertEquals(List.of(), game.alerts());
    }

    @Test void warpsAndCommands() {
        mine(RED, 0);
        enter("mini1A");
        mine(RED + "_pane", 1);
        assertEquals("1 vein remembered, 0 mined in more than one lobby", command("count"));
        assertTrue(shapes().isEmpty());
        settings.set(SINGLES, true);
        assertEquals("Ruby ?", ((Shape.Label) shapes().getFirst()).text());
        enter("mini2A");
        mine(RED, 0);
        assertEquals("1 vein remembered, 1 mined in more than one lobby", command("count"));
        Shape.Label mark = (Shape.Label) shapes().getFirst();
        assertFalse(mark.throughWalls());
        assertEquals("Ruby", mark.text());
        name = "Other";
        enter("mini1A");
        assertTrue(command("count").startsWith("No veins remembered yet"));
        name = "Miner";
        enter("mini1A");
        mine(RED, 12);
        assertTrue(command("nonsense").startsWith("Try /sbu veins"));
        command("forget nearest");
        command("clear");
        assertEquals("Copied 1 waypoint", command("copy"));
        assertEquals("312 100 300 Ruby", clipboard);
        command("clear confirm");
        enter("mini2A");
        assertTrue(command("count").startsWith("No veins remembered yet"));
    }

    /** Mining islands break blocks on the server, so the client's own break event may never come. */
    @Test void serverBreaksOfTheAimedBlockCount() {
        String air = "minecraft:air";
        serverChange(RED, air, 0);
        target = new TargetBlock(RED, P);
        serverChange(RED, air, 1);
        serverChange(air, RED, 0);
        serverChange("minecraft:stone", air, 0);
        serverChange(RED, RED + "_pane", 0);
        assertTrue(command("count").startsWith("No veins remembered yet"));
        serverChange(RED, air, 0);
        assertEquals("1 vein remembered, 0 mined in more than one lobby", command("count"));
        enter("mini2A");
        serverChange(RED, air, 0);
        assertEquals("1 vein remembered, 1 mined in more than one lobby", command("count"));
        settings.set(Setting.toggle(ID + ".enabled", false), false);
        game.kernel().features().refresh();
        assertEquals(Set.of(), watched);
    }

    @Test void structuresDecorationsAndPlacement() {
        for (HollowsPlace place : HollowsPlace.values()) {
            if (!place.area) continue;
            area("mini1A", place.name);
            mine(RED, 0);
        }
        area("mini1A", "Jungle");
        mine("minecraft:black_stained_glass", 0);
        mine("minecraft:glass", 0);
        var item = new SkyblockItem("STAINED_GLASS:14", Optional.empty(), "", List.of(), 1, Optional.empty(), "", false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
        game.kernel().events().post(new BlockUsed("minecraft:stone", P.add(0, -1, 0), 1));
        game.kernel().events().post(new ItemUsed(item, P, P, 1));
        mine(RED, 0);
        HollowsBook.of(game.session().values()).learn("m1A", HollowsPlace.JUNGLE_TEMPLE,
                P.add(30, 0, 0), HollowsBook.Evidence.NPC, 1);
        mine(RED, 31);
        assertTrue(command("count").startsWith("No veins remembered yet"));
    }

    @Test void distanceLimitAndCommission() {
        settings.set(SINGLES, true);
        for (int i = 0; i < 60; i += 8) mine(RED, i);
        mine("minecraft:lime_stained_glass_pane", 4);
        var marks = shapes();
        assertEquals(5, marks.size());
        assertTrue((((Shape.Label) marks.getFirst()).argb() >>> 24) > (((Shape.Label) marks.getLast()).argb() >>> 24));
        settings.set(FILTER, "jade");
        settings.set(WALLS, true);
        assertTrue(((Shape.Label) shapes().getFirst()).throughWalls());
        settings.set(FILTER, "commission");
        assertTrue(shapes().isEmpty());
        var lines = List.of("               Info", "Area: Crystal Hollows", "Commissions:", " Jade Gemstone Collector: 40%",
                " Ruby Gemstone Collector: DONE");
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, lines.stream().map(GameText::of).toList()));
        assertEquals(1, shapes().size());
        assertEquals("Jade ?", ((Shape.Label) shapes().getFirst()).text());
    }

    @Test void placesToLookAtUntilSeenEmptyOrMined() {
        Vec3 place = NaturalPlaces.bundled().near(new Vec3(660, 120, 670), 40, 1, p -> true).getFirst();
        feet = place.add(1.5, 0, .5);
        game.services().setVisibleBlocks(new VisibleBlocks() {
            @Override public boolean available() { return true; }
            @Override public Optional<PathHit> pathHit(List<Vec3> path) {
                return blocked ? Optional.of(new PathHit(0, P, P.add(-2, 0, 0))) : Optional.empty();
            }
        });
        area("mini1A", "Precursor Remnants");
        assertTrue(looks(place));
        assertTrue(shapes().size() <= 5);
        for (Shape s : shapes()) {
            var box = (Shape.Outline) s;
            assertFalse(box.throughWalls());
            assertTrue(box.argb() >>> 24 <= 150, "faint");
        }
        settings.set(FILTER, "commission");
        assertTrue(shapes().isEmpty(), "no gem wanted");
        settings.set(FILTER, "ruby");
        area("mini1A", "Crystal Nucleus");
        assertTrue(shapes().isEmpty());
        area("mini1A", "Precursor Remnants");
        settings.set(PLACES, false);
        assertTrue(shapes().isEmpty());
        settings.set(PLACES, true);
        settings.set(MAX, 1L);
        blocked = true;
        read(place, "minecraft:air");
        assertTrue(looks(place), "a wall in between says nothing");
        read(place, "minecraft:light_blue_stained_glass");
        blocked = false;
        assertTrue(looks(place));
        read(place, "minecraft:air");
        assertFalse(looks(place));
        enter("mini2A");
        area("mini2A", "Precursor Remnants");
        assertTrue(looks(place), "another lobby");
        enter("mini1A");
        area("mini1A", "Precursor Remnants");
        assertFalse(looks(place), "still remembered after the warps");
        enter("mini2A");
        area("mini2A", "Precursor Remnants");
        game.kernel().events().post(new BlockBroken(RED, place.add(1, 0, 0), 1));
        assertFalse(looks(place), "the own vein stands for it");
        assertEquals("1 vein remembered, 0 mined in more than one lobby", command("count"));
    }

    private boolean looks(Vec3 place) {
        return shapes().stream().anyMatch(s -> s instanceof Shape.Outline o && o.box().min().distanceTo(place) < .2);
    }

    private void read(Vec3 place, String block) {
        shapes();
        var box = new BlockArea(place.add(-1, -1, -1), 3, 3, 3, new ArrayList<>(Collections.nCopies(27, block)));
        game.accept(new Facts.Entities(name, (int) feet.x(), 100, (int) feet.z(), List.of(AreaFact.encode(box))));
    }

    @Test void onlyClearSightAndCompleteReadHideInThisLobby() {
        game.services().setVisibleBlocks(new VisibleBlocks() {
            @Override public boolean available() { return true; }
            @Override public Optional<PathHit> pathHit(List<Vec3> path) {
                return blocked ? Optional.of(new PathHit(0, P, P.add(-2, 0, 0))) : Optional.empty();
            }
        });
        mine(RED, 0);
        settings.set(SINGLES, true);
        assertEquals(1, shapes().size());
        var ids = new ArrayList<>(Collections.nCopies(27, "minecraft:air"));
        ids.set(14, RED + "_pane");
        Vec3 min = P.add(-1, -1, -1);
        game.accept(new Facts.Entities(name, 297, 100, 300, List.of(AreaFact.encode(new BlockArea(min, 3, 3, 3, ids)))));
        assertEquals(1, shapes().size());
        blocked = true;
        ids.set(14, "minecraft:air");
        var box = new BlockArea(min, 3, 3, 3, ids);
        game.accept(new Facts.Entities(name, 297, 100, 300, List.of(AreaFact.encode(box))));
        assertEquals(1, shapes().size());
        blocked = false;
        assertTrue(shapes().isEmpty());
        enter("mini2A");
        assertEquals(1, shapes().size());
        enter("mini1A");
        assertTrue(shapes().isEmpty());
        assertEquals("1 vein remembered, 0 mined in more than one lobby", command("count"));
    }
}
