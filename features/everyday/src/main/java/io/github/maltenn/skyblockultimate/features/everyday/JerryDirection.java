package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.world.*;

final class JerryDirection {
    private static final String[] RELATIVE = {"ahead", "ahead right", "right", "behind right",
            "behind", "behind left", "left", "ahead left"};
    private static final String[] ARROWS = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};
    private static final String[] COMPASS = {"south", "south-west", "west", "north-west",
            "north", "north-east", "east", "south-east"};

    private JerryDirection() {}

    static String word(Vec3 feet, Vec3 target, Look look) {
        if (feet == null) return null;
        double yaw = Math.toDegrees(Math.atan2(feet.x() - target.x(), target.z() - feet.z()));
        double relative = yaw - (look == null ? 0 : look.yaw());
        // Eight sectors modulo a turn also wraps the seam at +/-180.
        int index = Math.floorMod((int) Math.floor((relative + 22.5) / 45), 8);
        String word = (look == null ? COMPASS : RELATIVE)[index];
        double dy = target.y() - feet.y();
        return dy >= 4 ? word + " up" : dy <= -4 ? word + " down" : word;
    }

    static String display(String word) {
        for (int i = RELATIVE.length - 1; i >= 0; i--) {
            String base = RELATIVE[i];
            if (word.equals(base) || word.equals(base + " up") || word.equals(base + " down")) {
                return ARROWS[i] + " " + word;
            }
        }
        return word;
    }
}
