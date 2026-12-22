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
}
