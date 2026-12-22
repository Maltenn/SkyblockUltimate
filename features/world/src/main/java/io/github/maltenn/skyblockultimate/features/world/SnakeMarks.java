package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.ArrayList;
import java.util.List;

final class SnakeMarks {
    private record Mark(SnakeChain snake, int revision, SnakeChain.State state,
                        boolean aim, boolean mine, boolean soon) {}
    private final WorldShapes.Handle handle;
    private List<Mark> drawn = List.of();

    SnakeMarks(WorldShapes.Handle handle) { this.handle = handle; }

    void update(List<SnakeChain> nearby, long limit, boolean aim, boolean mine, long now, long median) {
        var next = new ArrayList<Mark>();
        for (var s : nearby) {
            if (next.size() >= limit) break;
            boolean soon = aim && mine && median > 0 && s.state == SnakeChain.State.CALM
                    && s.elapsed(now) * 10 >= median * 7;
            next.add(new Mark(s, s.revision, s.state, aim, mine, soon));
        }
        if (next.equals(drawn)) return;
        drawn = next;
        var shapes = new ArrayList<Shape>();
        for (Mark m : drawn) {
            var s = m.snake;
            boolean calm = m.state == SnakeChain.State.CALM;
            int color = m.state.color;
            for (int i = 0; i < Math.min(48, s.size()); i++)
                outline(shapes, s.cells.get(i).point(), color, false);
            boolean tail = m.mine && calm;
            if (m.aim && !s.seenOnly && (!tail || s.size() > 1)) outline(shapes, s.head(), color, true);
            if (tail) outline(shapes, s.tail(), m.soon ? 0xFFFFA040 : color, true);
            if (m != drawn.getFirst()) continue;
            if (tail) label(shapes, s.tail(), m.soon ? "Break · switch soon" : "Break · " + s.size() + " left");
            if (!tail || (m.aim && s.size() > 1)) {
                String text = s.seenOnly ? "Snake head" : calm ? "Calm" : m.aim ? "Aim pungi" : m.state.label;
                label(shapes, s.head(), text);
            }
        }
        handle.set(shapes);
    }

    private static void outline(List<Shape> out, Vec3 p, int color, boolean filled) {
        out.add(new Shape.Outline(new Box(p, p.add(1, 1, 1)), color, filled, false));
    }

    private static void label(List<Shape> out, Vec3 p, String text) {
        out.add(new Shape.Label(p.add(.5, 1.3, .5), text, 0xFFFFFFFF, false, false));
    }
}
