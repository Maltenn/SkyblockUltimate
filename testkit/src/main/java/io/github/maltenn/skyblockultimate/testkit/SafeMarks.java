package io.github.maltenn.skyblockultimate.testkit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.core.ui.SafeColors;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Checks the marks in the world now with the player's colour-blind safe colours off, on and off again
 * (docs/accessibility.md). Off, the marks are the very ones the feature handed in.
 */
public final class SafeMarks {
    private SafeMarks() {
    }

    /**
     * @param rgb a colour some mark has now, which means {@code tone}
     * @param words what stands in the world only while the option is on: these and nothing else
     */
    public static void check(ReplayHarness game, int rgb, Tone tone, String... words) {
        var registry = game.services().worldShapes();
        List<Shape> off = registry.shapes();
        assertTrue(colors(off).contains(rgb & 0xFFFFFF), "no mark in " + Integer.toHexString(rgb) + ": " + off);
        registry.setSafeColors(true);
        List<Shape> on = registry.shapes();
        assertFalse(colors(on).contains(rgb & 0xFFFFFF), on.toString());
        assertTrue(colors(on).contains(SafeColors.map(0, Map.of(0, tone))), on.toString());
        assertEquals(List.of(words), added(off, on));
        registry.setSafeColors(false);
        assertEquals(off, registry.shapes());
    }

    /** As {@link #check}, for a colour the shared list already knows: only the words. */
    public static void words(ReplayHarness game, String... words) {
        var registry = game.services().worldShapes();
        List<Shape> off = registry.shapes();
        registry.setSafeColors(true);
        assertEquals(List.of(words), added(off, registry.shapes()));
        registry.setSafeColors(false);
        assertEquals(off, registry.shapes());
    }

    private static List<String> added(List<Shape> off, List<Shape> on) {
        var more = texts(on);
        texts(off).forEach(more::remove);
        assertEquals(on.size() - off.size(), more.size(), "only words are added");
        return more;
    }

    private static List<String> texts(List<Shape> shapes) {
        var texts = new ArrayList<String>();
        for (Shape shape : shapes) if (shape instanceof Shape.Label label) texts.add(label.text());
        return texts;
    }

    private static List<Integer> colors(List<Shape> shapes) {
        return shapes.stream().map(shape -> switch (shape) {
            case Shape.Outline s -> s.argb();
            case Shape.Slide s -> s.argb();
            case Shape.Line s -> s.argb();
            case Shape.Round s -> s.argb();
            case Shape.Beam s -> s.argb();
            case Shape.Label s -> s.argb();
            case Shape.Bar s -> s.argb();
            case Shape.Arc s -> s.argb();
            case Shape.Guide s -> s.argb();
            case Shape.Quad s -> s.argb();
            case Shape.Ghost s -> s.argb();
            case Shape.Icon s -> s.plain().argb();
            case Shape.Lead s -> s.argb();
            case Shape.Tag s -> s.argb();
            case Shape.GhostHead s -> s.argb();
        } & 0xFFFFFF).toList();
    }
}
