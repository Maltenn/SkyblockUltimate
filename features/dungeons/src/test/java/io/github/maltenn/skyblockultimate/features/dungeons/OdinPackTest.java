package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.zip.GZIPOutputStream;
import org.junit.jupiter.api.Test;

/** The format is that of Odin's DungeonWaypointConfig.kt. The waypoints are made up. */
class OdinPackTest {
    static String waypoint(int x, int y, int z, String more) {
        return "{\"blockPos\":{\"x\":" + x + ",\"y\":" + y + ",\"z\":" + z + "},\"color\":\"#55FF55FF\",\"filled\":false,\"depth\":true,"
                + "\"aabb\":{\"minX\":0.0,\"minY\":0.0,\"minZ\":0.0,\"maxX\":1.0,\"maxY\":1.0,\"maxZ\":1.0}" + more + "}";
    }

    /** As Odin copies it. */
    static String zipped(String json) throws IOException {
        var bytes = new ByteArrayOutputStream();
        try (var zip = new GZIPOutputStream(bytes)) {
            zip.write(json.getBytes(StandardCharsets.UTF_8));
        }
        return Base64.getEncoder().encodeToString(bytes.toByteArray());
    }

    @Test void theFileAndTheCopiedTextReadTheSame() throws IOException {
        String json = "{\n  \"Altar\": [\n" + waypoint(5, 70, 6, ",\"title\":\"Jump \\u0041\",\"type\":\"NORMAL\"") + ",\n"
                + waypoint(7, 71, 8, ",\"type\":\"ETHERWARP\"") + "]}";
        assertTrue(OdinPack.is(json) && OdinPack.is(zipped(json)));
        var read = OdinPack.read(json);
        assertEquals(read, OdinPack.read(zipped(json)));
        assertEquals(List.of(
                new RoomMark("Altar", "mark", 5, 70, 6, "Jump A", 0, "waiting", new RoomMarkLook(0x55FF55, "edges", "normal"), "Odin"),
                new RoomMark("Altar", "etherwarp", 7, 71, 8, "", 0, "waiting", new RoomMarkLook(0x55FF55, "", ""), "Odin")), read.marks());
        assertEquals(0, read.damaged());
    }

    @Test void aSecretTakesTheKindOurListKnowsThere() {
        var chest = RoomSecrets.ROOMS.get("Altar").stream().filter(p -> p.kind().equals("chest")).findFirst().orElseThrow();
        var read = OdinPack.read("{\"Altar\":[" + waypoint(chest.x(), chest.y(), chest.z(), ",\"type\":\"SECRET\"") + ","
                + waypoint(1, 120, 1, ",\"secret\":true") + "]}");
        assertEquals("chest", read.marks().getFirst().kind());
        assertEquals("mark", read.marks().getLast().kind());
        assertEquals("Secret", read.marks().getLast().label());
    }

    @Test void unknownKindsRoomsAndDamagedOnesAreCountedAndNamed() {
        var read = OdinPack.read("{\"Altar\":[" + String.join(",", waypoint(1, 70, 1, ",\"type\":\"STONK\""),
                waypoint(1, 70, 1, ""), waypoint(2, 70, 1, ",\"type\":\"STONK\",\"title\":\"Here\""), waypoint(500, 70, 1, ""),
                "{\"blockPos\":{\"x\":1.5,\"y\":2,\"z\":3}}", "{}", "7", "null") + "],\"No§csuch;room\":[" + waypoint(1, 2, 3, "")
                + "],\"Empty\":[],\"Mini\":4}");
        assertEquals(List.of("STONK", "Here"), read.marks().stream().map(RoomMark::label).toList());
        assertEquals(Map.of("STONK", 2), read.kinds());
        assertEquals(Map.of("Nocsuchroom", 1), read.rooms());
        assertEquals(6, read.damaged());
    }

    @Test void oldFilesAndLooks() {
        var read = OdinPack.read("{\"Altar\":[{\"blockPos\":{\"field_11175\":3,\"field_11174\":70,\"field_11173\":4},\"color\":\"#FF0000\",\"filled\":true,"
                + "\"aabb\":{\"minX\":0.2,\"minY\":0.2,\"minZ\":0.2,\"maxX\":0.7,\"maxY\":0.7,\"maxZ\":0.7}},"
                + "{\"x\":1,\"y\":2,\"z\":3,\"color\":5}]}");
        assertEquals(new RoomMarkLook(0xFF0000, "box", "small"), read.marks().getFirst().look());
        assertEquals("3 70 4", read.marks().getFirst().x() + " " + read.marks().getFirst().y() + " " + read.marks().getFirst().z());
        assertEquals(new RoomMarkLook(-1, "edges", "normal"), read.marks().getLast().look());
    }

    @Test void brokenAndOversizedTextIsRefused() throws IOException {
        String good = zipped("{\"Altar\":[" + waypoint(1, 70, 1, "") + "]}");
        for (String bad : List.of("{", "{\"Altar\":[}", "{\"Altar\":[]} x", "{\"a\":\"\\q\"}", "{\"a\":\"\\u00g0\"}", "{\"a\":1e}", "{\"a\":tru}",
                "{\"a\":" + "[".repeat(40) + "]".repeat(40) + "}", good.substring(0, good.length() - 12), "H4sI!",
                zipped("[1]").substring(0, 8), zipped("{\"a\":\"" + "x".repeat(OdinPack.LIMIT) + "\"}"), "{" + " ".repeat(OdinPack.LIMIT) + "}",
                "{\"a\":[" + "0,".repeat(200_001) + "0]}")) {
            String head = bad.substring(0, Math.min(30, bad.length()));
            assertEquals("Damaged or oversized Odin pack",
                    assertThrows(IllegalArgumentException.class, () -> OdinPack.read(bad), head).getMessage(), head);
        }
        assertThrows(IllegalArgumentException.class, () -> OdinPack.read(zipped("[1]")));
        assertThrows(IllegalArgumentException.class, () -> OdinPack.read("{}"));
        String many = IntStream.range(0, 10_001).mapToObj(i -> "0").collect(Collectors.joining(","));
        assertEquals("More than 10000 waypoints", assertThrows(IllegalArgumentException.class, () -> OdinPack.read("{\"Altar\":[" + many + "]}")).getMessage());
    }
}
