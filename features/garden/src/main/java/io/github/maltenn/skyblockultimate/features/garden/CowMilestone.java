package io.github.maltenn.skyblockultimate.features.garden;

/**
 * The Mushroom milestone while a Mooshroom Cow collects mushrooms beside another crop. The game shows that
 * count in the menu only, so what came in since the last known count is added up here and never saved.
 */
final class CowMilestone {
    record Reading(long tier, long seconds) {}

    private long known = -1;
    private double added;
    private long last;

    /** @param perHour mushrooms an hour, zero without the pet; empty text for nothing to show */
    Reading read(long count, double perHour, long now) {
        if (count < 0) {
            // Not read yet, or the profile is not known again after a warp: what came in still counts.
            last = 0;
            return null;
        }
        if (count != known) {
            known = count;
            added = 0;
        } else if (perHour > 0 && last > 0) {
            added += perHour * Math.min(now - last, 5_000) / 3_600_000;
        }
        last = perHour > 0 ? now : 0;
        if (perHour <= 0) return null;
        var progress = MilestoneTable.CROPS.get("Mushroom").progress(count + (long) added);
        return progress.remaining() == 0 ? null
                : new Reading(progress.tier() + 1L, (long) Math.ceil(progress.remaining() * 3600 / perHour));
    }
}
