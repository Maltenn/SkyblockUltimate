package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;

final class RoomMarkShapes {
    record Options(boolean placed, boolean secrets, boolean labels, boolean hideTaken, int range) {}

    static List<Shape> draw(List<RoomMark> marks, RoomFrame frame, Vec3 feet, Options options,
                            Set<RoomMark.Spot> taken, boolean green) {
        var result = new ArrayList<Shape>();
        for (var m : marks) {
            if (m.learned()) {
                if (!options.secrets || !m.known() || green || (options.hideTaken && taken.contains(m.spot()))) continue;
            } else if (!options.placed) continue;
            Vec3 block = frame.toWorld(m.position());
            Vec3 centre = block.add(.5, .5, .5);
            if (centre.distanceTo(feet) > options.range) continue;
            int color = switch (m.kind()) {
                case "chest" -> 0xff659fff;
                case "essence" -> 0xffb48bff;
                case "lever" -> 0xff868aff;
                case "item" -> 0xff73caff;
                case "bat" -> 0xffce9aff;
                default -> 0xff537fff;
            };
            double inset = m.approximate() ? .2 : 0;
            result.add(new Shape.Outline(new Box(block.add(inset, inset, inset),
                    block.add(1 - inset, 1 - inset, 1 - inset)), color, false, false));
            if (!options.labels) continue;
            String label = m.label();
            if (label.isEmpty() && m.learned())
                label = Character.toUpperCase(m.kind().charAt(0)) + m.kind().substring(1);
            if (!label.isEmpty()) result.add(new Shape.Label(centre.add(0, .75, 0), label, color, false, false));
        }
        return List.copyOf(result);
    }
}
