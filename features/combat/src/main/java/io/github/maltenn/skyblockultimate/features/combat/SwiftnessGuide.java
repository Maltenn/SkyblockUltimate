package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;

final class SwiftnessGuide {
    private final LinkedHashSet<Vec3> blocks = new LinkedHashSet<>();

    void update(Vec3 pos, String block) {
        if (block.equals(DojoTest.LIME)) {
            blocks.add(pos);
            if (blocks.size() > 2) blocks.removeFirst();
        } else if (!block.equals("minecraft:orange_wool") && !block.equals("minecraft:red_wool")) blocks.remove(pos);
    }

    List<Shape> shapes() {
        var out = new ArrayList<Shape>();
        for (var pos : blocks) {
            boolean newest = pos.equals(blocks.getLast());
            out.add(new Shape.Outline(new Box(pos, pos.add(1, 1, 1)), newest ? 0x9850ff80 : 0xff91cfff, newest, false));
        }
        return out;
    }
}
