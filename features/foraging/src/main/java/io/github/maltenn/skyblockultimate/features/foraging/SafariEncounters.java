package io.github.maltenn.skyblockultimate.features.foraging;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Where the staged encounters of one Safari visit stand, by what the chat says. */
final class SafariEncounters {
    /**
     * From its appearance until it stands, 134 ticks. Safari Patron (Apache-2.0) counts the same from its rising pose, and
     * so long the Warden it is made of takes to climb out of the ground.
     */
    static final long RISING_MS = 6_700;
    /** About, by the wiki. A capsule that finds it still enraged gets a chat line, which starts this again. */
    static final long ENRAGED_MS = 5_000;
    /** A body that appears this long after the ritual is the one that rises. */
    private static final long APPEARS_MS = 5_000;
    /** This many come out of the chamber. Source: CritterMod (MIT) and the wiki. */
    private static final int GEMZIES = 3;
    private static final List<String> SIGNS = List.of("You begin to feel uneasy", "Something is off about this place",
            "Are you sure you wish to continue", "The ground beneath your feet starts to shift");
    static final List<String> GEMS = List.of("Lime", "Purple", "Orange");

    private enum Wumpa { UNKNOWN, NEAR, AWAKE }

    private final Set<String> placed = new LinkedHashSet<>();
    private int candles, gemzies;
    private boolean chamber, doomOver;
    private Long summoned, standsAt, calmAt, wumpaNews;
    private Integer body;
    private Wumpa wumpa = Wumpa.UNKNOWN;

    void candle(String sign) {
        int known = 0;
        for (int i = 0; i < SIGNS.size(); i++) if (sign != null && sign.startsWith(SIGNS.get(i))) known = i + 1;
        candles = known > 0 ? Math.max(candles, known) : Math.min(4, candles + 1);
    }

    /** Two lines tell of it, one to the player who lit the candles and one to the biome. */
    void summoned(long now) {
        if (summoned != null) return;
        summoned = now;
        standsAt = now + RISING_MS;
    }

    /** Its body is drawn. The first time shortly after the ritual is when it begins to rise, whatever the chat was late. */
    void body(int id, long now) {
        if (body != null || summoned == null) return;
        body = id;
        if (now - summoned <= APPEARS_MS) standsAt = now + RISING_MS;
    }

    void enraged(long now) {
        if (summoned != null) calmAt = now + ENRAGED_MS;
    }

    void doomOver() { doomOver = true; }

    void wumpaNear() { if (wumpa == Wumpa.UNKNOWN) wumpa = Wumpa.NEAR; }
    void wumpaAwake() { wumpa = Wumpa.AWAKE; }
    void wumpaOver() {
        wumpa = Wumpa.UNKNOWN;
        wumpaNews = null;
    }

    /** No source says how long this lasts, so the word only stands as long as the line is news. */
    void wumpaEnraged(long now) {
        wumpa = Wumpa.AWAKE;
        wumpaNews = now + ENRAGED_MS;
    }

    void gem(String name) { placed.add(name); }

    void chamber() {
        chamber = true;
        gemzies = GEMZIES;
    }

    /** By the player or by somebody of the group. */
    void caught(String name) {
        switch (name) {
            case "Doomspiral" -> doomOver();
            case "Wumpa" -> wumpaOver();
            case "Gemzie" -> gemzies = Math.max(0, gemzies - 1);
            default -> { }
        }
    }

    private boolean out() { return summoned != null && !doomOver; }

    /** Whether it still climbs out of the ground, where no capsule reaches it. */
    boolean rising(long now) { return out() && now < standsAt; }

    /** What to do about the Doomspiral, to stand over it, or null. */
    String doomspiral(long now) {
        if (!out()) return null;
        if (now < standsAt) return "Catch in " + (standsAt - now + 999) / 1000 + "s";
        return calmAt != null && now < calmAt ? "Enraged, break the sensors" : "Catch now";
    }

    String haunted(long now) {
        if (doomOver) return null;
        if (out()) return "Doomspiral: " + doomspiral(now).toLowerCase(java.util.Locale.ROOT);
        return candles == 0 ? null : candles + " of 4 candles lit";
    }

    String icy(int walls, long now) {
        var parts = new ArrayList<String>();
        if (wumpa == Wumpa.NEAR) parts.add("Wumpa in its cave");
        if (wumpa == Wumpa.AWAKE) parts.add(wumpaNews != null && now < wumpaNews ? "Wumpa enraged" : "Wumpa awake");
        if (walls > 0) parts.add(walls + (walls == 1 ? " ice wall" : " ice walls"));
        return join(parts);
    }

    /** @param carried gems the player has: only of those it is known that they are not placed */
    String cavern(int walls, int mounds, Set<String> carried) {
        var parts = new ArrayList<String>();
        if (gemzies > 0) parts.add(gemzies + (gemzies == 1 ? " Gemzie" : " Gemzies") + " out");
        else if (!chamber) {
            var missing = GEMS.stream().filter(gem -> carried.contains(gem) && !placed.contains(gem)).toList();
            if (!missing.isEmpty()) parts.add(String.join(", ", missing) + (missing.size() == 1 ? " Gem" : " Gems") + " to place");
        }
        if (walls > 0) parts.add(walls + (walls == 1 ? " wall" : " walls"));
        if (mounds > 0) parts.add(mounds + (mounds == 1 ? " mound" : " mounds") + " seen");
        return join(parts);
    }

    private static String join(List<String> parts) { return parts.isEmpty() ? null : String.join(" · ", parts); }
}
