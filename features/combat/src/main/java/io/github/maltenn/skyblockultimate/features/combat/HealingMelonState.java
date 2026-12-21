package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.PlayerVitals;
import java.util.Optional;

/** Low follows the threshold exactly. The dip stays latched through half a heart of jitter. */
record HealingMelonState(double hearts, double max, boolean low, boolean latched,
                         long lastAlert, boolean dip, boolean recovered, boolean alert) {
    static final HealingMelonState EMPTY = new HealingMelonState(0, 0, false, false, 0, false, false, false);

    static boolean inScope(String where, String quest, String area) {
        return switch (where) {
            case "rift" -> true;
            case "quest" -> quest.startsWith(SlayerLevels.VAMPIRE.boss);
            case "chateau" -> WrongPatterns.line(WrongPatterns.AREA, area).orElse(null) == SlayerLevels.VAMPIRE;
            default -> false;
        };
    }

    HealingMelonState read(Optional<PlayerVitals> vitals, double threshold, long repeatSeconds, long now) {
        if (vitals.isEmpty()) return EMPTY;
        var player = vitals.get();
        double current = player.health() / 2.0;
        double maximum = player.maxHealth() / 2.0;
        if (!(current > 0 && maximum > 0)) return EMPTY;

        boolean danger = current <= threshold && current < maximum;
        boolean start = danger && !latched;
        boolean safe = latched && current > threshold + 0.5;
        boolean remind = danger && repeatSeconds > 0 && now - lastAlert >= repeatSeconds * 1000;
        boolean notify = start || remind;
        return new HealingMelonState(current, maximum, danger, start || (latched && !safe),
                notify ? now : lastAlert, start, safe, notify);
    }
}
