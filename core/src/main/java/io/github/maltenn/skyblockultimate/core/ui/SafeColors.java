package io.github.maltenn.skyblockultimate.core.ui;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Colour-blind safe colours (docs/accessibility.md): light blue for good, yellow for soon, orange red for bad,
 * violet for information. One palette serves every kind of colour blindness: {@code SafeColorsTest} simulates
 * protanopia, deuteranopia and tritanopia and keeps every pair apart.
 *
 * <p>A theme made by {@link #apply} answers the status tokens with these colours. Many features mark the world
 * and slots with a fixed colour instead of a {@link Tone}; {@link #map} knows the shades they use for good, soon
 * and bad and gives the safe colour for each. Colours that name a thing (a red dragon, a jade vein, a rank) are
 * not in the list and stay.
 */
public final class SafeColors {
    static final int SUCCESS = 0xFF86DCFF;
    static final int WARNING = 0xFFFFE352;
    static final int DANGER = 0xFFFF5A3C;
    static final int INFO = 0xFFB070FF;

    /** The theme number that is 1 while the colours are on. */
    static final String TOKEN = "safe_colors";

    /** The fixed shades features use for a status, as {@code RRGGBB}. */
    private static final int[] GOOD = {0x35C987, 0x35CF76, 0x3ADF86, 0x43CE92, 0x47FF84, 0x4FD6A8, 0x50FA7B, 0x50FF80,
            0x52EB77, 0x53D18B, 0x53D495, 0x55DA83, 0x55EA80, 0x55FF88, 0x56DF94, 0x60D394, 0x60ED85, 0x61E493,
            0x66D9A0, 0x67E89E, 0x6EE7A0, 0x7BE87B, 0x9ECE6A};
    private static final int[] SOON = {0xE0AF68, 0xF0C541, 0xFFAC42, 0xFFB454, 0xFFBA48, 0xFFBC45, 0xFFC65A, 0xFFC870,
            0xFFCC55, 0xFFCD65, 0xFFCF55, 0xFFD35A, 0xFFD544, 0xFFDB55};
    private static final int[] BAD = {0xE0525F, 0xF25155, 0xF7768E, 0xFF3333, 0xFF4040, 0xFF4141, 0xFF4545, 0xFF4646,
            0xFF514E, 0xFF5151, 0xFF5252, 0xFF565D, 0xFF6047, 0xFF687A, 0xFF6B7A, 0xFF7A92, 0xFF8A94};
    private static final int[] NOTE = {0x6CCBFF, 0x7AA2F7, 0x7DCFFF};
    /** On a slot the game's own green, red and gold mean good, bad and soon too; in the world they name things. */
    private static final int[] SLOT_GOOD = {0x55E07A, 0x55FF55};
    private static final int[] SLOT_SOON = {0xFF9E64, 0xFFAA00, 0xFFBA28, 0xFFFF55};
    private static final int[] SLOT_BAD = {0xEF4444, 0xFF5555};

    private SafeColors() {
    }

    /** This theme with the safe status colours, or the theme itself while they are off. */
    public static Theme apply(Theme theme, boolean on) {
        if (!on || theme.safeColors()) {
            return theme;
        }
        Map<Id, Integer> colors = new LinkedHashMap<>();
        colors.put(Id.of("success"), SUCCESS);
        colors.put(Id.of("success_soft"), 0xFF14303D);
        colors.put(Id.of("warning"), WARNING);
        colors.put(Id.of("warning_soft"), 0xFF38331A);
        colors.put(Id.of("danger"), DANGER);
        colors.put(Id.of("danger_soft"), 0xFF33140E);
        colors.put(Id.of("info"), INFO);
        colors.put(Id.of("info_soft"), 0xFF22123A);
        return theme.derive(Id.of("safe_" + theme.id().value()), colors, Map.of(TOKEN, 1f));
    }

    /** A colour a feature fixed itself: the safe one when it is a status shade, else unchanged. Alpha is kept. */
    public static int map(int argb) {
        int safe = status(argb & 0xFFFFFF);
        return safe == 0 ? argb : argb & 0xFF000000 | safe & 0xFFFFFF;
    }

    /** As {@link #map}, for a tint or a text on an item slot. */
    public static int mapSlot(int argb) {
        int rgb = argb & 0xFFFFFF;
        int safe = has(SLOT_GOOD, rgb) ? SUCCESS : has(SLOT_BAD, rgb) ? DANGER : has(SLOT_SOON, rgb) ? WARNING : status(rgb);
        return safe == 0 ? argb : argb & 0xFF000000 | safe & 0xFFFFFF;
    }

    /** The colour that stands for this tone, or 0 when the tone keeps its own. */
    private static int of(Tone tone) {
        return switch (tone) {
            case SUCCESS -> SUCCESS;
            case WARNING -> WARNING;
            case DANGER -> DANGER;
            case INFO -> INFO;
            case NEUTRAL, ACCENT -> 0;
        };
    }

    /** As {@link #map(int)}, after what the feature says its own colours mean, by {@code RRGGBB}. */
    public static int map(int argb, Map<Integer, Tone> meanings) {
        Tone tone = meanings.get(argb & 0xFFFFFF);
        int safe = tone == null ? 0 : of(tone);
        return safe == 0 ? map(argb) : argb & 0xFF000000 | safe & 0xFFFFFF;
    }

    private static int status(int rgb) {
        return has(GOOD, rgb) ? SUCCESS : has(BAD, rgb) ? DANGER : has(SOON, rgb) ? WARNING : has(NOTE, rgb) ? INFO : 0;
    }

    private static boolean has(int[] sorted, int rgb) {
        return Arrays.binarySearch(sorted, rgb) >= 0;
    }

    /** The same mark in the safe colour. */
    public static Shape map(Shape shape, Map<Integer, Tone> meanings) {
        return switch (shape) {
            case Shape.Outline s -> new Shape.Outline(s.box(), map(s.argb(), meanings), s.filled(), s.throughWalls());
            case Shape.Slide s -> new Shape.Slide(s.from(), s.to(), s.startMillis(), s.millis(), map(s.argb(), meanings), s.filled());
            case Shape.Line s -> new Shape.Line(s.from(), s.to(), map(s.argb(), meanings), s.throughWalls(), s.ground());
            case Shape.Round s -> new Shape.Round(s.center(), s.radius(), map(s.argb(), meanings), s.sphere());
            case Shape.Beam s -> new Shape.Beam(s.base(), map(s.argb(), meanings));
            case Shape.Label s -> new Shape.Label(s.position(), s.text(), map(s.argb(), meanings), s.throughWalls(), s.showDistance());
            case Shape.Bar s -> new Shape.Bar(s.position(), s.fill(), map(s.argb(), meanings), s.text(), s.marked());
            case Shape.Arc s -> new Shape.Arc(s.drops(), s.reach(), map(s.argb(), meanings));
            case Shape.Guide s -> new Shape.Guide(s.to(), s.level(), map(s.argb(), meanings), s.throughWalls(), s.ground());
            case Shape.Quad s -> new Shape.Quad(s.a(), s.b(), s.c(), s.d(), map(s.argb(), meanings));
            case Shape.Ghost s -> new Shape.Ghost(s.state(), s.corners(), s.opacity(), s.boxes(), map(s.argb(), meanings));
            case Shape.Lead s -> new Shape.Lead(s.to(), map(s.argb(), meanings));
            case Shape.Icon s -> new Shape.Icon(s.itemId(), s.mark(), (Shape.Label) map(s.plain(), meanings));
            case Shape.Tag s -> new Shape.Tag(s.entityId(), s.up(), s.text(), map(s.argb(), meanings));
            case Shape.GhostHead s -> new Shape.GhostHead(s.texture(), s.corners(), s.opacity(), map(s.argb(), meanings));
        };
    }
}
