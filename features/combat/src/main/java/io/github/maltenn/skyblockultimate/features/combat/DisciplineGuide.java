package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;

import io.github.maltenn.skyblockultimate.api.skyblock.DojoPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMemo;

final class DisciplineGuide {
    private static final Map<String, Integer> COLORS = Map.of("Wood", 0xffb07848, "Iron", 0xffcccccc,
            "Gold", 0xffffcc32, "Diamond", 0xff42edef);
    String line;
    private final TextMemo<String> materials = new TextMemo<>(text -> {
        var tag = DojoPatterns.SWORD.compiled().matcher(text);
        return tag.matches() ? tag.group("sword") : null;
    });

    List<Shape> shapes(List<Mob> mobs, String held) {
        line = null;
        materials.begin(DojoPatterns.SWORD.compiled());
        var out = new ArrayList<Shape>();
        for (var sword : COLORS.entrySet()) {
            String material = sword.getKey();
            if (!held.equals(material.toUpperCase(Locale.ROOT) + "_SWORD")) continue;
            int count = 0;
            for (Mob mob : mobs) {
                for (String text : mob.lines()) {
                    if (!material.equals(materials.get(text))) continue;
                    count++;
                    if (out.size() < 24) out.add(new Shape.Outline(
                            mob.box().orElseGet(() -> Box.around(mob.position(), .6, 1.9)), sword.getValue(), false, false));
                    break;
                }
            }
            line = "Holding " + material + " · " + count + (count == 1 ? " target" : " targets");
        }
        return out;
    }
}
