package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ShareTemplateTest {
    @Test
    void slots() {
        var fish = new ShareCatch("sea creature", "Thunder", "mythic", "crimson", true, "", "", 1, 0);
        var fields = new HashMap<>(fish.fields(12000));
        fields.putAll(Map.of("x", -1, "y", 2, "z", 3, "area", "Bay", "island", "hub", "server", "m1"));
        assertEquals("Double Hook Thunder sea creature mythic crimson 1 12s -1 2 3 Bay hub m1",
                ShareTemplate.fill("{double}{creature} {kind} {rarity} {category} {grade} {tier} {count} {ago} "
                        + "{x} {y} {z} {area} {island} {server}", fields));
        assertEquals("3m", fish.ago(180000));
    }

    @Test
    void plainSingleLineAndLiteralValues() {
        assertEquals("a $1\\b c", ShareTemplate.fill(" §a  {unknown}\t{item}\n c \0", Map.of("item", "$1\\b")));
    }
}
