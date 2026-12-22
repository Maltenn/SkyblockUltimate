package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;

final class FishMarks {
    /** Source: Skyblocker HeadTextures.CARNIVAL_YELLOW_FISH, UNVERIFIED. */
    static final String YELLOW = "360f4f99c78adddeab276ebdf6ab9a0fcffabd49f0b543e1981ac7bd3d55b18a";
    private final Set<Integer> seen = new HashSet<>();
    int count() { return seen.size(); }

    List<Shape> shapes(List<HeadStand> heads) {
        var result = new ArrayList<Shape>();
        for (var head : heads) {
            if (!YELLOW.equalsIgnoreCase(head.texture())) continue;
            seen.add(head.id());
            if (result.size() < 60) result.add(new Shape.Outline(
                    Box.around(head.position().add(0,1.4,0),.7,.7),0xffffde28,false,false));
        }
        return result;
    }
}
