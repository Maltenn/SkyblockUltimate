package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.NameTagText.Edit;
import io.github.maltenn.skyblockultimate.api.world.NameTagText.Span;
import io.github.maltenn.skyblockultimate.api.world.NameTagText.Tag;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class PadTagTest {
    private static final PadTag.Style DEFAULT = new PadTag.Style(true, "short");

    private static Tag tag(String text) {
        return new Tag(1, text, List.of(new Span(text, 1, false)));
    }

    @Test
    void destinationStyle() {
        Tag split = new Tag(1, "✦ Warp To Blue", List.of(new Span("✦ ", 1, false),
                new Span("Warp To ", 2, false), new Span("Blue", 3, false)));
        assertEquals(List.of(new Span("→ Blue", 3, false)), PadTag.rewrite(split, DEFAULT).orElseThrow().spans());
        assertEquals(List.of(new Span("Blue", 1, false)), PadTag.rewrite(tag(split.plain()),
                new PadTag.Style(false, "short")).orElseThrow().spans());
        Span end = new Span("ue", 4, false);
        Tag bold = new Tag(1, split.plain(), List.of(new Span("✦ Warp", 1, false), new Span(" To Bl", 3, true), end));
        assertEquals(List.of(new Span("→ Bl", 3, true), end), PadTag.rewrite(bold, DEFAULT).orElseThrow().spans());
    }

    @Test
    void unset() {
        Tag pad = new Tag(1, "✦ No Destination", List.of(new Span("✦ ", 1, false), new Span("No Destination", 2, false)));
        assertEquals(List.of(new Span("Not set", 2, false)), PadTag.rewrite(pad, DEFAULT).orElseThrow().spans());
        assertEquals(Edit.hide(), PadTag.rewrite(pad, new PadTag.Style(true, "hide")).orElseThrow());
        assertTrue(PadTag.rewrite(pad, new PadTag.Style(true, "game")).isEmpty());
    }

    @Test
    void unchanged() {
        for (String text : List.of("[Lv1] Zombie 100/100❤", "CLICK", "", "✦ Warp To   ", "✦ Warp To " + "x".repeat(64),
                "✦ Warp To " + "🌟".repeat(32))) {
            assertTrue(PadTag.rewrite(tag(text), DEFAULT).isEmpty());
        }
        List<Span> spans = new ArrayList<>();
        spans.add(new Span("✦ Warp To ", 1, false));
        for (int i = 0; i < 17; i++) spans.add(new Span("x", i, false));
        assertTrue(PadTag.rewrite(new Tag(1, "✦ Warp To " + "x".repeat(17), spans), DEFAULT).isEmpty());
    }
}
