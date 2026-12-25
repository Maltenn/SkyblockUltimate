package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.track.Tracker;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/** The profile's Catacombs progress, saved. A label that cannot be read counts as missing. */
final class CataBook {
    private static final int KEPT = 5;
    private final Tracker tracker;

    CataBook(Tracker tracker) {
        this.tracker = tracker;
    }

    private double number(String key, double other) {
        try {
            double value = Double.parseDouble(tracker.label(key).orElse(""));
            return Double.isFinite(value) && value >= 0 ? value : other;
        } catch (NumberFormatException e) {
            return other;
        }
    }

    private void put(String key, long value) {
        tracker.setLabel(key, Long.toString(value));
    }

    double xp() {
        return number("xp", -1);
    }

    int level() {
        double xp = xp();
        return xp >= 0 ? FloorLadder.levelAt(xp) : (int) Math.min(50, number("level", -1));
    }

    /** The tab list's level and percent. The same reading again says nothing: it may be older than the last run's XP. */
    void tab(int level, double percent) {
        String reading = level + ":" + percent;
        if (level > 50 || percent > 100 || reading.equals(tracker.label("tab").orElse(""))) return;
        tracker.setLabel("tab", reading);
        put("xp", Math.round(FloorLadder.at(level, percent)));
        put("level", level);
    }

    /** The Dungeoneering menu's level and percent. It is never old. Ours stays when it says the same, it is finer. */
    void menu(int level, double percent) {
        if (level < 0 || level > 50 || percent > 100) return;
        double shown = FloorLadder.at(level, percent);
        double rounded = FloorLadder.at(level, percent + 0.1) - shown;
        if (level == level() && xp() >= 0 && Math.abs(xp() - shown) <= rounded) return;
        put("xp", Math.round(shown));
        put("level", level);
    }

    /** A menu's level without XP, so ours stays while it fits. */
    void menu(int level) {
        if (level < 0 || level > 50 || level == level()) return;
        tracker.removeLabel("xp");
        tracker.removeLabel("tab");
        put("level", level);
    }

    /** XP of a run, also of a lost one. */
    void gain(double xp) {
        if (xp() >= 0) put("xp", Math.round(xp() + xp));
    }

    /** What a clear gave. */
    void clearGave(String floor, double xp) {
        List<Double> list = runs(floor);
        list.addFirst(xp);
        tracker.setLabel("xp_" + floor.toLowerCase(Locale.ROOT), list.stream().limit(KEPT)
                .map(x -> Long.toString(Math.round(x))).collect(Collectors.joining(",")));
    }

    private List<Double> runs(String floor) {
        var list = new ArrayList<Double>();
        for (String part : tracker.label("xp_" + floor.toLowerCase(Locale.ROOT)).orElse("").split(",")) {
            try {
                double xp = Double.parseDouble(part);
                if (xp > 0 && Double.isFinite(xp)) list.add(xp);
            } catch (NumberFormatException e) {
                // Keep the others.
            }
        }
        return list;
    }

    /** One more clear. Hypixel counts days in UTC. */
    void cleared(String floor, long now) {
        long today = day(now);
        put("today", clearsToday(now) + 1);
        put("day", today);
        tracker.setLabel("floor", floor);
        proves(FloorLadder.index(floor));
    }

    private static long day(long now) {
        return LocalDate.ofInstant(Instant.ofEpochMilli(now), ZoneOffset.UTC).toEpochDay();
    }

    int clearsToday(long now) {
        return number("day", -1) == day(now) ? (int) number("today", 0) : 0;
    }

    void proves(int index) {
        if (index > best()) put("best", index);
    }

    int best() {
        return (int) Math.min(FloorLadder.FLOORS.size() - 1, number("best", -1));
    }

    CataProgress progress(long now, String opened) {
        String floor = tracker.label("floor").filter(f -> FloorLadder.index(f) >= 0).orElse("");
        double per = floor.isEmpty() ? 0 : runs(floor).stream().mapToDouble(x -> x).average().orElse(0);
        return new CataProgress(level(), xp(), best(), floor, per,
                Math.max(0, CataProgress.DAILY - clearsToday(now)), opened);
    }
}
