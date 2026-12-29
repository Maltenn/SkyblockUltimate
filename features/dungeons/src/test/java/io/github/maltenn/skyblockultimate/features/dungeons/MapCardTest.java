package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.MapColors.*;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;

import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.core.ui.*;

class MapCardTest {
    private static MapCard.Options options(int cell, boolean arrow, boolean unopened) {
        return new MapCard.Options(cell, false, true, arrow, true, unopened, true, true, true, false, MapPalette.DEFAULTS);
    }

    private static MapCard card(MapFixtures f, MapCard.Options options) {
        return card(f, options, Map.of(), Map.of());
    }

    private static MapCard card(MapFixtures f, MapCard.Options options, Map<Integer, String> names, Map<Integer, MapSecrets.Count> secrets) {
        var marks = new MapMarks(List.of(new MapMarks.Player(1, "Friend1", DungeonClass.MAGE)), false,
                List.of(new MapMarks.Spot(f.layout.left(1) + 8, f.layout.top(1) + 8, "Friend1", DungeonClass.MAGE)));
        return new MapCard(f.decode(), f.layout, marks, new MapMarks.Spot(f.layout.left(0) + 8, f.layout.top(0) + 8, "", null),
                0, "↑", options, names, secrets, -1);
    }

    private static Size size(Element element) {
        var node = new ElementLayout(new TextMeasurer() {
            @Override public float width(String text, TextStyle style) { return text.length() * 6 * style.scale(); }
            @Override public float lineHeight() { return 9; }
        }).layout(element, Constraints.UNBOUNDED);
        return new Size(node.width(), node.height());
    }

    /** 4x4 on the Entrance, 4x5 on F1, 5x5 on F2 and F3, 6x5 on F4, then 6x6 (UNVERIFIED Odin DungeonScan). */
    @Test void theCardIsAsLargeAsTheFloor() {
        int[][] floors = {{22, 22, 18, 4, 4}, {22, 11, 18, 4, 5}, {11, 11, 18, 5, 5}, {5, 16, 16, 6, 5}, {5, 5, 16, 6, 6}};
        for (var f : floors) {
            var layout = new MapLayout(f[0], f[1], f[2]);
            assertEquals(f[3], layout.columns(), Arrays.toString(f));
            assertEquals(f[4], layout.rows(), Arrays.toString(f));
            for (var options : List.of(options(10, true, true), options(6, true, true), options(16, true, true))) {
                var picture = MapCard.picture(card(new MapFixtures(layout).tile(0, GREEN).tile(1, 63), options));
                int step = options.cell() + 4;
                assertEquals(new Size(f[3] * step - 4, f[4] * step - 4), size(picture));
            }
        }
    }

    @Test void theColourKeyIsNoWiderThanTheMap() {
        var f = new MapFixtures();
        for (var kind : Kind.values()) f.tile(kind.ordinal(), kind.pixel);
        for (int cell : new int[] {6, 10, 16}) {
            var with = new MapCard.Options(cell, true, true, true, true, true, true, true, true, false, MapPalette.DEFAULTS);
            var without = options(cell, true, true);
            assertEquals(size(MapCard.render(card(f, without))).width(), size(MapCard.render(card(f, with))).width());
            String text = MapCard.render(card(f, with)).toString();
            assertTrue(text.contains("Miniboss") && text.contains("Blood"));
            assertFalse(text.contains("Unopened") || text.contains("Normal"), "plain and unopened rooms explain themselves");
        }
    }

    @Test void nobodyMakesTheMapLarger() {
        for (int tile : new int[] {0, 5, 30, 35}) {
            var f = new MapFixtures().tile(tile, 63);
            var spots = List.of(new MapMarks.Spot(f.layout.left(tile), f.layout.top(tile), "Sixteen_Letters1", DungeonClass.TANK),
                    new MapMarks.Spot(f.layout.left(tile) + 15, f.layout.top(tile) + 15, "Sixteen_Letters2", null));
            var model = new MapCard(f.decode(), f.layout, new MapMarks(List.of(), false, spots), spots.getFirst(), tile, "→",
                    options(10, true, true), Map.of(), Map.of(), -1);
            assertEquals(new Size(80, 80), size(MapCard.picture(model)));
            assertEquals(new Size(80, 80), size(MapCard.picture(model.leaping())));
            assertTrue(MapCard.picture(model.leaping()).toString().contains("Sixteen_Letters2"));
            assertFalse(MapCard.picture(model).toString().contains("text=Sixteen"));
        }
    }

    @Test void secretsStandInTheRoom() {
        var f = new MapFixtures().tile(0, GREEN).tile(1, 63).fill(45, 5, 36, 16, 63);
        var names = Map.of(1, "Altar", 2, "Catwalk");
        var counts = Map.of(1, new MapSecrets.Count(0, 6), 2, new MapSecrets.Count(3, 7));
        String text = MapCard.picture(card(f, options(10, true, true), names, counts)).toString();
        assertTrue(text.contains("0/6") && text.contains("3/7") && text.contains("Catwalk"));
        assertFalse(text.contains("Altar"), "one square says what is left");
        f.check(1, GREEN).check(2, WHITE);
        text = MapCard.picture(card(f, options(10, true, true), names, counts)).toString();
        assertFalse(text.contains("0/6"));
        assertTrue(text.contains("Altar") && text.contains("3/7"));
    }

    @Test void aWitherDoorIsSeenUntilItIsOpen() {
        var f = new MapFixtures().tile(0, GREEN).tile(1, 85).fill(21, 11, 4, 5, BLACK);
        String locked = MapPalette.door(Edge.WITHER).toString();
        assertTrue(MapCard.picture(card(f, options(10, true, true))).toString().contains(locked));
        assertFalse(MapCard.picture(card(f.tile(1, 63), options(10, true, true))).toString().contains(locked));
    }

    @Test void facesOrLetters() {
        var f = new MapFixtures().tile(0, GREEN).tile(1, 63);
        assertTrue(MapCard.picture(card(f, options(10, true, true))).toString().contains("player:Friend1"));
        var letters = new MapCard.Options(10, false, true, true, true, true, true, true, false, false, MapPalette.DEFAULTS);
        String text = MapCard.picture(card(f, letters)).toString();
        assertFalse(text.contains("player:"));
        assertTrue(text.contains("text=M"));
    }

    @Test void whereSomeoneIs() {
        var f = new MapFixtures().tile(0, GREEN).tile(1, 63);
        assertEquals("~30 m", card(f, options(10, true, true)).where("friend1"));
        assertEquals("Altar ~30 m", card(f, options(10, true, true), Map.of(1, "Altar"), Map.of()).where("Friend1"));
        assertEquals("", card(f, options(10, true, true)).where("Friend2"));
        assertEquals("Fairy room ~30 m", card(f.tile(1, 82), options(10, true, true)).where("Friend1"));
        assertEquals("Same room", card(new MapFixtures().fill(5, 5, 36, 16, 63), options(10, true, true)).where("Friend1"));
    }

    @Test void ownColours() {
        assertEquals("795640", MapPalette.hex(Kind.NORMAL));
        assertEquals(ColorRef.rgb(0xAABBCC), MapPalette.fill(Kind.TRAP, "aabbcc"));
        assertEquals(MapPalette.fill(Kind.TRAP), MapPalette.fill(Kind.TRAP, "reddish"));
        assertEquals(ColorRef.rgb(0xFF5555), MapPalette.fill(Kind.TRAP, "red"));
        assertEquals(Kind.values().length, DungeonMap.COLORS.size());
        for (var kind : Kind.values())
            assertEquals(MapPalette.hex(kind), DungeonMap.COLORS.get(kind.ordinal()).defaultValue());
    }

    @Test void quiet() {
        assertSame(Element.EMPTY, MapCard.render(null));
    }

    /** The rim of the dot that stands for the player. */
    static final int RIM = 0xE607061A;
    static final String YOU = "argb=" + RIM;

    @Test void noLegendOrUnopenedCellsWhenDisabled() {
        var card = MapCard.render(card(new MapFixtures().tile(0, GREEN).tile(1, 85), options(6, false, false)));
        assertFalse(card.toString().contains("Entrance"));
        assertFalse(card.toString().contains("?"));
        assertFalse(card.toString().contains(YOU));
        assertTrue(MapCard.render(card(new MapFixtures().tile(0, GREEN).tile(1, 85), options(6, true, false))).toString().contains(YOU));
    }

    @Test void legendOnlyForPresentKinds() {
        var f = new MapFixtures().tile(0, GREEN).tile(1, 66);
        String card = MapCard.render(card(f, new MapCard.Options(10, true, true, true, true, true, true, true, true, false,
                MapPalette.DEFAULTS))).toString();
        assertTrue(card.contains("Entrance"));
        assertTrue(card.contains("Puzzle"));
        assertFalse(card.contains("Trap"));
        assertFalse(card.contains("0 rooms"));
    }

    @Test void theTeamStandsUnderTheMapAndIsNoWider() {
        var f = new MapFixtures().tile(0, GREEN).tile(1, 63);
        for (int cell : new int[] {6, 10, 16}) {
            var plain = card(f, options(cell, true, true));
            var with = new MapCard(plain.grid(), plain.layout(), plain.marks(), plain.me(), 0, "↑", plain.options(), Map.of(), Map.of(), -1,
                    List.of(new TeamJobs.Job("Sixteen_Letters1", DungeonClass.TANK, "Clears Dueces Wild Long Hall", Tone.NEUTRAL, 125),
                            new TeamJobs.Job("Al", null, "Dead", Tone.DANGER, 0)));
            assertEquals(size(MapCard.render(plain)).width(), size(MapCard.render(with)).width(), "cell " + cell);
            assertTrue(size(MapCard.render(with)).height() <= size(MapCard.render(plain)).height() + 20);
            assertTrue(MapCard.render(with).toString().contains("2m 5s"));
        }
    }

    @Test void aSpecialRoomHasASignOnlyWithSafeColors() {
        var rooms = new ArrayList<MapRoom>();
        var tiles = new HashMap<Integer, MapRoom>();
        for (Kind kind : Kind.values()) {
            var room = new MapRoom(List.of(kind.ordinal()), kind, State.DISCOVERED, "");
            rooms.add(room);
            tiles.put(kind.ordinal(), room);
        }
        var grid = new MapDecoder(rooms, tiles, Map.of());
        String off = card(grid, false), on = card(grid, true);
        for (String sign : List.of("#", "▲", "★", "♥", "☠")) {
            assertFalse(off.contains(sign), sign);
            assertEquals(3, on.split(java.util.regex.Pattern.quote(sign), -1).length, sign + " in the room and in the legend");
        }
    }

    private static String card(MapDecoder grid, boolean symbols) {
        var options = new MapCard.Options(10, true, true, true, true, true, true, false, false, false, MapPalette.DEFAULTS, symbols);
        return MapCard.render(new MapCard(grid, new MapLayout(5, 5, 16), new MapMarks(List.of(), false, List.of()),
                null, 0, "", options, Map.of(), Map.of(), -1)).toString();
    }
}
