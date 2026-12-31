package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import java.util.function.Predicate;

final class RoomMarkShapes {
    /** As far as Etherwarp reaches with every tuner. */
    private static final int WARP_RANGE = 61;

    /** @param warping an Etherwarp item is ready to use, so the spots to land on stand out */
    record Options(boolean placed, boolean secrets, boolean labels, boolean hideTaken, int range, boolean warping) {}

    static List<Shape> draw(List<RoomMark> marks, RoomFrame frame, Vec3 feet, Options options,
                            Set<RoomMark.Spot> taken, boolean green, Predicate<RoomMark> packOn, RoomRoute.Step lead) {
        var result = new ArrayList<Shape>();
        var placed = new HashSet<RoomMark.Spot>();
        if (options.placed) for (var m : marks) if (!m.learned() && packOn.test(m)) placed.add(m.spot());
        for (var m : marks) {
            boolean done = green || taken.contains(m.spot());
            if (m.learned()) {
                if (lead != null && lead.kind().equals(m.kind())
                        && lead.position().distanceTo(m.position()) <= RoomMarkBook.reach(m.kind())) continue;
                // A placed mark of the same secret already shows it.
                if (!options.secrets || !m.known() || green || options.hideTaken && done || placed.contains(m.spot())) continue;
            } else if (!placed.contains(m.spot()) || m.secret() && options.hideTaken && done) continue;
            Vec3 block = frame.toWorld(m.position());
            Vec3 centre = block.add(.5, .5, .5);
            boolean target = m.warp() && options.warping;
            if (centre.distanceTo(feet) > (target ? Math.max(WARP_RANGE, options.range) : options.range)) continue;
            int color = m.look().rgb() < 0 ? RoomMarkLook.kindColor(m.kind()) : 0xff000000 | m.look().rgb();
            String shape = target ? "box" : !m.look().shape().isEmpty() ? m.look().shape() : m.warp() ? "flat" : "edges";
            String size = target ? "normal" : !m.look().size().isEmpty() ? m.look().size() : m.warp() ? "small" : "normal";
            if (!shape.equals("name")) result.add(new Shape.Outline(box(block, shape, size, m), color, !shape.equals("edges"), false));
            if (shape.equals("name") || target || !m.warp() && (options.labels || !m.learned() && !m.label().isEmpty())) {
                String label = m.label().isEmpty() && (!m.kind().equals("mark") || shape.equals("name"))
                        ? RoomMark.kindName(m.kind()) : m.label();
                if (!label.isEmpty()) result.add(new Shape.Label(centre.add(0, shape.equals("name") ? 0 : target ? 1.1 : .75, 0), label, color, false, target));
            }
        }
        return List.copyOf(result);
    }

    /** The small sizes reach the block's top face, so they also show on a solid block. */
    private static Box box(Vec3 block, String shape, String size, RoomMark m) {
        double width = switch (size) {
            case "small" -> .5;
            case "large" -> 1.5;
            default -> m.approximate() && m.look().size().isEmpty() ? .6 : 1;
        };
        double side = (1 - width) / 2;
        if (shape.equals("flat")) return new Box(block.add(side, 1.01, side), block.add(1 - side, 1.06, 1 - side));
        double low = size.equals("small") ? .51 : side, high = size.equals("small") ? 1.01 : 1 - side;
        return new Box(block.add(side, low, side), block.add(1 - side, high, 1 - side));
    }
}
