package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.ArrayList;
import java.util.List;

final class SnakeMarks {
    private record Mark(SnakeChain snake, int revision, SnakeChain.State state, boolean enclosed,
                        boolean aim, boolean mine, boolean soon) {}
    private static final int SOON = 0xFFFFA040;
    static final int HEAD_MILLIS = 200, TAIL_MILLIS = 300;
    private final WorldShapes.Handle handle;
    private List<Mark> drawn = List.of();

    SnakeMarks(WorldShapes.Handle handle) {
        this.handle = handle;
        handle.meaning(SOON, Tone.WARNING);
    }

    void update(List<SnakeChain> nearby, long limit, boolean aim, boolean mine, long now, long median) {
        var next = new ArrayList<Mark>();
        for (var s : nearby) {
            if (next.size() >= limit) break;
            boolean soon = aim && mine && median > 0 && s.calm()
                    && s.elapsed(now) * 10 >= median * 7;
            next.add(new Mark(s, s.revision, s.state, s.enclosed, aim, mine, soon));
        }
        if (next.equals(drawn)) return;
        drawn = next;
        var shapes = new ArrayList<Shape>();
        // Only the first snake has its words beside it. The colour alone says how the others are.
        var words = new ArrayList<Shape.Label>();
        for (Mark m : drawn) {
            var s = m.snake;
            boolean calm = s.calm();
            int color = s.color();
            boolean tail = m.mine && calm, aimed = m.aim && !s.seenOnly && (!tail || s.size() > 1);
            for (int i = 0; i < Math.min(48, s.size()); i++) {
                if (i == 0) head(shapes, s, color, aimed);
                else if (!tail || i < s.size() - 1) outline(shapes, s.cells.get(i).point(), color);
            }
            if (tail) tail(shapes, s, m.soon ? SOON : color);
            if (m != drawn.getFirst()) {
                label(words, s.head(), s.label());
                continue;
            }
            if (tail) label(shapes, s.tail(), m.soon ? "Break · switch soon" : "Break · " + s.size() + " left");
            if (!tail || (m.aim && s.size() > 1)) {
                String text = s.seenOnly ? "Snake head" : s.enclosed ? s.label() : calm ? "Calm" : m.aim ? "Aim pungi" : s.label();
                label(shapes, s.head(), text);
            }
        }
        handle.set(shapes, words);
    }

    /** The new head slides out of the block behind it. */
    private static void head(List<Shape> out, SnakeChain s, int color, boolean filled) {
        Vec3 from = s.size() > 1 ? s.cells.get(1).point() : s.head();
        slide(out, from, s.head(), s.lastMove, HEAD_MILLIS, color, filled);
    }

    /** After a break the mark slides from the broken block to the next one. */
    private static void tail(List<Shape> out, SnakeChain s, int color) {
        slide(out, s.oldTail == null ? s.tail() : s.oldTail, s.tail(), s.tailMoved, TAIL_MILLIS, color, true);
    }

    private static void slide(List<Shape> out, Vec3 from, Vec3 to, long since, int millis, int color, boolean filled) {
        // A scanned gap is no single step.
        if (from.equals(to) || from.distanceTo(to) > 1.75) out.add(new Shape.Outline(cube(to), color, filled, false));
        else out.add(new Shape.Slide(cube(from), cube(to), since, millis, color, filled));
    }

    private static Box cube(Vec3 p) { return new Box(p, p.add(1, 1, 1)); }

    private static void outline(List<Shape> out, Vec3 p, int color) {
        out.add(new Shape.Outline(cube(p), color, false, false));
    }

    private static void label(List<? super Shape.Label> out, Vec3 p, String text) {
        out.add(new Shape.Label(p.add(.5, 1.3, .5), text, 0xFFFFFFFF, false, false));
    }
}
