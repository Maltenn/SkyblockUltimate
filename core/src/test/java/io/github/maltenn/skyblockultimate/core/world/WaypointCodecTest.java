package io.github.maltenn.skyblockultimate.core.world;

import static io.github.maltenn.skyblockultimate.core.world.WaypointFormat.*;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.core.data.IslandInfo;
import io.github.maltenn.skyblockultimate.core.world.WaypointCodec.Read;
import io.github.maltenn.skyblockultimate.core.world.WaypointSet.Group;
import io.github.maltenn.skyblockultimate.core.world.WaypointSet.Point;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.zip.GZIPOutputStream;
import org.junit.jupiter.api.Test;

class WaypointCodecTest {
    private static final String SBU_HEADER = "SBU-WP1:";
    private static final String BLOCKER = "[Skyblocker-Waypoint-Data-V1]";
    private static final String TILS = "<Skytils-Waypoint-Data>(V1):";
    private static final Optional<String> MINE = Optional.of("dwarven_mines");
    private static final IslandNames ISLANDS = new IslandNames(List.of(new IslandInfo(Id.of(MINE.orElseThrow()),
            "Mine", List.of("mining_3", "alt"), List.of(), Optional.empty(), false)));
    private static final int BLUE = 0xff7aa2f7;

    private static String zip(String json) throws IOException {
        var out = new ByteArrayOutputStream();
        try (var gzip = new GZIPOutputStream(out)) {
            gzip.write(json.getBytes(UTF_8));
        }
        return Base64.getEncoder().encodeToString(out.toByteArray());
    }

    private static Read.Ok read(String text, String format) {
        var ok = assertInstanceOf(Read.Ok.class, WaypointCodec.read(text, Optional.empty(), ISLANDS));
        assertEquals(format, ok.formatLabel());
        return ok;
    }

    private static void fails(String text, String reason) {
        var error = assertInstanceOf(Read.Failed.class, WaypointCodec.read(text, Optional.empty(), ISLANDS));
        assertTrue(error.reason().contains(reason), error::reason);
    }

    @Test
    void ourEnvelope() throws IOException {
        var result = read(SBU_HEADER + zip("""
                {"v":1,"groups":[{"name":"gem","island":"dwarven_mines","ordered":true,"points":[
                {"name":"gem 1","x":512,"y":70,"z":488,"color":"017AA2F7"}]},{"name":"skip","points":[]}],
                "unknown":"[[[[[[[[[[[[[[[[[[[[[[[[[[[[[[["}
                """), "sbu");
        assertEquals(List.of(new Group("gem", MINE, true, List.of(new Point("gem 1", 512, 70, 488, BLUE)))), result.groups());
        assertTrue(result.notes().getFirst().contains("skip"));
        fails(SBU_HEADER + zip("{\"v\":2}"), "made by a newer version");
    }

    @Test
    void ourOwnExportKeepsTheWholeLook() {
        var gem = new Group("gem", MINE, false, List.of(
                new Point("a", 1, 2, 3, 0x807AA2F7, Waypoint.Mark.OUTLINE, true),
                new Point("b", 4, 5, 6, 0xFF7AA2F7, Waypoint.Mark.FULL, false)));
        var result = read(WaypointCodec.write(WaypointFormat.SBU, List.of(gem), ISLANDS), "sbu");
        assertEquals(List.of(gem), result.groups());
        assertEquals(List.of("1 disabled point stays hidden"), result.notes());
    }

    @Test
    void skytilsVariants() throws IOException {
        String points = """
                [{"x":-129.1,"y":64.2,"z":-45,"name":1,"enabled":false,"color":255},
                 {"x":512,"y":70,"z":488,"name":"2"}]
                """;
        String json = "{\"categories\":[{\"name\":\"gem\",\"island\":\"MINING_3\",\"waypoints\":" + points + "}]}";
        var expected = List.of(new Point("1", -130, 64, -45, 0xff0000ff, null, false), new Point("2", 512, 70, 488, BLUE));
        for (String input : List.of(json, Base64.getEncoder().encodeToString(json.getBytes(UTF_8)), TILS + zip(json))) {
            var ok = read(input, "skytils");
            assertEquals(List.of(new Group("gem", MINE, true, expected)), ok.groups());
            assertTrue(ok.notes().getFirst().contains("1 disabled"));
        }
        assertEquals(new Group("Imported", Optional.empty(), true, expected), read(points, "skytils").groups().getFirst());
        assertFalse(read(points.replace("\"2\"", "\"01\""), "skytils").groups().getFirst().ordered());
        fails(TILS.replace("V1", "V2") + zip(json), "unsupported Skytils version 2");
        assertEquals(MINE, ISLANDS.ours("ALT"));
        assertEquals(MINE, ISLANDS.ours("Dwarven_Mines"));
        assertEquals("mining_3", ISLANDS.foreign("dwarven_mines"));
        assertEquals("hub", IslandNames.none().foreign("hub"));
    }

    @Test
    void skyblockerComponentsAndOldMap() throws IOException {
        String points = """
                [{"pos":[512,70,488],"name":{"text":"ve","extra":[{"text":"in","extra":[" a"]}]},
                 "colorComponents":[1,0.5,0],"alpha":0.2,"shouldRender":false},
                 {"pos":[-130,64,-45],"name":"vein b"}]
                """;
        var ok = read(BLOCKER + zip("[{\"name\":\"gem\",\"island\":\"alt\",\"waypoints\":" + points + "}]"), "skyblocker");
        assertEquals(new Group("gem", MINE, false, List.of(new Point("vein a", 512, 70, 488, 0xffff8000, null, false),
                new Point("vein b", -130, 64, -45, BLUE))), ok.groups().getFirst());
        assertTrue(ok.notes().getFirst().contains("1 disabled"));
        fails(points, "Skyblocker data without its header");
        var old = read("[Skyblocker::OrderedWaypoints::v1]" + zip("""
                {"gem":{"name":"gem","enabled":false,"waypoints":[{"pos":[1,2,3],"colorComponents":[0,0,1]}]}}
                """), "skyblocker (old ordered)");
        assertEquals(new Group("gem", Optional.empty(), true, List.of(new Point("1", 1, 2, 3, 0xff0000ff))),
                old.groups().getFirst());
    }

    @Test
    void coleweightAndForcedFormat() {
        String input = """
                [{"x":512,"y":70,"z":488,"options":{"name":"vein a"},"r":0,"g":1,"b":0},
                 {"x":-129.2,"y":64,"z":-45,"options":{"name":7}},{"x":0,"y":1,"z":2}]
                """;
        assertEquals(List.of(new Point("vein a", 512, 70, 488, 0xff00ff00), new Point("7", -130, 64, -45, BLUE),
                new Point("3", 0, 1, 2, BLUE)), read(input, "coleweight").groups().getFirst().points());
        String ambiguous = "[{\"x\":1,\"y\":2,\"z\":3,\"name\":\"foo\"}]";
        read(ambiguous, "skytils");
        assertEquals("coleweight", assertInstanceOf(Read.Ok.class,
                WaypointCodec.read(ambiguous, Optional.of(COLEWEIGHT), ISLANDS)).formatLabel());
        assertInstanceOf(Read.Failed.class, WaypointCodec.read(ambiguous, Optional.of(SBU), ISLANDS));
    }

    @Test
    void textShapes() {
        var group = read("\"1 2 3;  +4, 5, -5.1\n\n7 8 9 vein a; X: 10, y:11, Z: 12 gem\"", "text").groups().getFirst();
        assertEquals(List.of(new Point("Point 1", 1, 2, 3, BLUE), new Point("Point 2", 4, 5, -6, BLUE),
                new Point("vein a", 7, 8, 9, BLUE), new Point("gem", 10, 11, 12, BLUE)), group.points());
        assertFalse(group.ordered());
        assertTrue(read("`1 2 3 4;5 6 7 8`", "text").groups().getFirst().ordered());
        fails("1 2 3\nbad", "line 2 is not a coordinate");
        fails("confirm", "Tried: sbu, skyblocker, skytils, coleweight, text");
    }

    @Test
    void aSemicolonInANameSurvivesTheTextFormat() {
        var points = List.of(new Point("gold; left", 1, 2, 3, BLUE), new Point("exit", 4, 5, 6, BLUE));
        String text = WaypointCodec.write(WaypointFormat.TEXT, List.of(new Group("Mine", MINE, false, points)), ISLANDS);
        assertEquals(List.of(new Point("gold, left", 1, 2, 3, BLUE), points.getLast()),
                read(text, "text").groups().getFirst().points());
    }

    private static String export(WaypointFormat format) {
        return WaypointCodec.write(format, sample(format), ISLANDS);
    }

    private static List<Group> sample(WaypointFormat format) {
        boolean flat = format == TEXT || format == COLEWEIGHT;
        String name = flat ? format == TEXT ? "Imported" : "Coleweight" : "gem";
        return List.of(new Group(name, flat ? Optional.empty() : MINE, true,
                List.of(new Point("1", 512, 70, 488, BLUE), new Point("2", -130, 64, -45, format == TEXT ? BLUE : 0xff0112fe))));
    }

    @Test
    void roundTripsRepresentableFields() {
        for (var format : values()) {
            assertEquals(format, fromId(format.id()));
            assertTrue(format.exportable());
            assertEquals(sample(format), read(export(format), format.id()).groups());
            assertInstanceOf(Read.Ok.class, WaypointCodec.read(export(format), Optional.of(format), ISLANDS));
        }
    }

    @Test
    void limitsAndDamage() throws IOException {
        fails(" ".repeat(256 * 1024 + 1), "too large");
        fails(SBU_HEADER + zip(" ".repeat(1024 * 1024 + 1)), "too large");
        fails(BLOCKER + "!!", "damaged Base64");
        String valid = export(SBU);
        fails(valid.substring(0, valid.length() - 8), "damaged data");
        fails("[".repeat(17) + "]".repeat(17), "too deeply nested");
        fails("1 2 3;".repeat(1001), "1000 points");
        fails("{\"categories\":[" + "{\"waypoints\":[]},".repeat(64) + "{\"waypoints\":[]}]}", "64 groups");
        for (String n : List.of("NaN", "Infinity", "\"123\"", "1e999", "-2049", "4097")) {
            fails("[{\"name\":1,\"x\":1,\"y\":" + n + ",\"z\":2}]", "point 1");
        }
        fails("-30000001 0 0", "point 1");
        fails("0 0 30000001", "point 1");
        var name = read("1 2 3 §ahe\u0001llo" + "x".repeat(40), "text").groups().getFirst().points().getFirst().name();
        assertEquals("hello" + "x".repeat(27), name);
    }

    @Test
    void manyEmptyGzipMembersCannotExhaustTheStack() throws IOException {
        byte[] empty = Base64.getDecoder().decode(zip(""));
        var out = new ByteArrayOutputStream();
        for (int n = 0; n < 8000; n++) out.write(empty);
        fails(SBU_HEADER + Base64.getEncoder().encodeToString(out.toByteArray()), "damaged data");
    }

    @Test
    void limitsApplyAcrossGroupsAndLongNamesStillFit() throws IOException {
        String point = "{\"x\":1,\"y\":2,\"z\":3,\"name\":\"a\"}";
        String group = "{\"name\":\"" + "g".repeat(40) + "\",\"waypoints\":[" + (point + ",").repeat(500) + point + "]}";
        fails("{\"categories\":[" + group + "," + group + "]}", "1000 points");
        var ok = read("{\"categories\":[" + group + "]}", "skytils");
        assertEquals(28, ok.groups().getFirst().name().length());
        String component = "{\"text\":\"" + " ".repeat(256) + "\",\"extra\":[\"hidden\"]}";
        var capped = read(BLOCKER + zip("[{\"waypoints\":[{\"pos\":[1,2,3],\"name\":" + component + "}]}]"), "skyblocker");
        assertEquals("Point 1", capped.groups().getFirst().points().getFirst().name());
    }

    @Test
    void arbitraryInputAndCorruptionStayInsideTheReadBoundary() {
        var random = new Random(537);
        for (var format : values()) {
            byte[] bytes = export(format).getBytes(UTF_8);
            for (int i = 0; i < 400; i++) {
                byte[] noise = new byte[random.nextInt(512)];
                random.nextBytes(noise);
                assertInstanceOf(Read.Failed.class, WaypointCodec.read(new String(noise, UTF_8), Optional.empty(), ISLANDS));
                byte[] mutated = bytes.clone();
                mutated[random.nextInt(bytes.length)] ^= (byte) (1 << random.nextInt(8));
                // A bit flip may still be a valid coordinate or ignored metadata.
                assertNotNull(WaypointCodec.read(new String(mutated, UTF_8), Optional.empty(), ISLANDS));
            }
        }
    }
}
