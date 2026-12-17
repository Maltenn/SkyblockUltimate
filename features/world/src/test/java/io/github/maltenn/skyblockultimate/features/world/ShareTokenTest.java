package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import org.junit.jupiter.api.Test;

class ShareTokenTest {
    private final ShareToken token = new ShareToken("!inq");
    private final String fill = ShareToken.fill(RareKind.INQUISITOR, new Vec3(12.7, 70.2, -29.4));

    @Test
    void roundTrip() {
        assertEquals("x: 12, y: 70, z: -30 | Minos Inquisitor", fill);
        var chat = ChatCoordPatterns.CHANNEL.compiled().matcher("Party > [MVP+] Alice: " + fill);
        assertTrue(chat.matches());
        var parsed = new CoordinateParser(true).parse(chat.group("message")).orElseThrow();
        assertEquals(new CoordinateParser.Found(12, 70, -30, "Minos Inquisitor"), parsed);
        assertTrue(DianaSharePatterns.NOTE.compiled().matcher(parsed.note()).matches());
    }

    @Test
    void messageBodiesOnly() {
        for (String prefix : List.of("", "/pc ", "/p chat ", "/party chat ", "/ac ", "/gc ", "/oc ",
                "/cc ", "/msg Bob ", "/w Bob ", "/r "))
            assertEquals(prefix + fill, token.find(prefix + "!inq").orElseThrow().apply(fill).orElseThrow());
        assertEquals("current channel", token.find("!inq").orElseThrow().channel());
        assertEquals("hello " + fill + " there", token.find("hello !INQ there").orElseThrow().apply(fill).orElseThrow());
        for (String line : List.of("/warp !inq", "!inquire", "x!inq", "/msg !inq hello", "/p invite !inq"))
            assertTrue(token.find(line).isEmpty());
        for (String bad : List.of(" ", "x", "two words", "123456789", "a§"))
            assertEquals("!inq", new ShareToken(bad).token);
        for (String bad : List.of("a".repeat(230), "§", "\n", "\r"))
            assertTrue(token.find("!inq " + bad).orElseThrow().apply(fill).isEmpty());
        assertTrue(new ShareToken(".*").find("/pc .*").isPresent());
    }
}
