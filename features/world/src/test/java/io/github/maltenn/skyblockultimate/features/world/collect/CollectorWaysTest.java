package io.github.maltenn.skyblockultimate.features.world.collect;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.features.world.EnigmaSouls;
import io.github.maltenn.skyblockultimate.features.world.GeneratedModule;
import io.github.maltenn.skyblockultimate.features.world.WalkedGround;
import io.github.maltenn.skyblockultimate.features.world.fairy.FairySouls;
import io.github.maltenn.skyblockultimate.features.world.relic.Relics;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The three collectible guides over the ways that come with the mod, as a player meets them on the first visit. */
class CollectorWaysTest {
    private static final int RELIC = 0xFFFF9F6B, FAIRY = 0xFFE08CFF, ENIGMA = 0xFFBB9AF7, HAND = 0xFF7AA2F7;
    private static final Vec3 DEN = new Vec3(-237.5, 50, -239.5), HUB = new Vec3(.5, 77, -1.5), WOODS = new Vec3(-44.5, 122, 69.5);
    /** The stretch to a way and 48 places of it: its end is not drawn yet. */
    private static final int LONG = 48;
    private static final Setting<Boolean> PATHS = Setting.toggle("world.walked_paths.enabled", true);

    private static final Setting<Boolean> FOLLOW = Setting.toggle("world.guide_line.follow_chat", false);

    private ReplayHarness game;
    private Settings settings;
    private Vec3 feet = HUB;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        // Everything the marks can say. What the player gets by default is in the platform's MarksTest.
        game.kernel().settings().set(Relics.MARK, "both");
        game.kernel().settings().set(FairySouls.MARK, "both");
        game.kernel().settings().set(EnigmaSouls.MARK, "both");
        settings = game.kernel().settings();
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.ofNullable(feet); }
        });
    }

    @AfterEach
    void clean() { assertEquals(List.of(), game.errors()); }

    private void warp(String mode, Vec3 to) {
        feet = to;
        game.warp("mini1A", mode, "Apple", "00000000-0000-0000-0000-000000000001");
        game.ticks(20);
    }

    private void chat(String line) { game.accept(new Facts.Chat(GameText.of(line), false)); }

    private void menu(String title, String... namesAndLore) {
        var items = new ArrayList<SlotItem>();
        for (int i = 0; i < namesAndLore.length; i += 2) items.add(new SlotItem(items.size() + 1, "minecraft:player_head", null, 1,
                GameText.of(namesAndLore[i]), List.of(GameText.of(namesAndLore[i + 1]))));
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(1, List.copyOf(items)));
        game.accept(new Facts.MenuClosed(1));
    }

    private void relics() {
        warp("combat_1", DEN);
        assertEquals(List.of(), lines(RELIC), "quiet before the first click");
        chat("+10,000 Coins! (1/28 Relics)");
        game.ticks(20);
    }

    private void fairySouls() throws Exception {
        warp("hub", HUB);
        for (int i = 0; i < 200 && souls() == null; i++) {
            Thread.sleep(20);
            game.ticks(1);
        }
        game.ticks(20);
        assertEquals(List.of(), lines(FAIRY), "quiet before the guide");
        menu("Fairy Souls Guide", "Hub", "Fairy Souls: 0/81");
        // The round is worked out in the background and may begin at another soul than the nearest.
        for (int i = 0; i < 10; i++) {
            Thread.sleep(20);
            game.ticks(20);
        }
    }

    private void enigma() {
        warp("rift", WOODS);
        assertEquals(List.of(), lines(ENIGMA), "quiet before the Guide");
        menu("Wyld Woods ➜ Enigma Souls", "Enigma: Next to Enigma", "✖ Not completed yet!",
                "Enigma: Fleespook", "✖ Not completed yet!", "Enigma: Tough Bark", "✖ Not completed yet!");
    }

    private Long souls() { return game.kernel().services().get(Values.class).get(ValueKey.of("world.fairy_souls_island_total", Long.class)).orElse(null); }

    private List<Shape> shapes() { return game.services().worldShapes().shapes(); }

    /** Every line of one colour, also its faint parts, and the stretch from the player. */
    private List<Shape> lines(int color) {
        return shapes().stream().filter(s -> s instanceof Shape.Line l && same(l.argb(), color)
                || s instanceof Shape.Guide g && same(g.argb(), color)).toList();
    }

    private static boolean same(int a, int b) { return (a & 0xFFFFFF) == (b & 0xFFFFFF); }

    private Vec3 target(int color) { return ((Shape.Line) lines(color).getLast()).to(); }

    private Vec3 beam(int color) {
        return shapes().stream().filter(s -> s instanceof Shape.Beam b && same(b.argb(), color))
                .map(s -> ((Shape.Beam) s).base()).findFirst().orElseThrow();
    }

    private void assertWay(int color) {
        var lines = lines(color);
        assertTrue(lines.size() > 4 && lines.size() <= 50, "one way " + lines.size());
        assertInstanceOf(Shape.Guide.class, lines.getFirst());
        for (Shape line : lines) assertFalse(line instanceof Shape.Line l && l.throughWalls() || line instanceof Shape.Guide g && g.throughWalls());
        assertTrue(game.services().worldShapes().tagged().stream()
                .anyMatch(group -> "route".equals(group.category()) && group.shapes().containsAll(lines)));
    }

    /** Half a second on foot along the line, or over a leap at once. False when there is no line to walk. */
    private boolean walk(int color) {
        var lines = lines(color);
        if (lines.size() < 2) return false;
        double pace = 2.8;
        for (int i = 0; i < lines.size() - 1 && pace > 0; i++) {
            var point = (lines.get(i) instanceof Shape.Guide g ? g.to() : ((Shape.Line) lines.get(i)).to()).add(0, -.6, 0);
            double away = feet.distanceTo(point);
            boolean leap = i > 0 && ((Shape.Line) lines.get(i)).argb() >>> 24 < 0x80;
            if (leap || away <= pace) feet = point;
            else feet = feet.add((point.x() - feet.x()) * pace / away, (point.y() - feet.y()) * pace / away,
                    (point.z() - feet.z()) * pace / away);
            pace -= leap ? pace : away;
        }
        game.ticks(10);
        return true;
    }

    /** Collects one after the other, on foot along the line. A target that was given up never comes back on the same trip. */
    private int tour(int color, Runnable find, int places) {
        int walked = 0, nearerPassed = 0;
        for (int place = 0; place < places; place++) {
            game.ticks(20);
            Vec3 target = beam(color);
            if (lines(color).size() > 1) walked++;
            var given = new HashSet<Vec3>();
            for (int step = 0; step < 400 && walk(color); step++) {
                Vec3 now = beam(color);
                if (!now.equals(target)) {
                    given.add(target);
                    target = now;
                    assertFalse(given.contains(now), "back to a place it had left");
                }
                assertTrue(lines(color).isEmpty() || lines(color).size() == LONG || target(color).equals(now), "line and beam agree");
                Vec3 led = now;
                if (shapes().stream().anyMatch(s -> s instanceof Shape.Label l && same(l.argb(), color)
                        && l.position().distanceTo(feet) + 6 < led.distanceTo(feet))) nearerPassed++;
            }
            feet = target;
            find.run();
        }
        assertTrue(walked * 10 >= places * 7, "a line to " + walked + " of " + places);
        return nearerPassed;
    }

    @Test
    void relicsLeadFromOneToTheNext() {
        relics();
        assertWay(RELIC);
        int[] found = {1};
        int nearer = tour(RELIC, () -> chat("+10,000 Coins! (" + ++found[0] + "/28 Relics)"), 26);
assertTrue(nearer > 0, "the Den has detours past other relics");
        feet = beam(RELIC);
        chat("+10,000 Coins! (28/28 Relics)");
        game.ticks(20);
        assertEquals(List.of(), shapes());
    }

    @Test
    void enigmaSoulsLeadThroughTheRift() {
        enigma();
        assertWay(ENIGMA);
        int[] found = {0};
        tour(ENIGMA, () -> {
            chat("SOUL! You unlocked an Enigma Soul!");
            chat("You have found " + ++found[0] + "/3 Souls in the Rift Dimension!");
        }, 3);
        game.ticks(20);
        assertEquals(List.of(), lines(ENIGMA));
        assertEquals(List.of(), shapes());
    }

    @Test
    void fairySoulsLeadAroundWallsAndLaterLegsStayStraight() throws Exception {
        fairySouls();
        assertWay(FAIRY);
        var target = target(FAIRY);
        settings.set(FairySouls.ROUTE_LENGTH, 3L);
        var lines = lines(FAIRY);
        assertEquals(target, ((Shape.Line) lines.get(lines.size() - 2)).from(), "the second leg begins at the first soul");
        assertEquals(FAIRY, ((Shape.Line) lines.getLast()).argb());
        settings.set(FairySouls.ROUTE_LENGTH, 1L);
        for (int step = 0; step < 400 && lines(FAIRY).size() > 1; step++) {
            assertTrue(walk(FAIRY));
            assertEquals(target, target(FAIRY));
        }
        feet = target;
        chat("SOUL! You found a Fairy Soul!");
        game.ticks(20);
        assertNotEquals(target, target(FAIRY));
        settings.set(FairySouls.FOUND_HERE, true);
        assertEquals(List.of(), shapes());
    }

    /** The drawn legs are the round: what comes second now is next after a find, and after a warp all begins again. */
    @Test
    void laterFairySoulLegsFollowTheRound() throws Exception {
        fairySouls();
        settings.set(FairySouls.ROUTE_LENGTH, 4L);
        var legs = lines(FAIRY).reversed().subList(0, 3).reversed().stream().map(s -> ((Shape.Line) s).to()).toList();
        settings.set(FairySouls.ROUTE_LENGTH, 1L);
        feet = beam(FAIRY, 0);
        for (Vec3 next : legs) {
            chat("SOUL! You found a Fairy Soul!");
            game.ticks(20);
            assertEquals(next, beam(FAIRY, 0));
            feet = next;
        }
        warp("hub", HUB);
        game.ticks(20);
        assertWay(FAIRY);
    }

    /** Fairy Souls have no beam: where the line leads. */
    private Vec3 beam(int color, int leg) {
        for (int step = 0; lines(color).size() >= LONG && step < 400; step++) walk(color);
        return target(color);
    }

    private void switchOff(String feature, int color) {
        settings.set(Setting.toggle(feature + ".enabled", true), false);
        game.kernel().features().refresh();
        assertEquals(List.of(), lines(color));
    }

    private void lateAndOff(int color, boolean straight) {
        assertWay(color);
        var way = lines(color);
        game.ticks(40);
        assertEquals(way, lines(color));
        settings.set(WalkedGround.MAPPED, false);
        game.kernel().services().get(WalkedPaths.class).forget();
        game.ticks(20);
        assertEquals(straight ? 1 : 0, lines(color).size(), "nothing known: as before");
        settings.set(WalkedGround.MAPPED, true);
        game.ticks(20);
        assertEquals(way, lines(color), "ways that come later reach a player who stands still");
        settings.set(PATHS, false);
        game.kernel().features().refresh();
        game.ticks(20);
        assertEquals(straight ? 1 : 0, lines(color).size(), "off is off");
        settings.set(PATHS, true);
        game.kernel().features().refresh();
        game.ticks(20);
        assertEquals(way, lines(color));
    }

    @Test
    void relicsLateOffAndWarp() {
        relics();
        lateAndOff(RELIC, false);
        game.ticks(20);
        assertWay(RELIC);
        settings.set(Relics.MARKERS, false);
        assertEquals(List.of(), lines(RELIC));
        settings.set(Relics.MARKERS, true);
        warp("hub", HUB);
        assertEquals(List.of(), lines(RELIC));
        warp("combat_1", DEN);
        assertWay(RELIC);
        switchOff("world.relics", RELIC);
    }

    @Test
    void enigmaLateOffAndWarp() {
        enigma();
        lateAndOff(ENIGMA, false);
        settings.set(EnigmaSouls.COLOR, "123456");
        game.ticks(20);
        assertWay(0xFF123456);
        warp("hub", HUB);
        assertEquals(List.of(), lines(0xFF123456));
        warp("rift", WOODS);
        assertWay(0xFF123456);
        switchOff("world.enigma_souls", 0xFF123456);
    }

    @Test
    void fairySoulsLateOffAndWarp() throws Exception {
        fairySouls();
        lateAndOff(FAIRY, true);
        warp("garden", HUB);
        assertEquals(List.of(), lines(FAIRY));
        warp("hub", HUB);
        assertWay(FAIRY);
        settings.set(FairySouls.ROUTE, false);
        assertEquals(List.of(), lines(FAIRY));
        settings.set(FairySouls.ROUTE, true);
        assertWay(FAIRY);
        switchOff("world.fairy_souls", FAIRY);
    }

    private void command(String text) {
        var triggers = game.services().triggers();
        if (text.startsWith("area ")) assertTrue(game.services().modCommands().run(text).done(), text);
        else triggers.fire(Id.of("world.guide_line_command"), Map.of("text", text));
    }

    private List<Shape> labels(int color) {
        return shapes().stream().filter(s -> s instanceof Shape.Label l && same(l.argb(), color)).toList();
    }

    /** One hunt, and lines the player asks for in between. */
    private void oneLine(int color, String mode, Vec3 start) {
        assertWay(color);
        var way = lines(color);
        var marks = labels(color);
        assertFalse(marks.isEmpty());
        int far = (int) feet.x() + 30, x = (int) feet.x(), y = (int) feet.y(), z = (int) feet.z();
        String there = far + " " + y + " " + z;

        // Hunt, then a line, and another one. Off brings the same way back at once.
        command(there + " Mine");
        assertEquals(List.of(), lines(color));
        assertFalse(lines(HAND).isEmpty());
        assertEquals(marks.size(), labels(color).size(), "the marks stay");
        game.ticks(40);
        assertEquals(List.of(), lines(color));
        command((far + 5) + " " + z);
        assertEquals(List.of(), lines(color));
        command("off");
        assertEquals(List.of(), lines(HAND));
        assertEquals(way, lines(color));

        // The line ends by arrival, and the hunt leads on from there.
        Vec3 along = ((Shape.Line) way.get(8)).to();
        command((int) Math.floor(along.x()) + " " + (int) Math.floor(along.y() - .6) + " " + (int) Math.floor(along.z()));
        assertFalse(lines(HAND).isEmpty());
        feet = along.add(0, -.6, 0);
        game.ticks(1);
        assertEquals(List.of(), lines(HAND));
        game.ticks(40);
        // Close to the first soul of the Hub little of the way is left.
        assertFalse(lines(color).isEmpty());
        assertTrue(((Shape.Guide) lines(color).getFirst()).to().distanceTo(feet) < 5, "from here");
        feet = start;
        game.ticks(40);

        // Line, then hunt: a warp ends the line, not the hunt.
        command(there);
        game.ticks(20);
        warp(mode, start);
        assertEquals(List.of(), lines(HAND));
        assertWay(color);

        // Without the guide line feature nothing waits.
        command(there);
        assertEquals(List.of(), lines(color));
        var feature = Setting.toggle("world.guide_line.enabled", true);
        settings.set(feature, false);
        game.kernel().features().refresh();
        assertWay(color);
        settings.set(feature, true);
        game.kernel().features().refresh();
        assertWay(color);

        // The hunt restarts under a line and does not draw.
        command(there);
        warp("garden", start);
        settings.set(FOLLOW, true);
        warp(mode, start);
        assertWay(color);
        chat("Party > Bob: " + far + " " + y + " " + z);
        assertFalse(lines(HAND).isEmpty(), "a line from chat is asked for too");
        assertEquals(List.of(), lines(color));
        command("off");
        assertWay(color);
    }

    @Test
    void oneLineAtATimeForRelics() {
        relics();
        oneLine(RELIC, "combat_1", DEN);
        Double away = game.kernel().services().get(Values.class).get(ValueKey.of("world.relic_nearest_distance", Double.class)).orElseThrow();
        command("area arachne's sanctuary");
        assertEquals(List.of(), lines(RELIC));
        assertTrue(game.kernel().services().get(Values.class).get(ValueKey.of("world.relic_nearest_distance", Double.class)).orElseThrow() <= away);
        // A find still counts while the other line leads.
        chat("+10,000 Coins! (2/28 Relics)");
        game.ticks(20);
        assertEquals(List.of(), lines(RELIC));
        assertEquals(2L, game.kernel().services().get(Values.class).get(ValueKey.of("world.relics_found", Long.class)).orElseThrow());
        command("off");
        assertWay(RELIC);
    }

    @Test
    void oneLineAtATimeForEnigmaSouls() {
        enigma();
        oneLine(ENIGMA, "rift", WOODS);
    }

    @Test
    void oneLineAtATimeForFairySouls() throws Exception {
        fairySouls();
        oneLine(FAIRY, "hub", HUB);
        // Line first, then the hunt begins: the marks come, the line waits.
        settings.set(Setting.toggle("world.fairy_souls.enabled", true), false);
        game.kernel().features().refresh();
        command("area bank");
        settings.set(Setting.toggle("world.fairy_souls.enabled", true), true);
        game.kernel().features().refresh();
        menu("Fairy Souls Guide", "Hub", "Fairy Souls: 0/81");
        game.ticks(20);
        assertFalse(labels(FAIRY).isEmpty());
        assertEquals(List.of(), lines(FAIRY));
        // Walking past souls: the nearest is marked, though no line leads there.
        settings.set(FairySouls.MAX_MARKERS, 1L);
        var mark = labels(FAIRY);
        feet = feet.add(120, 0, 60);
        game.ticks(20);
        assertNotEquals(mark, labels(FAIRY));
        command("off");
        assertFalse(lines(FAIRY).isEmpty());
        // Straight lines wait as well.
        settings.set(PATHS, false);
        game.kernel().features().refresh();
        game.ticks(20);
        assertEquals(1, lines(FAIRY).size());
        command("area bank");
        assertEquals(List.of(), lines(FAIRY));
        command("off");
        assertEquals(1, lines(FAIRY).size());
    }

    /** Ways are kept where souls are, under Hypixel's own names. */
    @Test
    void whereWaysAreKept() {
        for (String mode : List.of("hub", "farming_1", "mining_1", "mining_2", "mining_3", "combat_1", "combat_3", "crimson_isle",
                "foraging_1", "foraging_2", "foraging_3", "fishing_1", "winter", "dungeon_hub", "rift", "safari", "lotus_atoll")) {
            game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, mode, null));
            assertTrue(game.kernel().services().get(WalkedPaths.class).here(), mode);
        }
    }
}
