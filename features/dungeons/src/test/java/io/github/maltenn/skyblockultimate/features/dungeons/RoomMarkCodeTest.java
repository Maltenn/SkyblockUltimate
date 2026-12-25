package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.DeflaterOutputStream;
import org.junit.jupiter.api.Test;

class RoomMarkCodeTest {
    private static String pack(String text) throws IOException {
        var bytes = new ByteArrayOutputStream();
        try (var out = new DeflaterOutputStream(bytes)) {
            out.write(text.getBytes(StandardCharsets.UTF_8));
        }
        return "SBU-DR1:" + Base64.getUrlEncoder().encodeToString(bytes.toByteArray());
    }

    @Test void placedOnlyAndOwnerWins() {
        var book = new RoomMarkBook();
        var p = new Vec3(1, -50, 3);
        book.place("Altar", p, "Étage");
        book.learn("Altar", "item", p.add(4, 0, 0), new HashSet<>(), true);
        var read = RoomMarkCode.read(RoomMarkCode.write(book.all()));
        assertEquals(List.of(new RoomMark("Altar", "mark", 1, -50, 3, "Étage", 0, "imported")), read.marks());
        book.place("Altar", p, "mine");
        assertEquals(0, book.merge(read.marks(), true));
        assertEquals("mine", book.all().getFirst().label());
    }

    @Test void badRowsAreCounted() throws IOException {
        var read = RoomMarkCode.read(pack("Altar|140|-140|1|\nNope|1|2|3|a\nAltar|1|11|2|b\nbad\nAltar|x|0|0|"));
        assertEquals(4, read.skipped());
        assertEquals(1, read.marks().size());
    }

    @Test void corruptCutAndOversize() throws IOException {
        var code = pack("Altar|1|2|3|label");
        assertEquals("Not a room mark code", assertThrows(IllegalArgumentException.class,
                () -> RoomMarkCode.read("https://example.invalid")).getMessage());
        assertThrows(IllegalArgumentException.class, () -> RoomMarkCode.read(code.substring(0, code.length() - 5)));
        assertThrows(IllegalArgumentException.class, () -> RoomMarkCode.read("SBU-DR1:AAAA" + code.substring(12)));
        assertThrows(IllegalArgumentException.class, () -> RoomMarkCode.read(pack("a".repeat(262145))));
        assertThrows(IllegalArgumentException.class, () -> RoomMarkCode.read(pack("a\n".repeat(600) + "a")));
        assertThrows(IllegalArgumentException.class, () -> RoomMarkCode.read("SBU-DR1:" + "a".repeat(65536)));
    }

    @Test void styledPacksRoundTripAndKeepApartFromOwnMarks() {
        var book = new RoomMarkBook();
        var p = new Vec3(1, -50, 3);
        book.use("Route");
        book.place("Altar", p, "Jump", RoomMark.WARP);
        var mark = book.all().getFirst();
        book.replace(mark, mark.looking(new RoomMarkLook(0xFF5555, "box", "small")));
        book.place("Altar", p.add(1, 0, 0), "");
        String code = RoomMarkCode.write(book.inPack("Route"));
        assertTrue(code.startsWith("SBU-DR2:"));
        var read = RoomMarkCode.read(code);
        assertEquals(0, read.skipped());
        assertEquals("imported", read.marks().getFirst().source());
        assertEquals(book.all().getFirst().look(), read.marks().getFirst().look());
        book.remove(book.all().getLast());
        assertEquals(1, book.merge(read.marks(), true));
        assertEquals(Map.of("Route", 1, "Route 2", 1), book.packs(), "removing theirs leaves mine alone");
        book.removePack("Route 2");
        assertEquals(1, book.all().size());

        var friend = new RoomMarkBook();
        friend.merge(read.marks().subList(0, 1), true);
        friend.merge(read.marks(), true);
        assertEquals(Map.of("Route", 2), friend.packs(), "a newer copy joins the first");
    }

    @Test void bossMarksKeepPhaseAndClass() throws IOException {
        var book = new RoomMarkBook();
        book.place("Floor 7 boss", new Vec3(73, 221, 14), "Stand", "mark", "storm");
        var mark = book.all().getFirst();
        book.replace(mark, mark.by("healer"));
        book.place("Floor 7 boss", new Vec3(-5, 64, 90), "Always");
        book.place("Altar", new Vec3(1, -50, 3), "");
        var again = new RoomMarkBook();
        again.load(book.save());
        assertEquals(book.all(), again.all());
        var read = RoomMarkCode.read(RoomMarkCode.write(book.all()));
        assertEquals(0, read.skipped());
        var friend = new RoomMarkBook();
        assertEquals(3, friend.merge(read.marks(), true));
        assertEquals("Storm · Healer", friend.all().getFirst().when());
        String rows = "Floor 7 boss|1|70|1||mark|A||||nophase|\nFloor 7 boss|2|70|1||mark|A||||storm|bard\n"
                + "Altar|3|0|1||mark|A||||storm|\nFloor 7 boss|4|400|1||mark|A||||storm|\nFloor 5 boss|5|70|1||mark|A|||||tank";
        read = RoomMarkCode.read(pack(rows).replace("SBU-DR1:", "SBU-DR2:"));
        assertEquals(4, read.skipped());
        assertEquals("tank", read.marks().getFirst().cls());
        var full = new RoomMarkBook();
        for (int i = 0; i < 100; i++) full.place("Floor 7 boss", new Vec3(i, 70, 0), "");
        assertThrows(IllegalArgumentException.class, () -> full.place("Floor 7 boss", new Vec3(100, 70, 0), ""));
    }

    @Test void codesFromOlderVersionsStillLoad() {
        assertEquals("Étage", RoomMarkCode.read("SBU-DR1:eJxzzClJLKoxrNE1NagxrjncWZKYngoATiMHyA").marks().getFirst().label());
        var styled = RoomMarkCode.read("SBU-DR2:eJxzzClJLKoxrNE1NagxrvEqzS2oSS3JSC0qTywqqAnKLy1JrXFzMwWCmqT8ipri3MScHAD0ihOG").marks().getFirst();
        assertEquals("box", styled.look().shape());
        assertEquals("Route", styled.pack());
        assertFalse(styled.limited());
    }

    @Test void badStyledRowsAreCounted() throws IOException {
        String rows = "Altar|1|0|0||mark|A|||\nAltar|2|0|0||mark|A|red||\nAltar|3|0|0||door|A|||\nAltar|4|0|0||mark||||\n"
                + "Altar|5|0|0||mark|A||cone|\nAltar|6|0|0|\nAltar|7|0|0||mark|A|||large|x";
        var read = RoomMarkCode.read(pack(rows).replace("SBU-DR1:", "SBU-DR2:"));
        assertEquals(1, read.marks().size());
        assertEquals(6, read.skipped());
    }
}
