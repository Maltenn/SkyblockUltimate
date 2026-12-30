package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.item.ItemGained;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.world.AreaFact;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class RoomMarksTest {
    private static final String PROFILE = "691d6a3b-23ea-4541-80b5-771facc73b16";
    private static final Vec3 P = new Vec3(-183, 70, -184);
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private final List<Map<String, Object>> learned = new ArrayList<>(), taken = new ArrayList<>();
    private long now = 1000000;
    private Vec3 feet = P.add(.4, 0, .7);
    private String clipboard = "";
    private int watches;
    private final List<io.github.maltenn.skyblockultimate.core.command.ModCommandRegistry.Offer> offers = new ArrayList<>();
    private Vec3 target, aimed;
    private boolean sneaking;
    private EditList opened;
    private Runnable keyRoom;
    private java.util.function.Consumer<String> otherRoom;

    private static BlockArea column(int cell) { return column(cell, "minecraft:dirt"); }

    private static BlockArea column(int cell, String block) {
        var ids = new ArrayList<>(Collections.nCopies(129, "minecraft:air"));
        ids.set(78, block);
        return new BlockArea(RoomGrid.centre(cell, 12), 1, 129, 1, ids);
    }

    @BeforeEach void setup(@TempDir Path folder) {
        var catalog = new HashMap<>(Map.of(RoomCore.read(column(0).ids().reversed()).orElseThrow().hash(),
                new RoomCatalog.Room("Andesite", "normal", "1x1", 2, 0)));
        keyRoom = () -> catalog.replaceAll((_, _) -> new RoomCatalog.Room("Redstone Crypt", "normal", "1x1", 3, 0));
        otherRoom = name -> catalog.replaceAll((_, _) -> new RoomCatalog.Room(name, "normal", "1x1", 4, 0));
        var module = new GeneratedModule().modules().getFirst();
        var features = module.features().stream().filter(f -> f.id().equals(Id.of("dungeons.rooms"))
                || f.id().equals(Id.of("dungeons.rare_room")) || f.id().equals(Id.of("dungeons.room_marks"))).toList();
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new ModuleDescriptor(module.id(), Set.of(), features));
        // Everything the marks can say. What the player gets by default is in the platform's MarksTest.
        game.kernel().settings().set(RoomMarks.MARK, "name");
        values = game.kernel().services().get(Values.class);
        RoomReading.CATALOGS.put(values, catalog);
        settings = game.kernel().services().get(Settings.class);
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.of(feet); }
            public Optional<TargetBlock> target() {
                return Optional.ofNullable(target).map(p -> new TargetBlock("minecraft:stone", p));
            }
            public boolean sneaking() { return sneaking; }
            public boolean aimAvailable() { return true; }
            public Optional<Vec3> aim(double reach) { return Optional.ofNullable(aimed); }
            public Optional<Look> look() { return Optional.of(new Look(-90, 0)); }
        });
        game.services().setSounds(new Sounds() {
            public boolean available() { return true; }
            public Subscription watch(Set<String> ids) {
                watches++;
                return () -> watches--;
            }
        });
        game.services().modCommands().installClipboard(() -> clipboard, s -> clipboard = s);
        game.services().installListEditor(list -> {
            opened = list;
            return true;
        });
        game.services().triggers().listen(Id.of("dungeons.room_secret_learned"), learned::add);
        game.services().triggers().listen(Id.of("dungeons.room_secret_taken"), taken::add);
        settings.set(RoomMarks.ROUTE, false);
        settings.set(RoomMarks.BUILT_IN, false);
        join("1A", 100);
    }

    @AfterEach void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
        assertTrue(game.alerts().isEmpty());
    }

    private void join(String server, int seconds) {
        game.warp("mini" + server, "dungeon", "Apple", PROFILE);
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/22/26 m" + server),
                GameText.of(" \u23e3 The Catacombs (F7)"),
                GameText.of("Time Elapsed: " + seconds / 60 + "m " + seconds % 60 + "s"))));
        now += 2100;
        game.ticks(10);
    }

    private void read(int cell, BlockArea... areas) {
        var p = RoomGrid.centre(cell, 70);
        game.accept(new Facts.Entities("Me", p.x(), p.y(), p.z(), Arrays.stream(areas).map(AreaFact::encode).toList()));
        game.ticks(5);
    }

    private void visit(int cell) {
        read(cell);
        read(cell);
        read(cell, column(cell));
        read(cell, column(cell));
        assertTrue(values.get(DungeonRooms.INFO).isPresent());
    }

    private void rotate(int cell, int degrees) {
        int angle = 0;
        for (var corner : RoomFrame.corners(Set.of(cell), 90)) {
            if (angle > degrees) break;
            read(cell, new BlockArea(corner, 1, 1, 1, List.of(angle == degrees ? "minecraft:blue_terracotta" : "minecraft:air")));
            game.ticks(5);
            angle += 90;
        }
        assertEquals(degrees, values.get(DungeonRooms.INFO).orElseThrow().frame().degrees());
    }

    private void click(String kind, Vec3 p) {
        game.kernel().events().post(new BlockUsed("minecraft:" + kind, p, now));
    }

    private void chest(Vec3 p) {
        click("chest", p);
        now += 400;
        game.ticks(10);
    }

    private String command(String input) {
        return game.services().modCommands().run("room " + input).text();
    }

    private List<Shape> shapes() { return game.services().worldShapes().shapes(); }

    @Test void lateFrameRejoinAndNewRotation() {
        assertEquals("This room is not known yet. Walk further into it", command("add"));
        visit(0);
        assertEquals("Walk further into the room first", command("add"));
        chest(P);
        assertTrue(learned.isEmpty());
        rotate(0, 90);
        assertEquals(List.of(Map.of("room", "Andesite", "kind", "chest", "known", 1L)), learned);
        assertTrue(shapes().isEmpty());
        String saved = settings.get(RoomMarks.SAVED);
        game.warp("mini9A", "dungeon_hub", "Apple", PROFILE);
        game.ticks(20);
        assertEquals(0, watches);
        now += 60000;
        join("1A", 163);
        visit(0);
        rotate(0, 90);
        assertTrue(shapes().isEmpty());
        assertEquals(0L, values.get(RoomMarks.LEFT).orElseThrow());
        chest(P);
        assertEquals(saved, settings.get(RoomMarks.SAVED));
        join("2B", 5);
        visit(0);
        rotate(0, 270);
        assertEquals(saved, settings.get(RoomMarks.SAVED));
        assertEquals(1, learned.size());
        assertTrue(taken.isEmpty());
        assertEquals(2, shapes().size());
        Vec3 rotated = new Vec3(-187, 70, -186);
        assertEquals(rotated, ((Shape.Outline) shapes().getFirst()).box().min());
        chest(rotated);
        assertTrue(shapes().isEmpty());
        assertEquals(List.of(Map.of("room", "Andesite", "kind", "chest", "left", 0L)), taken);
    }

    @Test void rejectedClicksAndRoomChange() {
        visit(0);
        for (var reply : List.of(PersonalSecrets.SEARCHED.examples().getFirst(), "This chest is locked!",
                "That chest is locked!")) {
            click("chest", P);
            game.accept(DungeonsTest.chat(reply));
            now += 400;
            game.ticks(4);
        }
        click("lever", P);
        game.accept(DungeonsTest.chat("This lever has already been used."));
        click("player_head", P.add(32, 0, 0));
        rotate(0, 0);
        assertTrue(learned.isEmpty());
        visit(1);
        chest(P.add(32, 0, 0));
        read(0);
        game.ticks(10);
        assertTrue(learned.isEmpty());
        assertEquals("", settings.get(RoomMarks.SAVED));
    }

    private void locked() {
        click("chest", P);
        game.accept(DungeonsTest.chat("That chest is locked!"));
        now += 400;
        game.ticks(4);
    }

    @Test void lockedChestKeepsARedMarkUntilALeverOpensSomething() {
        visit(0);
        game.accept(DungeonsTest.chat("That chest is locked!"));
        assertEquals(List.of(), shapes(), "no chest was clicked");
        locked();
        assertEquals(2, shapes().size(), "also before the rotation is known");
        assertEquals(P.add(-.02, -.02, -.02), ((Shape.Outline) shapes().getFirst()).box().min());
        assertEquals("Locked", ((Shape.Label) shapes().getLast()).text());
        assertTrue(learned.isEmpty());
        settings.set(RoomMarks.LOCKED, false);
        assertEquals(List.of(), shapes());
        settings.set(RoomMarks.LOCKED, true);
        assertEquals(2, shapes().size());
        // Another room, and back.
        read(14);
        read(14);
        read(14, column(14, "minecraft:stone"));
        read(14, column(14, "minecraft:stone"));
        assertTrue(values.get(DungeonRooms.INFO).isEmpty());
        assertEquals(List.of(), shapes());
        visit(0);
        assertEquals(2, shapes().size());
        click("lever", P.add(3, 0, 0));
        game.accept(DungeonsTest.chat("You hear the sound of something opening..."));
        assertEquals(List.of(), shapes());
        // A teammate pulled the lever: the chest itself tells.
        locked();
        assertEquals(2, shapes().size());
        chest(P);
        assertEquals(List.of(), shapes());
        // The next run knows nothing of it.
        locked();
        join("2B", 5);
        visit(0);
        assertEquals(List.of(), shapes());
    }

    @Test void openingLineAndLoot() {
        visit(0);
        rotate(0, 0);
        click("lever", P.add(0, 1, 0));
        assertTrue(learned.isEmpty());
        game.accept(DungeonsTest.chat("You hear the sound of something opening..."));
        assertEquals("lever", learned.getFirst().get("kind"));
        click("chest", P);
        for (int i = 0; i < 2; i++) game.kernel().events().post(new ItemGained("SPIRIT_LEAP", "", "Spirit Leap", 1));
        assertEquals(2, learned.size());
        assertEquals("chest", learned.getLast().get("kind"));
    }

    @Test void greenBossAndExternalChange() {
        visit(0);
        rotate(0, 0);
        settings.set(RoomMarks.SAVED, "Andesite|chest|15|-20|15|1|learned|");
        assertEquals(2, shapes().size());
        assertEquals("Mark added", command("add test"));
        assertEquals("Mark renamed", command("add Mine"));
        assertEquals(4, shapes().size());
        try (var state = values.publish(DungeonMap.ROOM_STATE)) {
            state.set("green");
            assertEquals(2, shapes().size());
            assertEquals(0L, values.get(RoomMarks.LEFT).orElseThrow());
            assertTrue(command("copy").contains("Learned secrets are not included"));
        }
        game.accept(DungeonsTest.chat(SplitCues.ENTRY.examples().getFirst()));
        assertTrue(shapes().isEmpty());
        assertEquals(0, watches);
        assertTrue(values.get(RoomMarks.KNOWN).isEmpty());
    }

    @Test void previewCancelReplaceExpireConfirmAndUndo() {
        visit(0);
        rotate(0, 0);
        target = P.add(4, 0, 0);
        assertEquals("Mark added", command("add Corner"));
        command("copy all");
        String code = clipboard;
        assertTrue(command("import").contains("1 you have"));
        assertEquals("Removed Corner", command("remove"));
        assertTrue(command("import").contains("0 you have"));
        assertEquals("Import canceled", command("import cancel"));
        assertEquals("Nothing to import. Copy the marks, then type /sbu room import", command("import confirm"));
        command("import");
        now += 60000;
        assertEquals("Nothing to import. Copy the marks, then type /sbu room import", command("import confirm"));
        command("import");
        clipboard = "broken";
        assertEquals("Not a room mark code", command("import"));
        assertEquals("Nothing to import. Copy the marks, then type /sbu room import", command("import confirm"));
        clipboard = code;
        command("import");
        clipboard = "";
        assertEquals("", settings.get(RoomMarks.SAVED));
        assertEquals("Imported 1 marks", command("import confirm"));
        assertEquals(1L, values.get(RoomMarks.MARKS).orElseThrow());
        assertTrue(command("clear imported all").startsWith("Repeat"));
        now += 11000;
        assertTrue(command("clear imported all").startsWith("Repeat"));
        assertEquals("Removed 1 mark", command("clear imported all"));
        assertTrue(learned.isEmpty() && taken.isEmpty());
    }

    /** The lines with a button since the last call. */
    private List<String> offers() {
        var said = offers.stream().map(o -> o.line() + " [" + o.button() + "] " + o.command()).toList();
        offers.clear();
        return said;
    }

    @Test void aPackFromOdinIsShownFirstPlacedInTheRoomAndTakenBack() throws java.io.IOException {
        game.services().modCommands().installOffers(offers::add);
        clipboard = "https://example.invalid/pack";
        assertEquals("Open the link yourself and copy the text behind it", command("import"));
        clipboard = OdinPackTest.zipped("{\"Andesite\":[" + OdinPackTest.waypoint(4, 70, 5, ",\"title\":\"Here\"") + ","
                + OdinPackTest.waypoint(6, 70, 7, ",\"type\":\"ETHERWARP\"") + "," + OdinPackTest.waypoint(8, 70, 7, ",\"type\":\"STONK\"")
                + "],\"Nowhere\":[" + OdinPackTest.waypoint(4, 70, 5, "") + "]}");
        assertEquals("", command("import"));
        assertEquals(List.of("Odin pack: 3 marks in 1 rooms, 1 warp spots and 0 secrets among them. 1 of an unknown kind come as notes (STONK), "
                + "1 in unknown rooms are left out (Nowhere) [Add them] /sbu room import confirm"), offers());
        assertEquals("", settings.get(RoomMarks.SAVED), "nothing before the player says so");
        assertEquals("", command("import confirm"));
        assertEquals(List.of("Imported 3 marks as the pack Odin [Undo] /sbu room import undo"), offers());
        assertEquals("These marks can be copied once you have been in their rooms", command("copy all"));
        // The way into a dungeon is a warp.
        join("2B", 100);
        visit(0);
        rotate(0, 90);
        var frame = values.get(DungeonRooms.INFO).orElseThrow().frame();
        assertEquals(3L, values.get(RoomMarks.MARKS).orElseThrow());
        assertTrue(settings.get(RoomMarks.SAVED).contains("Andesite|mark|4|" + (70 - frame.top()) + "|5|0|pack|Here|Odin|"));
        feet = new Vec3(frame.x() - 5, 70, frame.z() + 4);
        game.ticks(10);
        var here = shapes().stream().filter(s -> s instanceof Shape.Label l && l.text().equals("Here")).map(Shape.Label.class::cast).findFirst().orElseThrow();
        assertEquals(new Vec3(frame.x() - 5 + .5, 71.25, frame.z() + 4 + .5), here.position());
        assertEquals("Odin pack: nothing new. 3 you have, 1 of an unknown kind come as notes (STONK), 1 in unknown rooms are left out (Nowhere)",
                command("import"));
        assertTrue(command("copy all").startsWith("Copied 3 marks"));
        assertEquals("Import undone, 3 marks removed", command("import undo"));
        assertEquals("No import to undo", command("import undo"));
        assertEquals(0L, values.get(RoomMarks.MARKS).orElseThrow());
    }

    private void walk(double x, double z) {
        Vec3 to = P.add(x, 0, z);
        for (int i = 0; i < 40 && feet.distanceTo(to) > .5; i++) {
            double left = Math.max(1, feet.distanceTo(to));
            feet = feet.add((to.x() - feet.x()) / left, 0, (to.z() - feet.z()) / left);
            now += 100;
            game.ticks(2);
        }
    }

    private long lines() { return shapes().stream().filter(Shape.Line.class::isInstance).count(); }

    /** The name of the secret that only a direction leads to: that line begins a block above the feet. */
    private Shape.Label lead() {
        var ends = shapes().stream().filter(s -> s instanceof Shape.Line l && l.from().distanceTo(feet.add(0, 1, 0)) < .1)
                .map(s -> ((Shape.Line) s).to().add(0, 1.1, 0)).toList();
        return shapes().stream().filter(s -> s instanceof Shape.Label l && ends.contains(l.position())).map(Shape.Label.class::cast)
                .findFirst().orElse(null);
    }

    @Test void secretsFromTheFirstVisitUntilTheyAreTaken() {
        settings.set(RoomMarks.ROUTE, true);
        settings.set(RoomMarks.BUILT_IN, true);
        visit(0);
        assertNull(lead());
        rotate(0, 0);
        assertEquals(2L, values.get(RoomMarks.LEFT).orElseThrow());
        assertEquals(0L, values.get(RoomMarks.KNOWN).orElseThrow(), "not the player's own finds");
        // Andesite has a Wither Essence at 6 69 22 and an item at 1 69 28.
        assertEquals("Essence", lead().text());
        assertEquals(new Vec3(-193.5, 70.6, -177.5), lead().position());
        feet = new Vec3(-193.5, 69, -178.5);
        click("player_head", new Vec3(-194, 69, -178));
        now += 400;
        game.ticks(10);
        assertEquals("Item", lead().text());
        feet = new Vec3(-198.5, 69, -171.5);
        game.kernel().events().post(new ItemGained("SPIRIT_LEAP", "", "Spirit Leap", 1));
        now += 400;
        game.ticks(10);
        assertNull(lead());
        assertTrue(shapes().isEmpty());
        assertEquals(0L, values.get(RoomMarks.LEFT).orElseThrow());
        assertEquals("", settings.get(RoomMarks.SAVED).replaceAll("Andesite\\|(item|essence)\\|[^;]*;?", ""), "only finds are saved");
        settings.set(RoomMarks.BUILT_IN, false);
        join("2B", 5);
        feet = P;
        visit(0);
        rotate(0, 0);
        assertTrue(shapes().stream().anyMatch(Shape.Line.class::isInstance), "the way walked before leads now");
    }

    @Test void everyBuiltInPlaceIsInsideARoomWeKnow() {
        var rooms = new HashMap<String, RoomCatalog.Room>();
        RoomCatalog.CORES.values().forEach(r -> rooms.put(r.name(), r));
        RoomSecrets.ROOMS.forEach((name, places) -> {
            var room = rooms.get(name);
            assertNotNull(room, name);
            assertTrue(places.size() <= 24, name);
            for (var p : places) {
                assertTrue(RoomMark.KINDS.contains(p.kind()) || RoomMark.extra(p.kind()), name);
                assertTrue(p.x() >= 0 && p.z() >= 0 && p.x() < 128 && p.z() < 64, name + p);
            }
            assertEquals(places.size(), Set.copyOf(places).size(), name);
            var marks = RoomSecrets.open(name, new RoomFrame(0, 160, 0, 0), List.of());
            assertEquals(places.size(), marks.size(), name);
            // The list has one more for Golden Oasis than the game counts.
            assertEquals(room.secrets() + (name.equals("Golden Oasis") ? 2 : 0), marks.stream().filter(RoomMark::counts).count(), name);
            for (var key : marks) if (key.kind().equals(RoomMark.KEY)) for (var m : marks)
                assertFalse(m.kind().equals("essence") && m.position().distanceTo(key.position()) <= 3, name);
        });
        for (var room : rooms.values()) assertEquals(room.secrets() > 0, RoomSecrets.ROOMS.getOrDefault(room.name(), List.of()).stream()
                .anyMatch(p -> !p.kind().equals("lever")), room.name());
        assertEquals(122, RoomSecrets.ROOMS.size());
    }

    private void bar(String text) {
        game.accept(new Facts.Chat(GameText.of(text), true));
        game.ticks(2);
    }

    @Test void theActionBarEndsTheRoundWhenTheTeamFoundAll() {
        settings.set(RoomMarks.BUILT_IN, true);
        settings.set(RoomMarks.ROUTE, true);
        visit(0);
        rotate(0, 0);
        bar("2484/2484❤     2/2 Secrets");
        assertEquals(2L, values.get(RoomMarks.LEFT).orElseThrow(), "may still be the last room's");
        now += 2000;
        bar("2484/2484❤     5/5 Secrets");
        assertEquals(2L, values.get(RoomMarks.LEFT).orElseThrow(), "of another room");
        bar("2484/2484❤     1/2 Secrets");
        assertEquals(1L, values.get(RoomMarks.LEFT).orElseThrow());
        assertNotNull(lead());
        bar("2484/2484❤     2/2 Secrets");
        assertEquals(0L, values.get(RoomMarks.LEFT).orElseThrow());
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(RoomMarks.PLACES).isEmpty());
        game.warp("mini9A", "dungeon_hub", "Apple", PROFILE);
        game.ticks(20);
        now += 5000;
        join("1A", 110);
        visit(0);
        rotate(0, 0);
        assertTrue(shapes().isEmpty(), "still so after a rejoin");
        join("2B", 5);
        visit(0);
        rotate(0, 0);
        assertEquals(2L, values.get(RoomMarks.LEFT).orElseThrow());
    }

    @Test void oneFindTakesOnePlace() {
        var frame = new RoomFrame(0, 100, 0, 0);
        var doors = RoomSecrets.open("Doors", frame, List.of());
        var levers = doors.stream().filter(m -> m.kind().equals("lever")).toList();
        for (var lever : levers) {
            var left = RoomSecrets.open("Doors", frame, List.of(lever));
            assertEquals(doors.size() - 1, left.size());
            assertFalse(left.contains(lever));
        }
    }

    @Test void aRedstoneKeyIsNoEssence() {
        keyRoom.run();
        settings.set(RoomMarks.BUILT_IN, true);
        visit(0);
        rotate(0, 0);
        var frame = values.get(DungeonRooms.INFO).orElseThrow().frame();
        assertEquals(3L, values.get(RoomMarks.LEFT).orElseThrow());
        Vec3 hole = frame.toWorld(new Vec3(26, 72 - 90, 6)), key = frame.toWorld(new Vec3(4, 71 - 90, 4));
        click("redstone_block", hole);
        assertEquals(3L, values.get(RoomMarks.LEFT).orElseThrow(), "without the key");
        click("player_head", key);
        now += 400;
        game.ticks(10);
        assertTrue(learned.isEmpty());
        assertEquals("", settings.get(RoomMarks.SAVED));
        click("redstone_block", hole);
        assertEquals(2L, values.get(RoomMarks.LEFT).orElseThrow());
    }

    @Test void aChestSomeoneElseSearchedIsDone() {
        keyRoom.run();
        settings.set(RoomMarks.BUILT_IN, true);
        settings.set(RoomMarks.ROUTE, true);
        visit(0);
        rotate(0, 0);
        var frame = values.get(DungeonRooms.INFO).orElseThrow().frame();
        // Redstone Crypt has chests at 9 69 3 and 29 70 15.
        Vec3 chest = frame.toWorld(new Vec3(9, 69 - 90, 3));
        feet = chest.add(1.5, 0, .5);
        game.ticks(4);
        assertEquals(chest.add(.5, 1.6, .5), lead().position());
        assertEquals(3L, values.get(RoomMarks.LEFT).orElseThrow());
        click("chest", chest);
        game.accept(DungeonsTest.chat(PersonalSecrets.SEARCHED.examples().getFirst()));
        game.ticks(4);
        assertEquals(2L, values.get(RoomMarks.LEFT).orElseThrow());
        assertNotEquals(chest.add(.5, 1.6, .5), lead().position(), "the line leads on at once");
        assertFalse(values.get(RoomMarks.PLACES).orElseThrow().open().containsKey(chest));
        now += 2000;
        game.ticks(10);
        assertTrue(learned.isEmpty() && taken.isEmpty(), "not the player's find");
        assertEquals("", settings.get(RoomMarks.SAVED));
        // A chest that says so long after the click is another one.
        Vec3 other = frame.toWorld(new Vec3(29, 70 - 90, 15));
        click("chest", other);
        now += 400;
        game.ticks(10);
        assertEquals(1L, values.get(RoomMarks.LEFT).orElseThrow(), "their own find still counts");
    }

    @Test void theWayOfOneRunLeadsOnTheNextInAnyRotation() {
        settings.set(RoomMarks.ROUTE, true);
        visit(0);
        rotate(0, 0);
        walk(8, .5);
        chest(P.add(9, 0, 0));
        walk(8, 9);
        chest(P.add(8, 0, 10));
        assertTrue(shapes().isEmpty(), "all taken");
        assertEquals(2L, values.get(RoomMarks.ON_ROUTE).orElseThrow());
        assertTrue(command("route").startsWith("Andesite: your route, 2 secrets"));
        String own = settings.get(RoomMarks.ROUTES);

        feet = P.add(.4, 0, .7);
        join("2B", 5);
        visit(0);
        rotate(0, 90);
        assertTrue(lines() > 0);
        assertEquals(1, shapes().stream().filter(s -> s instanceof Shape.Label l && l.text().equals("1/2 Chest")).count());
        assertEquals(0, shapes().stream().filter(s -> s instanceof Shape.Label l && l.text().equals("Chest")).count() - 1,
                "the first secret is marked once, the second keeps its own mark");
        try (var role = values.publish(SpeedrunRoles.LINE_SHOWN)) {
            role.set(true);
            game.ticks(2);
            assertEquals(0, lines(), "the way to another room goes first");
        }
        game.ticks(2);
        assertTrue(lines() > 0);
        assertEquals("Copied 1 routes", command("route copy"));
        assertTrue(command("route remove all").startsWith("Repeat"));
        assertEquals("Removed 1 routes", command("route remove all"));
        assertEquals(1, lines(), "only the direction is left");
        assertTrue(command("route").startsWith("No route for Andesite"));
        assertTrue(command("route import").startsWith("1 routes, 0 replace yours"));
        assertEquals("", settings.get(RoomMarks.ROUTES), "only shown until confirmed");
        assertEquals("Imported 1 routes", command("route import confirm"));
        assertEquals(own.replace("|own|", "|imported|"), settings.get(RoomMarks.ROUTES));
        assertTrue(lines() > 0);
        clipboard = "SBU-RT1:zzz";
        assertTrue(command("route import").startsWith("Damaged"));
        settings.set(RoomMarks.ROUTE, false);
        assertEquals(0, lines());
    }

    private RoomBlocks blocks(int cell) {
        var blocks = new RoomBlocks(Set.of(cell), 90);
        blocks.reader = game.services().ground();
        blocks.reader.setSource(blocks);
        return blocks;
    }

    private void think(int ticks) {
        for (int i = 0; i < ticks; i++) {
            game.services().ground().tick();
            game.ticks(1);
        }
    }

    private Shape.Label numbered() {
        return shapes().stream().filter(s -> s instanceof Shape.Label l && l.text().contains("/")).map(Shape.Label.class::cast)
                .findFirst().orElse(null);
    }

    @Test void theFirstVisitAlreadyGoesAroundWalls() {
        // Andesite has a Wither Essence at 6 69 22 and an item at 1 69 28.
        var blocks = blocks(0).fill(1, 70, 18, 24, 89, 18, RoomBlocks.WALL);
        settings.set(RoomMarks.ROUTE, true);
        settings.set(RoomMarks.BUILT_IN, true);
        feet = RoomBlocks.at(5.5, 70, 5.5);
        visit(0);
        rotate(0, 0);
        assertEquals("Essence", lead().text(), "only the direction at first");
        think(100);
        assertNull(lead());
        assertEquals("1/2 Essence", numbered().text());
        assertTrue(lines() > 10, "dashes");
        for (var shape : shapes()) if (shape instanceof Shape.Line l) assertFalse(l.throughWalls());
        // A line to another room goes first, and the way is there again at once.
        try (var role = values.publish(SpeedrunRoles.LINE_SHOWN)) {
            role.set(true);
            think(2);
            assertEquals(0, lines());
        }
        think(2);
        assertTrue(lines() > 10);
        blocks.fill(5, 70, 18, 6, 72, 18, 0);
        think(60);
        assertTrue(lines() < 10, "the shorter way through the new hole");
        settings.set(RoomMarks.ROUTE, false);
        assertFalse(blocks.reader.reading());
    }

    @Test void aSecretATeammateTookIsNotWaitedFor() {
        blocks(0);
        settings.set(RoomMarks.ROUTE, true);
        settings.set(RoomMarks.BUILT_IN, true);
        feet = RoomBlocks.at(6.5, 70, 20.5);
        visit(0);
        rotate(0, 0);
        think(60);
        assertEquals("1/2 Essence", numbered().text());
        now += 2000;
        bar("2484/2484❤     0/2 Secrets");
        think(260);
        assertEquals("1/2 Essence", numbered().text(), "nobody found one: a fight beside it is no reason to go on");
        bar("2484/2484❤     1/2 Secrets");
        think(20);
        assertEquals("1/2 Essence", numbered().text());
        think(80);
        assertEquals("1/2 Item", numbered().text(), "nothing to take here");
        assertEquals(1L, values.get(RoomMarks.LEFT).orElseThrow(), "as many as the action bar leaves");
        assertTrue(shapes().stream().anyMatch(s -> s instanceof Shape.Label l && l.text().equals("Essence")), "its mark stays");
        game.warp("mini9A", "dungeon_hub", "Apple", PROFILE);
        now += 5000;
        join("1A", 130);
        visit(0);
        rotate(0, 0);
        think(60);
        assertEquals("1/2 Item", numbered().text(), "nor after a rejoin");
    }

    @Test void theWaitAlsoRunsWhereTheWayEnds() {
        blocks(0);
        settings.set(RoomMarks.ROUTE, true);
        settings.set(RoomMarks.BUILT_IN, true);
        // Four blocks from the Wither Essence at 6 69 22: in reach of a hand, and there the line stops.
        feet = RoomBlocks.at(6.5, 70, 18.8);
        visit(0);
        rotate(0, 0);
        think(60);
        assertEquals("1/2 Essence", numbered().text());
        now += 2000;
        bar("2484/2484❤     1/2 Secrets");
        think(100);
        assertEquals("1/2 Item", numbered().text(), "a teammate took it, and nothing is left to click");
    }

    @Test void withoutTheActionBarTheWaitIsLonger() {
        blocks(0);
        settings.set(RoomMarks.ROUTE, true);
        settings.set(RoomMarks.BUILT_IN, true);
        feet = RoomBlocks.at(6.5, 70, 20.5);
        visit(0);
        rotate(0, 0);
        think(150);
        assertEquals("1/2 Essence", numbered().text());
        think(100);
        assertEquals("1/2 Item", numbered().text());
    }

    @Test void aRoomWithNothingToLeadToIsNotRead() {
        var blocks = blocks(0);
        settings.set(RoomMarks.ROUTE, true);
        visit(0);
        rotate(0, 0);
        think(20);
        assertFalse(blocks.reader.reading(), "no secret known here");
        settings.set(RoomMarks.BUILT_IN, true);
        think(4);
        assertTrue(blocks.reader.reading());
        now += 2000;
        bar("2484/2484❤     2/2 Secrets");
        think(4);
        assertFalse(blocks.reader.reading(), "all found");
    }

    @Test void theirOwnWarpIsKeptAndNamedOnTheNextVisit() {
        settings.set(RoomMarks.ROUTE, true);
        visit(0);
        rotate(0, 0);
        walk(8, .5);
        // As the game reports a right-click: the item, the eyes, the look, the time and the sneak key.
        game.kernel().events().post(new ItemUsed(item("ASPECT_OF_THE_VOID", Map.of("ethermerge", 1)), feet.add(0, 1.62, 0), new Vec3(0, 0, 1), now, true));
        feet = P.add(-12, 0, 10);
        now += 100;
        game.ticks(2);
        walk(-12, 12);
        chest(P.add(-12, 0, 13));
        var steps = RoomRoute.read(settings.get(RoomMarks.ROUTES)).steps();
        assertEquals(1, steps.stream().filter(s -> s.kind().equals(RoomRoute.WARP)).count(), steps.toString());
        // A lag jump without an item is no way to follow.
        feet = P.add(-9, 0, -9);
        game.ticks(2);
        walk(-9, -4);
        chest(P.add(-9, 0, -3));
        var gap = RoomRoute.read(settings.get(RoomMarks.ROUTES).split(";")[1]);
        assertNull(gap.from(), "not from the last secret, which lies across the jump");
        assertEquals(8, gap.steps().getFirst().x(), "but from where the jump ended");

        feet = P.add(7, 0, .5);
        join("2B", 5);
        visit(0);
        rotate(0, 0);
        assertEquals(1, shapes().stream().filter(s -> s instanceof Shape.Label l && l.text().equals("Etherwarp")).count());
    }

    @Test void deathAndLeavingBreakTheWay() {
        visit(0);
        rotate(0, 0);
        walk(8, .5);
        game.accept(DungeonsTest.chat(" \u2620 You were killed by Zombie Grunt and became a ghost."));
        walk(8, 9);
        chest(P.add(8, 0, 10));
        assertEquals("", settings.get(RoomMarks.ROUTES), "flown there");
        game.accept(DungeonsTest.chat(" \u2620 Player1 was killed by Crypt Lurker and became a ghost."));
        walk(2, 9);
        chest(P.add(1, 0, 9));
        assertEquals(1L, values.get(RoomMarks.ON_ROUTE).orElseThrow());
        // Out, and in again by another door.
        feet = RoomBlocks.at(33.5, 70, 10.5);
        read(1);
        assertTrue(values.get(DungeonRooms.INFO).isEmpty());
        feet = RoomBlocks.at(28.5, 70, 27.5);
        read(0);
        walk(8, 8);
        chest(P.add(9, 0, 7));
        var legs = settings.get(RoomMarks.ROUTES).split(";");
        assertEquals(2, legs.length);
        assertNull(RoomRoute.read(legs[1]).from(), "nothing leads through the wall from the last secret");
        assertEquals(28, RoomRoute.read(legs[1]).steps().getFirst().x());
    }

    @Test void theWayIsKeptWhenTheRotationComesLate() {
        visit(0);
        walk(8, .5);
        chest(P.add(9, 0, 0));
        walk(8, 9);
        chest(P.add(8, 0, 10));
        assertEquals("", settings.get(RoomMarks.ROUTES));
        rotate(0, 90);
        assertEquals(2L, values.get(RoomMarks.ON_ROUTE).orElseThrow());
        assertEquals("chest", RoomRoute.read(settings.get(RoomMarks.ROUTES).split(";")[1]).from().kind());
    }

    @Test void theLineToADoorGoesFirst() {
        settings.set(RoomMarks.ROUTE, true);
        settings.set(RoomMarks.BUILT_IN, true);
        visit(0);
        rotate(0, 0);
        assertEquals(1, lines());
        try (var door = values.publish(DoorKeys.LINE_SHOWN)) {
            door.set(true);
            game.ticks(2);
            assertEquals(0, lines());
        }
        game.ticks(2);
        assertEquals(1, lines());
    }

    @Test void releasesWatchesAndWorksWithoutRooms() {
        visit(0);
        rotate(0, 0);
        assertEquals(1, watches);
        settings.set(RoomMarks.LEARN, false);
        settings.set(RoomMarks.HIDE_TAKEN, false);
        assertEquals(1, watches, "a locked chest is known by the click on it");
        settings.set(RoomMarks.LOCKED, false);
        assertEquals(0, watches);
        settings.set(RoomMarks.LEARN, true);
        assertEquals(1, watches);
        settings.set(Setting.toggle("dungeons.room_marks.enabled", true), false);
        game.kernel().features().refresh();
        game.ticks(10);
        assertEquals(0, watches);
        settings.set(Setting.toggle("dungeons.rooms.enabled", true), false);
        settings.set(Setting.toggle("dungeons.room_marks.enabled", true), true);
        game.kernel().features().refresh();
        join("2B", 100);
        chest(P);
        assertTrue(shapes().isEmpty());
        assertTrue(learned.isEmpty());
        assertEquals("This room is not known yet. Walk further into it", command("add"));
        settings.set(Setting.toggle("dungeons.room_marks.enabled", true), false);
        settings.set(Setting.toggle("dungeons.rare_room.enabled", true), false);
        game.kernel().features().refresh();
        game.ticks(10);
        assertFalse(game.session().mobs().wanted(), "nobody asks for rooms any more");
    }
    @Test void teamScoreStopsLearningAndDrawing() {
        visit(0);
        rotate(0, 0);
        command("add here");
        assertEquals(2, shapes().size());
        game.accept(DungeonsTest.chat(DungeonStats.TEAM_SCORE.examples().getFirst()));
        chest(P);
        assertTrue(shapes().isEmpty());
        assertTrue(learned.isEmpty());
        assertEquals(0, watches);
        assertTrue(values.get(RoomMarks.MARKS).isEmpty());
    }

    private static SkyblockItem item(String id, Map<String, Object> more) {
        return new SkyblockItem(id, Optional.empty(), id, List.of(), 1, Optional.empty(), "", false, Optional.empty(), 0, 0,
                false, Map.of(), Map.of(), List.of(), Optional.empty(), more);
    }

    @Test void lookAtTheCrosshairAndPacksSurviveAWarp() {
        visit(0);
        rotate(0, 0);
        target = P.add(4, 0, 0);
        assertEquals("No mark of yours nearby", command("set red"));
        assertEquals("New marks go to Route", command("pack use Route"));
        assertEquals("Mark added to Route", command("add Corner"));
        assertEquals("Changed Corner", command("set red box large"));
        var box = (Shape.Outline) shapes().getFirst();
        assertEquals(0xffff5555, box.argb());
        assertTrue(box.filled());
        assertEquals("Changed Corner", command("set #00ff00"));
        assertTrue(command("set shiny").startsWith("No look called \"shiny\""));
        assertEquals(0xff00ff00, ((Shape.Outline) shapes().getFirst()).argb());
        assertEquals("Route is off", command("pack off route"));
        assertTrue(shapes().isEmpty());
        assertEquals(0L, values.get(RoomMarks.MARKS).orElseThrow());
        join("2B", 5);
        visit(0);
        rotate(0, 0);
        assertTrue(shapes().isEmpty(), "still off");
        assertEquals("Route 1 (off). New marks go to Route", command("pack"));
        command("pack on Route");
        assertEquals(2, shapes().size());
        command("pack copy Route");
        assertTrue(command("import").startsWith("Route: 1 marks in 1 rooms, 1 you have"));
        assertEquals("Corner is in Boss now", command("pack move Boss"));
        assertEquals("No pack called Route", command("pack remove Route"));
        assertTrue(command("pack remove Boss").startsWith("Repeat"));
        assertEquals("Removed Boss with 1 marks", command("pack remove boss"));
        assertTrue(shapes().isEmpty());
    }

    @Test void warpSpotIsPlacedFromAfarAndGrowsWhileSneaking() {
        visit(0);
        rotate(0, 0);
        // The hit on the west face of the block at -175.
        aimed = P.add(8, .5, .5);
        assertEquals("Warp spot added", command("warp Ledge"));
        var idle = (Shape.Outline) shapes().getFirst();
        assertEquals(1, shapes().size());
        assertEquals(P.add(8.25, 1.01, .25), idle.box().min());
        var held = values.publish(SkyblockValues.HELD_ITEM);
        held.set(item("ASPECT_OF_THE_VOID", Map.of()));
        sneaking = true;
        game.ticks(4);
        assertEquals(1, shapes().size(), "this one cannot Etherwarp");
        held.set(item("ASPECT_OF_THE_VOID", Map.of("ethermerge", 1)));
        game.ticks(4);
        assertEquals(2, shapes().size());
        assertEquals(P.add(8, 0, 0), ((Shape.Outline) shapes().getFirst()).box().min());
        sneaking = false;
        game.ticks(4);
        assertEquals(idle, shapes().getFirst());
        held.set(item("ETHERWARP_CONDUIT", Map.of()));
        game.ticks(4);
        assertEquals(2, shapes().size(), "a conduit needs no sneaking");
        held.close();
    }

    @Test void placedSecretHidesWhenTakenEvenWithoutLearning() {
        visit(0);
        rotate(0, 0);
        settings.set(RoomMarks.LEARN, false);
        settings.set(RoomMarks.SECRETS, false);
        target = P;
        command("add Hidden chest");
        command("set chest");
        assertEquals(2, shapes().size());
        chest(P);
        assertTrue(shapes().isEmpty());
        assertTrue(learned.isEmpty());
    }

    @Test void refillFromSacksIsNotLearned() {
        visit(0);
        rotate(0, 0);
        game.accept(DungeonsTest.chat("Moved 16 Spirit Leap from your Sacks to your inventory."));
        game.kernel().events().post(new ItemGained("SPIRIT_LEAP", "", "Spirit Leap", 16));
        assertTrue(learned.isEmpty());
        now += 1000;
        game.kernel().events().post(new ItemGained("SPIRIT_LEAP", "", "Spirit Leap", 1));
        assertEquals(1, learned.size());
    }

    @Test void editorChangesTheBookUntilTheFeatureStops() {
        visit(0);
        rotate(0, 0);
        settings.set(RoomMarks.SAVED, "Andesite|chest|15|-20|15|2|learned|");
        command("add First");
        assertEquals("", command("edit"));
        assertEquals("Andesite", opened.title());
        var entries = opened.entries();
        assertEquals(List.of("Mine", "Found"), entries.stream().map(EditList.Entry::group).toList());
        assertEquals("Found 2 times", entries.getLast().detail());
        String id = entries.getFirst().id();
        for (var change : List.of(List.of("label", "Second"), List.of("kind", "lever"), List.of("shape", "flat"),
                List.of("size", "large"), List.of("color", "ff0000"), List.of("pack", "Route"))) opened.set(id, change.getFirst(), change.getLast());
        for (var wrong : List.of(List.of("shape", "cone"), List.of("color", "red?")))
            assertThrows(IllegalArgumentException.class, () -> opened.set(id, wrong.getFirst(), wrong.getLast()));
        assertTrue(settings.get(RoomMarks.SAVED).contains("|own|Second|Route|FF0000|flat|large"));
        opened.set(entries.getLast().id(), "label", "no");
        opened.show("Found", false);
        assertFalse(settings.get(RoomMarks.SECRETS));
        opened.show("Route", false);
        assertTrue(shapes().isEmpty());
        assertEquals("No room called Nowhere", command("edit Nowhere"));
        String saved = settings.get(RoomMarks.SAVED);
        join("2B", 5);
        opened.remove(id);
        opened.set(id, "label", "late");
        opened.show("Route", true);
        assertEquals(saved, settings.get(RoomMarks.SAVED), "an editor left open over a warp writes nothing");
    }

    private void say(String line) { game.accept(DungeonsTest.chat(line)); }

    private List<String> names() {
        return shapes().stream().filter(Shape.Label.class::isInstance).map(s -> ((Shape.Label) s).text()).toList();
    }

    @Test void bossMarksFollowPhaseClassAndRejoin() {
        visit(0);
        rotate(0, 0);
        command("add Room");
        say("[BOSS] Maxor: WELL! WELL! WELL! LOOK WHO'S HERE!");
        assertTrue(shapes().isEmpty(), "ships empty, and the room's marks are gone");
        feet = new Vec3(73.5, 221, 14.5);
        assertEquals("Mark added for Maxor", command("add Crystal"));
        assertEquals("Floor 7 boss: 1 marks, 1 for you now", command(""));
        assertEquals(new Vec3(73, 221, 14), ((Shape.Outline) shapes().getFirst()).box().min());
        assertTrue(shapes().stream().noneMatch(s -> s instanceof Shape.Outline o && o.throughWalls()
                || s instanceof Shape.Label l && l.throughWalls()));
        assertTrue(game.services().modCommands().suggest("room set ").contains("room set storm"));
        say(SplitCues.MAXOR.cue().examples().getFirst());
        assertTrue(shapes().isEmpty(), "gone with its phase");
        assertTrue(command("add Other").startsWith("A mark for Maxor is on this block"));
        assertEquals("No mark nearby", command("remove"));
        feet = feet.add(2, 0, 0);
        assertEquals("Mark added for Storm", command("add Stand"));
        try (var mine = values.publish(Teammates.MY_CLASS)) {
            mine.set("healer");
            command("set tank red");
            assertTrue(shapes().isEmpty(), "another class's job");
            mine.set("tank");
            assertEquals(List.of("Stand"), names());
            assertEquals(1L, values.get(RoomMarks.MARKS).orElseThrow());
        }
        game.warp("mini9A", "dungeon_hub", "Apple", PROFILE);
        game.ticks(20);
        assertTrue(shapes().isEmpty());
        now += 20000;
        join("1A", 122);
        assertEquals(List.of("Stand"), names(), "the same phase after a rejoin");
        command("edit");
        assertEquals("Floor 7 boss", opened.title());
        var entry = opened.entries().stream().filter(e -> e.name().equals("Crystal")).findFirst().orElseThrow();
        assertTrue(entry.detail().startsWith("Maxor · "));
        opened.set(entry.id(), "phase", "any");
        assertEquals(2, names().size());
        opened.set(entry.id(), "class", "mage");
        assertTrue(settings.get(RoomMarks.SAVED).contains("||mage"));
        say(SplitCues.NECRON.cue().examples().getFirst());
        assertEquals(2, names().size(), "no dragons on F7");
        say(SplitCues.END.examples().getFirst());
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(RoomMarks.MARKS).isEmpty());
        assertTrue(learned.isEmpty() && taken.isEmpty());
        assertEquals("", settings.get(RoomMarks.ROUTES));
        assertTrue(values.get(RoomMarks.PLACES).isEmpty());
        assertEquals(0, watches);
        join("2B", 5);
        say(SplitCues.BONZO.cue().examples().getFirst());
        assertTrue(shapes().isEmpty(), "another floor's boss");
    }

    @Test void suggestionsSurviveARepeatedWord() {
        var commands = game.services().modCommands();
        assertTrue(commands.suggest("room set red red ").contains("room set red red box"));
        assertTrue(commands.suggest("room set   ").contains("room set   box"));
    }

    @Test void twoChestsSideBySideAreTwoSecrets() {
        settings.set(RoomMarks.ROUTE, true);
        settings.set(RoomMarks.BUILT_IN, true);
        otherRoom.accept("Logs");
        visit(0);
        rotate(0, 0);
        // Logs has chests at 1 70 23 and 1 70 24.
        var frame = values.get(DungeonRooms.INFO).orElseThrow().frame();
        Vec3 one = frame.toWorld(new Vec3(1, 70 - frame.top(), 23)), two = one.add(0, 0, 1);
        feet = one.add(1.5, 0, 0);
        game.ticks(4);
        assertEquals(one.add(.5, 1.6, .5), lead().position());
        long left = values.get(RoomMarks.LEFT).orElseThrow();
        chest(one);
        game.ticks(4);
        assertEquals(left - 1, values.get(RoomMarks.LEFT).orElseThrow());
        assertEquals(1, shapes().stream().filter(Shape.Label.class::isInstance).map(Shape.Label.class::cast)
                .filter(l -> l.position().equals(two.add(.5, 1.6, .5)) && l.text().equals("2/4 Chest")).count(), shapes().toString());
    }

    @Test void aCodeWithMoreRoutesThanRoomsHoldIsNotRead() {
        clipboard = RoomMarkCode.pack("SBU-RT1:", "a\n".repeat(130_000));
        assertTrue(command("route import").startsWith("More than "), command("route import"));
    }

    /** The room's name is one feature, its secrets another. */
    @Test void theRoomNameOffKeepsTheMarks() {
        settings.set(RareRoom.ROOMS, "Andesite");
        settings.set(RareRoom.ALERT, false);
        settings.set(DungeonRooms.HUD, true);
        settings.set(Setting.toggle("dungeons.rooms.enabled", true), false);
        game.kernel().features().refresh();
        game.ticks(5);
        visit(0);
        rotate(0, 90);
        assertEquals("Mark added", command("add Here"));
        assertEquals(List.of("Here"), names());
        assertEquals("Andesite", values.get(RareRoom.FOUND).orElseThrow());
        assertTrue(values.get(DungeonRooms.CARD).isEmpty());
        assertTrue(values.get(DungeonRooms.TABLE).isEmpty(), "no names on the map");
    }
}
