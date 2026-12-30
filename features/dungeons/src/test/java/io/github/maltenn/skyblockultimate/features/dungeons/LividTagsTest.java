package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.world.NameTagText.*;
import io.github.maltenn.skyblockultimate.features.dungeons.LividPick.State;
import io.github.maltenn.skyblockultimate.features.dungeons.LividTags.Decision;

class LividTagsTest {
    private final LividColors.Signal red = LividColors.forBlock("minecraft:red_wool").orElseThrow();
    private final Decision found = new Decision(red, State.FOUND);

    private Tag tag(String line, int rgb) {
        return new Tag(1, line, List.of(new Span(line, rgb, false)));
    }

    @Test
    void preservesSpansAndRespectsLimits() {
        var right = tag("Livid", 0xff5555);
        assertEquals(List.of(new Span("✔ ", 0xff5555, false), right.spans().getFirst()),
                LividTags.edit(right, found, true, false).orElseThrow().spans());
        assertTrue(LividTags.edit(right, found, false, true).isEmpty());
        assertTrue(LividTags.edit(tag("Livid" + " ".repeat(58), 0xff5555), found, true, true).isEmpty());
        var spans = new ArrayList<>(Collections.nCopies(15, new Span(" ", 0, false)));
        spans.add(right.spans().getFirst());
        assertTrue(LividTags.edit(new Tag(1, " ".repeat(15) + "Livid", spans), found, true, true).isEmpty());
    }

    @Test
    void theColourOfTheIconsBeforeTheNameDoesNotCount() {
        var yellow = new Span("\ue07b", 0xffff55, false);
        String line = "\ue07b\ue073 Livid 7M\u2764";
        var right = new Tag(1, line, List.of(yellow, new Span("\ue073 Livid 7M\u2764", 0xff5555, false)));
        assertEquals("✔ ", LividTags.edit(right, found, true, true).orElseThrow().spans().getFirst().text());
        var wrong = new Tag(1, line, List.of(yellow, new Span("\ue073 Livid 7M\u2764", 0x5555ff, false)));
        assertTrue(LividTags.edit(wrong, found, true, true).orElseThrow().hidden());
    }

    @Test
    void hidesOnlyWrongLividsWithPermissionAndConfirmation() {
        var wrong = tag("Livid", 0xffffff);
        assertTrue(LividTags.edit(wrong, found, true, true).orElseThrow().hidden());
        assertTrue(LividTags.edit(wrong, found, true, false).isEmpty());
        for (var state : List.of(State.WAITING, State.UNSURE, State.HELD)) {
            assertTrue(LividTags.edit(wrong, new Decision(red, state), true, true).isEmpty());
        }
        assertTrue(LividTags.edit(tag("Livid Dagger", 0xffffff), found, true, true).isEmpty());
    }
}
