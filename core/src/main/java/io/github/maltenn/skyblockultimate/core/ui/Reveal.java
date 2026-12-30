package io.github.maltenn.skyblockultimate.core.ui;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.core.ui.anim.Easing;

/**
 * A new drop shown off (round 18): a party with confetti in the item's own colours, or two stone doors that slide
 * apart. Both end with the item flying into its slot of the collection. Drawn from the time since it began, like
 * {@link Landing}, and never outside their own box.
 */
final class Reveal {
    private static final float W = Element.Reveal.WIDTH;
    private static final float H = Element.Reveal.HEIGHT;
    /** How long a scene without an end of its own is taken to move. */
    static final double LONGEST = 20_000;
    private static final float ICON = 32;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int BLACK = 0xFF000000;

    // The door: a frame of stone around an opening, and what of each half still shows when it is open.
    private static final float SIDE = 8;
    private static final float LINTEL = 8;
    private static final float SILL = 5;
    static final float HALF = (W - 2 * SIDE) / 2;
    private static final float TALL = H - LINTEL - SILL;
    static final float REST = 12;
    private static final float TRAVEL = HALF - REST;

    // The times of the door, in milliseconds.
    private static final double GLOW_AT = 140;
    static final double SLIDE_AT = 440;
    private static final double SLIDE_MS = 820;
    static final double OPEN_AT = SLIDE_AT + SLIDE_MS;
    static final double SHUT_MS = 480;
    /** Shut this long before the card goes. */
    private static final double SHUT_REST = 260;
    private static final Easing HEAVY = Easing.cubicBezier(0.62f, 0, 0.28f, 1);
    private static final Easing FALL_SHUT = Easing.cubicBezier(0.6f, 0, 0.9f, 0.5f);
    private static final Easing POP = Easing.cubicBezier(0.2f, 1.5f, 0.4f, 1);
    private static final int WARM = 0xFFFFD58A;
    private static final int GLARE = 0xFFFFF3D6;

    /** How the item comes. */
    enum Style { CHIPS, BLOCKS, CLEAN }

    /** Being chosen: the game test films each. */
    private static Style style(RevealPlan plan) {
        String wanted = System.getProperty("sbu.dropStyle", "");
        for (Style style : Style.values()) {
            if (style.name().equalsIgnoreCase(wanted)) {
                return style;
            }
        }
        return Style.CHIPS;
    }

    private Reveal() {
    }

    /** @param elapsed milliseconds since it began, {@link Landing#DONE} for the still picture */
    static void paint(Painter out, RevealPlan plan, float x, float y, double elapsed) {
        // Inside a transform nothing here counts as the card's own edge while the card grows.
        out.pushTransform(x, y, 1);
        out.pushClip(0, 0, W, H);
        boolean still = elapsed == Landing.DONE;
        if (plan.scene() == Element.Reveal.Scene.DOOR) {
            door(out, plan, elapsed, still);
        } else {
            party(out, plan, elapsed, still);
        }
        out.popClip();
        out.popTransform();
    }

    private static float part(double elapsed, double from, double ms) {
        return (float) Math.clamp((elapsed - from) / ms, 0, 1);
    }

    // ---- party --------------------------------------------------------------------------------------------------

    private static void party(Painter out, RevealPlan plan, double elapsed, boolean still) {
        double leaves = plan.millis() > 0 ? plan.millis() - 260 : Double.MAX_VALUE;
        float there = still ? 1 : 1 - part(elapsed, leaves, 240);
        float here = still ? 1 : POP.apply(part(elapsed, 60, 420));
        float grown = still ? 1 : Easing.EASE_OUT.apply(part(elapsed, 0, 380)) * there;
        float cx = W / 2;
        float cy = 3 + ICON / 2;
        int bright = Colors.mix(plan.rgb(), WHITE, 0.35f);
        // A dark band that fades out to both sides brings its own ground, so it looks the same before any sky.
        float wide = 108 * grown;
        int ground = Colors.withAlpha(Colors.mix(0xFF05061A, plan.rgb(), 0.08f), Math.round(0xC4 * grown));
        int none = Colors.withAlpha(ground, 0);
        int thin = Colors.withAlpha(ground, Math.round(0x9C * grown));
        out.fillHorizontalGradient(cx - wide, 2, wide, H - 4, 0, none, thin, 0.45f, ground);
        out.fillHorizontalGradient(cx, 2, wide, H - 4, 0, ground, thin, 0.55f, none);
        int rule = Colors.withAlpha(bright, Math.round(0xE0 * grown));
        for (float y : new float[] {1, H - 2}) {
            out.fillHorizontalGradient(cx - wide, y, wide, 1, 0, Colors.withAlpha(bright, 0), Colors.withAlpha(rule, (rule >>> 24) / 2), 0.5f, rule);
            out.fillHorizontalGradient(cx, y, wide, 1, 0, rule, Colors.withAlpha(rule, (rule >>> 24) / 2), 0.5f, Colors.withAlpha(bright, 0));
        }
        double slots = slotsAt(plan);
        double into = still ? -1 : elapsed - slots;
        Style style = style(plan);
        if (style == Style.CHIPS && there >= 1) {
            chips(out, plan, still ? 60_000 : elapsed - 60 - DROP_MS, into, cx, cy, 92, H - 2);
        }
        float dip = style == Style.CHIPS && !still ? dropped(elapsed - 60) : 0;
        float size = ICON * (style == Style.CHIPS ? 1 : here) * (0.4f + 0.6f * there);
        if (into >= 0) {
            slots(out, plan, into, cx, cy, there);
        } else if (style == Style.BLOCKS && !still && elapsed < 200 + STACK_MS) {
            stack(out, plan, elapsed - 200, cx - ICON / 2, cy - ICON / 2);
        } else if (size >= 2 && there > 0.05f) {
            out.item(plan.item(), cx - size / 2, cy - size / 2 + dip, size);
        }
        out.layer();
        if (into >= 0) {
            told(out, plan, into, bright, 0xFFE8EAFF, there);
            return;
        }
        // The name comes down on its place, from large to its size.
        double words = 420;
        float named = still ? 1 : part(elapsed, words, 260);
        if (named > 0) {
            float half = plan.titleStyle().size() * 0.4f;
            words(out, plan.title(), plan.titleWidth(), plan.titleBase() + half, -half, plan.titleStyle(), bright,
                    named * there, 1 + 0.55f * (1 - Easing.EASE_OUT.apply(named)));
        }
        float told = still ? 1 : part(elapsed, words + 240, 220);
        words(out, plan.line(), plan.lineWidth(), plan.lineBase() + 3 * (1 - told), 0, plan.lineStyle(), 0xFFE8EAFF,
                told * there, 1);
    }

    /** Pieces of the item's own picture, or plain ones in its colours. */
    private static int[][] looks(Painter out, RevealPlan plan) {
        int[][] looks = out.fragments(plan.item());
        return looks.length > 0 ? looks : Fragments.stone(plan.rgb(), 0xFFFFFFFF, 0xFF000000);
    }

    private static final double DROP_MS = 250;

    /** How far above its place the item still is, {@code elapsed} milliseconds after it was let go; it gives a little as it hits. */
    private static float dropped(double elapsed) {
        float fell = part(elapsed, 0, DROP_MS);
        return -(ICON + LINTEL) * (1 - fell * fell) + 2.5f * (float) Math.sin(Math.PI * part(elapsed, DROP_MS, 150));
    }

    /** What the blow knocks off lies on the floor, until the item takes it along into its slot. */
    private static void chips(Painter out, RevealPlan plan, double elapsed, double into, float cx, float cy, float reach, float floor) {
        int count = plan.slots().size();
        float slotX = cx - (count * PITCH - 2) / 2f + plan.at() * PITCH + SLOT / 2;
        Chips.paint(out, looks(out, plan), 16, elapsed, cx, cy + 4, reach, 15, floor, 5, into - FLY_AT + 60, FLY_MS, slotX, ROW + SLOT / 2);
    }

    // ---- built from its own blocks ------------------------------------------------------------------------------

    private static final int TILES = 8;
    private static final double TILE_FALLS = 170;
    static final double STACK_MS = 7 * 52 + 4 * 14 + 40 + TILE_FALLS;

    /** The item's picture falls into place block by block, the lowest row first. */
    private static void stack(Painter out, RevealPlan plan, double elapsed, float x, float y) {
        float side = ICON / TILES;
        for (int i = 0; i < TILES * TILES; i++) {
            int column = i % TILES;
            int row = i / TILES;
            double began = (TILES - 1 - row) * 52 + Math.abs(column - 3.5) * 14 - 7 + 40 * Confetti.chance(i, 77);
            float fell = part(elapsed, began, TILE_FALLS);
            if (fell <= 0) {
                continue;
            }
            float above = (y + row * side + side) * (1 - fell * fell);
            out.pushClip(x + column * side, y + row * side - above, side, side);
            out.item(plan.item(), x, y - above, ICON);
            out.popClip();
        }
    }

    /** One centred line, {@code inner} from {@code y}, around which it is scaled. */
    private static void words(Painter out, String text, float width, float y, float inner, TextStyle style, int color,
            float opacity, float scale) {
        if (text.isEmpty() || opacity < 0.04f) {
            return;
        }
        int faded = Colors.scaleAlpha(color, opacity);
        if (scale == 1) {
            out.text(text, Math.round((W - width) / 2), y + inner, style, faded, TextShadow.OUTLINE);
            return;
        }
        out.pushTransform(W / 2, y, scale);
        out.text(text, -width / 2, inner, style, faded, TextShadow.OUTLINE);
        out.popTransform();
    }

    // ---- into the slot ------------------------------------------------------------------------------------------

    /** From the first slot to the item at rest in its own, and how long the full row still stands. */
    private static final double SLOTS_MS = 1650;
    /** The words go, the slots come, the item leaves its place and lands. */
    private static final double FLY_AT = 200;
    static final double FLY_MS = 380;
    private static final float SLOT = 18;
    private static final float PITCH = 20;
    static final float ROW = 52;
    private static final Easing FLY = Easing.cubicBezier(0.55f, -0.25f, 0.85f, 0.6f);

    /** When the slots take the place of the words: just before the end, or never when there is none or no time for it. */
    static double slotsAt(RevealPlan plan) {
        if (plan.slots().isEmpty() || plan.millis() <= 0) {
            return Double.MAX_VALUE;
        }
        boolean door = plan.scene() == Element.Reveal.Scene.DOOR;
        double at = (door ? shutsAt(plan.millis()) : plan.millis() - 260) - SLOTS_MS;
        return at < (door ? OPEN_AT : 700) + 300 ? Double.MAX_VALUE : at;
    }

    /** The row of the collection, and the item on its way from {@code cx}, {@code cy} into it. */
    private static void slots(Painter out, RevealPlan plan, double into, float cx, float cy, float there) {
        int count = plan.slots().size();
        float left = Math.round(cx - (count * PITCH - 2) / 2);
        double landed = into - FLY_AT - FLY_MS;
        for (int i = 0; i < count; i++) {
            float seen = Easing.EASE_OUT.apply(part(into, 40 + 25 * Math.abs(i - plan.at()), 160)) * there;
            if (seen <= 0.05f) {
                continue;
            }
            Element.Reveal.Slot each = plan.slots().get(i);
            // The row takes the blow: the slot gives, and those beside it hop, the nearest first and highest.
            int far = Math.abs(i - plan.at());
            float hop = far == 0 ? 2 * (float) Math.sin(Math.PI * part(landed, 0, 130))
                    : -Math.max(0, 4 - far) * (float) Math.sin(Math.PI * part(landed, 20 + 34 * far, 170));
            out.pushTransform(left + i * PITCH, Math.round((ROW + 6 * (1 - seen) + hop) * 2) / 2f, 1);
            if (i == plan.at()) {
                Landing.slot(out, SLOT, Colors.scaleAlpha(plan.rgb(), seen), landed >= 0);
            } else {
                out.fillRect(0, 0, SLOT, SLOT, 0, Colors.withAlpha(0xFF0B0C1D, Math.round(0xC8 * seen)));
                out.strokeRect(0, 0, SLOT, SLOT, 1, 0, Colors.withAlpha(WHITE, Math.round(0x24 * seen)));
                out.item(each.itemId(), 1, 1, SLOT - 2, (each.filled() ? 1 : 0.3f) * seen);
            }
            out.popTransform();
        }
        float way = FLY.apply(part(into, FLY_AT, FLY_MS));
        float slotX = left + plan.at() * PITCH + SLOT / 2;
        float across = Easing.EASE_IN.apply(part(into, FLY_AT, FLY_MS));
        float size = ICON + (SLOT - 2 - ICON) * Math.clamp(way, 0, 1);
        float x = cx + (slotX - cx) * across;
        float y = Math.max(cy - 3, cy + (ROW + SLOT / 2 - cy) * way);
        if (there > 0.05f) {
            out.item(plan.item(), x - size / 2, y - size / 2, size, there);
        }
        if (landed >= 0 && there >= 1) {
            out.pushTransform(slotX - SLOT / 2, ROW, 1);
            Landing.lit(out, SLOT, plan.rgb(), landed);
            out.popTransform();
        }
    }

    /** The words leave for the slots, and come back over them once the item has landed. */
    private static void told(Painter out, RevealPlan plan, double into, int name, int line, float there) {
        float gone = 1 - part(into, 0, 150);
        float back = part(into, FLY_AT + FLY_MS + 40, 200);
        float up = gone > 0 ? 0 : plan.scene() == Element.Reveal.Scene.DOOR ? -20 : -24;
        float seen = Math.max(gone, back) * there;
        float rise = gone > 0 ? 0 : 3 * (1 - back);
        words(out, plan.title(), plan.titleWidth(), plan.titleBase() + up + rise, 0, plan.titleStyle(), name, seen, 1);
        words(out, plan.line(), plan.lineWidth(), plan.lineBase() + up + rise, 0, plan.lineStyle(), line, seen, 1);
    }

    // ---- door ---------------------------------------------------------------------------------------------------

    /** When a door that leaves begins to shut. */
    static double shutsAt(double millis) {
        return millis <= 0 ? Double.MAX_VALUE : Math.max(OPEN_AT + 350, millis - SHUT_REST - SHUT_MS);
    }

    /** How far each half has slid, 0 shut to 1 open. */
    static float open(double elapsed, double millis) {
        double shuts = shutsAt(millis);
        return elapsed >= shuts ? 1 - FALL_SHUT.apply(part(elapsed, shuts, SHUT_MS))
                : HEAVY.apply(part(elapsed, SLIDE_AT, SLIDE_MS));
    }

    private static void door(Painter out, RevealPlan plan, double elapsed, boolean still) {
        RevealPlan.Stone stone = plan.stone();
        double shuts = shutsAt(plan.millis());
        float open = still ? 1 : open(elapsed, plan.millis());
        float shift = open * TRAVEL;
        if (!still && elapsed < SLIDE_AT && elapsed > SLIDE_AT - 170) {
            shift = 0.4f + 0.4f * (float) Math.sin(elapsed / 9); // it stirs before it gives way
        } else if (!still && elapsed >= OPEN_AT && elapsed < OPEN_AT + 180) {
            shift -= 2 * (float) Math.sin(Math.PI * part(elapsed, OPEN_AT, 180)); // and rebounds from the wall
        }
        if (stone.pixel()) {
            shift = Math.round(shift * 2) / 2f;
        }
        float middle = W / 2;
        float glow = still ? 1 : part(elapsed, GLOW_AT, 320) * (1 - part(elapsed, shuts + SHUT_MS * 0.5, SHUT_MS * 0.6));
        out.fillRect(SIDE, LINTEL, 2 * HALF, TALL, 0, 0xFF0B0710);
        if (shift > 0) {
            // Everything behind the door is cut to the gap, so nothing of it can lie over the stone.
            out.pushClip(middle - shift, LINTEL, 2 * shift, TALL);
            behind(out, plan, elapsed, still);
            out.popClip();
        }
        out.layer();
        out.pushClip(SIDE, LINTEL, 2 * HALF, TALL);
        half(out, plan, SIDE - shift, true, glow);
        half(out, plan, middle + shift, false, glow);
        if (glow > 0) {
            light(out, middle, shift, glow, open);
        }
        out.popClip();
        frame(out, plan, glow);
        if (shift > 0) {
            out.fillRect(middle - shift, H - SILL, 2 * shift, 1, 0, Colors.withAlpha(WARM, Math.round(0xA0 * glow)));
        }
    }

    private static final double STACK_AT = SLIDE_AT + 260;
    private static final double FALLS_AT = SLIDE_AT + 480;

    private static void behind(Painter out, RevealPlan plan, double elapsed, boolean still) {
        float cx = W / 2;
        float cy = LINTEL + 1 + ICON / 2;
        out.fillGradient(SIDE, LINTEL, 2 * HALF, TALL, 0, 0xFF3A2412, 0xFF5A3816, 0.55f, 0xFF24140C);
        // A lit room: brightest at its back wall, and a plain floor the item stands over.
        out.fillGradient(SIDE, LINTEL, 2 * HALF, TALL * 0.62f, 0, 0x30FFD58A, 0x58FFC878, 0.6f, 0x00FFC878);
        out.radialLight(cx, cy, 70, 34, 0x70FFD9A0);
        float seen = still ? 1 : Easing.EASE_OUT.apply(part(elapsed, SLIDE_AT + 120, 620));
        float size = ICON * (0.7f + 0.3f * seen);
        double into = still ? -1 : elapsed - slotsAt(plan);
        Style style = style(plan);
        if (style == Style.CHIPS) {
            chips(out, plan, still ? 60_000 : elapsed - FALLS_AT - DROP_MS, into, cx, cy, 78, LINTEL + TALL);
        }
        if (style == Style.BLOCKS && !still && elapsed < STACK_AT + STACK_MS) {
            stack(out, plan, elapsed - STACK_AT, cx - ICON / 2, cy - ICON / 2);
        } else if (into < 0) {
            boolean falls = style == Style.CHIPS && !still;
            float at = falls ? dropped(elapsed - FALLS_AT) : 6 * (1 - seen);
            out.item(plan.item(), cx - (falls ? ICON : size) / 2, cy - (falls ? ICON : size) / 2 + at, falls ? ICON : size);
        }
        // Shade under the words: light text on light would be lost.
        out.fillGradient(SIDE, LINTEL + TALL - 32, 2 * HALF, 32, 0, 0x00160A06, 0xA0160A06, 0.35f, 0xD0160A06);
        if (into >= 0) {
            slots(out, plan, into, cx, cy, 1);
        }
        int bright = Colors.mix(plan.rgb(), WHITE, 0.45f);
        if (into >= 0) {
            told(out, plan, into, bright, 0xFFFFF1DC, 1);
            return;
        }
        float named = still ? 1 : part(elapsed, OPEN_AT - 260, 240);
        words(out, plan.title(), plan.titleWidth(), plan.titleBase() + 4 * (1 - named), 0, plan.titleStyle(), bright, named, 1);
        float told = still ? 1 : part(elapsed, OPEN_AT - 90, 240);
        words(out, plan.line(), plan.lineWidth(), plan.lineBase() + 3 * (1 - told), 0, plan.lineStyle(), 0xFFFFF1DC, told, 1);
    }

    /** The rows of one half, from the outer side in; the seams of one row never meet those of the next. */
    private static final float[][] BLOCKS = {{36, 36, 36}, {18, 36, 36, 18}, {36, 36, 36}};
    private static final float[] ROWS = {22, 23, 22};
    /** The frame of a half at the side where the two meet. */
    private static final float STILE = 4;
    private static final int GEM = 13;

    private static void half(Painter out, RevealPlan plan, float x, boolean left, float glow) {
        RevealPlan.Stone stone = plan.stone();
        out.fillRect(x, LINTEL, HALF, TALL, 0, stone.joint());
        float y = LINTEL;
        for (int row = 0; row < ROWS.length; row++) {
            float at = 0;
            for (int i = 0; i < BLOCKS[row].length; i++) {
                float wide = BLOCKS[row][i];
                float bx = left ? x + at : x + HALF - at - wide;
                if (bx + wide > SIDE && bx < W - SIDE) {
                    block(out, stone, bx, y, wide - 1, ROWS[row] - 1, row * 7 + i + (left ? 0 : 40));
                }
                at += wide;
            }
            y += ROWS[row];
        }
        if (stone.grain() > 0) {
            out.grain(x, LINTEL, HALF, TALL, 0, stone.grain());
        }
        band(out, stone, x, LINTEL + 8, left);
        band(out, stone, x, LINTEL + TALL - 14, left);
        float edge = left ? x + HALF - STILE : x;
        out.fillRect(edge, LINTEL, STILE, TALL, 0, stone.metal());
        out.fillRect(left ? edge : edge + STILE - 1, LINTEL, 1, TALL, 0, stone.light());
        out.fillRect(left ? edge + STILE - 1 : edge, LINTEL, 1, TALL, 0, stone.outline());
        gem(out, plan, left ? x + HALF : x, left, glow);
    }

    private static void block(Painter out, RevealPlan.Stone stone, float x, float y, float w, float h, int seed) {
        float shade = (Confetti.chance(seed, 21) - 0.5f) * 0.22f;
        int face = shade < 0 ? Colors.mix(stone.face(), BLACK, -shade) : Colors.mix(stone.face(), WHITE, shade * 0.6f);
        if (stone.shaded()) {
            out.fillGradient(x, y, w, h, 0, Colors.mix(face, WHITE, 0.08f), face, 0.4f, Colors.mix(face, stone.joint(), 0.38f));
        } else {
            out.fillRect(x, y, w, h, 0, face);
        }
        Surfaces.bevel(out, x, y, w, h, false, stone.light(), stone.dark());
        int marks = h < 8 || w < 8 ? 0 : Math.round(w / 6);
        for (int i = 0; i < marks; i++) {
            float mx = x + 2 + (float) Math.floor(Confetti.chance(seed * 9 + i, 22) * (w - 6));
            float my = y + 2 + (float) Math.floor(Confetti.chance(seed * 9 + i, 23) * (h - 5));
            boolean pit = i % 3 != 2;
            out.fillRect(mx, my, 1 + i % 2, 1, 0, Colors.scaleAlpha(pit ? stone.dark() : stone.light(), 0.75f));
        }
    }

    /** An iron band with its rivets. */
    private static void band(Painter out, RevealPlan.Stone stone, float x, float y, boolean left) {
        out.fillRect(x, y - 1, HALF, 8, 0, Colors.withAlpha(stone.outline(), 0xB0));
        out.fillRect(x, y, HALF, 6, 0, stone.metal());
        out.fillRect(x, y, HALF, 1, 0, stone.light());
        out.fillRect(x, y + 5, HALF, 1, 0, stone.dark());
        for (int i = 0; i < 5; i++) {
            float at = 10 + i * 20;
            float rx = left ? x + at : x + HALF - at - 2;
            out.fillRect(rx, y + 2, 2, 2, 0, Colors.mix(stone.metal(), WHITE, 0.42f));
            out.fillRect(rx, y + 4, 2, 1, 0, stone.dark());
        }
    }

    /** Half of the gem that closes the door, in the colour of the drop's rarity; it lights up before the door opens. */
    private static void gem(Painter out, RevealPlan plan, float x, boolean left, float glow) {
        float cy = LINTEL + (float) Math.floor(TALL / 2);
        int body = Colors.mix(Colors.mix(plan.rgb(), BLACK, 0.5f), Colors.mix(plan.rgb(), WHITE, 0.2f), glow);
        for (int ring = 0; ring < 3; ring++) {
            int size = GEM - ring * 2 - (ring == 2 ? 2 : 0);
            int color = ring == 0 ? plan.stone().outline() : ring == 1 ? body : Colors.mix(body, WHITE, 0.2f + 0.4f * glow);
            for (int step = 0; step < size; step++) {
                float wide = size - step;
                float gx = left ? x - wide : x;
                out.fillRect(gx, cy - step - 1, wide, 1, 0, ring == 1 ? Colors.mix(color, WHITE, 0.18f) : color);
                out.fillRect(gx, cy + step, wide, 1, 0, ring == 1 ? Colors.mix(color, BLACK, 0.18f) : color);
            }
        }
    }

    /** The light that comes through: a line where the halves meet, then a shine on their edges. */
    private static void light(Painter out, float middle, float shift, float glow, float open) {
        if (open < 0.5f) {
            out.radialLight(middle, LINTEL + TALL / 2, 10 + 26 * glow, TALL * 0.75f,
                    Colors.withAlpha(WARM, Math.round(0xC0 * glow * (1 - 2 * open))));
        }
        int line = Colors.withAlpha(GLARE, Math.round(0xE0 * glow));
        if (shift < 1) {
            float wide = 0.5f + 1.5f * glow;
            out.fillRect(middle - wide / 2, LINTEL, wide, TALL, 0, line);
            return;
        }
        int near = Colors.withAlpha(WARM, Math.round(0x80 * glow));
        int gone = Colors.withAlpha(WARM, 0);
        int between = Colors.mix(gone, near, 0.35f);
        out.fillRect(middle - shift - 1, LINTEL, 1, TALL, 0, line);
        out.fillHorizontalGradient(middle - shift - 1 - REST, LINTEL, REST, TALL, 0, gone, between, 0.6f, near);
        out.fillRect(middle + shift, LINTEL, 1, TALL, 0, line);
        out.fillHorizontalGradient(middle + shift + 1, LINTEL, REST, TALL, 0, near, between, 0.4f, gone);
    }

    private static void frame(Painter out, RevealPlan plan, float glow) {
        RevealPlan.Stone stone = plan.stone();
        RevealPlan.Stone wall = new RevealPlan.Stone(Colors.mix(stone.face(), stone.joint(), 0.45f), stone.light(),
                stone.dark(), stone.joint(), stone.metal(), stone.outline(), stone.shaded(), stone.pixel(), 0);
        bar(out, stone, 0, 0, SIDE, H);
        bar(out, stone, W - SIDE, 0, SIDE, H);
        bar(out, stone, 0, 0, W, LINTEL);
        bar(out, stone, 0, H - SILL, W, SILL);
        float tall = (H - 1) / 4;
        for (int i = 0; i < 4; i++) {
            block(out, wall, 1, 1 + i * tall, SIDE - 2, tall - 1, 80 + i);
            block(out, wall, W - SIDE + 1, 1 + i * tall, SIDE - 2, tall - 1, 90 + i);
        }
        float wide = 2 * HALF / 6;
        for (int i = 0; i < 6; i++) {
            block(out, wall, SIDE + i * wide, 1, wide - 1, LINTEL - 2, 100 + i);
            block(out, wall, SIDE + i * wide, H - SILL + 1, wide - 1, SILL - 2, 110 + i);
        }
        // The keystone carries the colour of the rarity.
        int gem = Colors.mix(Colors.mix(plan.rgb(), BLACK, 0.45f), Colors.mix(plan.rgb(), WHITE, 0.25f), glow);
        bar(out, stone, W / 2 - 13, 0, 26, LINTEL + 2);
        block(out, stone, W / 2 - 12, 1, 24, LINTEL, 120);
        bar(out, stone, W / 2 - 4, 2, 8, 6);
        out.fillRect(W / 2 - 3, 3, 6, 4, 0, gem);
        out.fillRect(W / 2 - 3, 3, 6, 1, 0, Colors.mix(gem, WHITE, 0.45f));
    }

    private static void bar(Painter out, RevealPlan.Stone stone, float x, float y, float w, float h) {
        out.fillRect(x, y, w, h, 0, stone.outline());
    }
}
