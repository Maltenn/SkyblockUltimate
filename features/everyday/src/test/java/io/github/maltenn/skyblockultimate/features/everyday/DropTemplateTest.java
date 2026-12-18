package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;

class DropTemplateTest {
    @Test
    void rulesFormatsAndPlainTextLimits() {
        Map<String, Object> fields = Map.of("item", "Rat", "price", 1234.6, "bonus", .42, "since_seconds", 90);
        assertEquals("Rat RAT rat 1.2k 1,235 1235 42% 1m 30s", DropTemplate.fill(
                "{item} {item:upper} {item:lower} {price:short} {price:comma} {price:int} {bonus:percent} {since_seconds:time}", fields));
        assertEquals("{unknown}", DropTemplate.fill("§\r\n{magic_find}{value:short}{unknown}", fields));
        assertEquals(256, DropTemplate.fill("x".repeat(300), fields).length());
    }
}
