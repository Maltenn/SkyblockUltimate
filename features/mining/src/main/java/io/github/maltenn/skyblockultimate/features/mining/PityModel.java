package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.features.mining.PityLine.Reading;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.OptionalLong;
import java.util.Set;

final class PityModel {
    // docs/game/mining.md. Weights since 0.23.5 (2025-10-15); SkyHanni counts the same.
    private static final double SURVEYOR = 0.0075;
    private static final double CORE = 0.10;
    static final String DEFAULTS = "tunnel gemstone=10, titanium=8, gemstone=8, tungsten=4, umber=4, glacite=4, mithril=2";

    record Snapshot(long progress, long max, long remaining, double percent, double chancePerBlock,
                    Map<String, Long> blocksLeft, double perMinute, OptionalLong etaSeconds,
                    boolean stale, String direction, boolean partial, boolean tunnelVision) {}
    private static final Set<Gem.Type> TUNNEL =
            EnumSet.of(Gem.Type.AQUAMARINE, Gem.Type.CITRINE, Gem.Type.ONYX, Gem.Type.PERIDOT);
    private record Sample(long at, long raw) {}

    private final ArrayDeque<Sample> samples = new ArrayDeque<>();
    private Map<String, Integer> weights = parseWeights(DEFAULTS);
    private Map<String, Long> estimates;
    private long estimatedLeft;
    private String learned = "unknown";
    private String mode = "auto";
    private int surveyor = -1;
    private int core = -1;
    private boolean boost;
    private long staleMinutes = 30;
    private long readAt;
    private boolean fresh;
    private boolean confirmed;
    private Sample baseline;
    private long raw;
    private long max;

    void surveyor(int level) { surveyor = level; }
    void core(int level) { core = level; }
    void tunnelVision(boolean active) { boost = active; }
    void weights(Map<String, Integer> next) {
        weights = next;
        estimates = null;
    }
    void staleMinutes(long minutes) { staleMinutes = minutes; }
    String learned() { return learned; }
    long readAt() { return readAt; }

    static Map<String, Integer> parseWeights(String text) {
        Map<String, Integer> result = new LinkedHashMap<>();
        for (String pair : text.split(",")) {
            String[] parts = pair.split("=", -1);
            if (parts.length != 2 || !parts[0].strip().matches("[A-Za-z]+(?: [A-Za-z]+)*")) continue;
            try {
                int weight = Integer.parseInt(parts[1].strip());
                if (weight > 0) result.put(MiningTab.titleCase(parts[0]), weight);
            } catch (NumberFormatException ignored) {
                // Keep the other classes.
            }
        }
        return result.isEmpty() ? parseWeights(DEFAULTS) : result;
    }

    /** A list without "tunnel gemstone" counts every gemstone alike. */
    static int gemWeight(Map<String, Integer> weights, Gem.Type gem) {
        int plain = weights.getOrDefault("Gemstone", 0);
        return TUNNEL.contains(gem) ? weights.getOrDefault("Tunnel Gemstone", plain) : plain;
    }

    void direction(String next) {
        if (!mode.equals(next)) {
            samples.clear();
            baseline = null;
        }
        mode = next;
    }

    private boolean down() {
        return mode.equals("remaining") || mode.equals("auto") && learned.equals("down");
    }

    void restore(long progress, long maximum, long at, String direction) {
        learned = direction;
        max = maximum;
        raw = down() ? max - progress : progress;
        readAt = at;
        resetWindow();
    }

    void resetWindow() {
        samples.clear();
        baseline = null;
        fresh = false;
    }

    void reading(Reading r, long now) {
        if (max != r.max()) resetWindow();
        max = r.max();
        raw = r.current();
        readAt = now;
        fresh = true;
        confirmed = true;
        trim(now);
        if (baseline == null) baseline = new Sample(now, raw);
        if (mode.equals("auto") && learned.equals("unknown")
                && now - baseline.at >= 10_000 && raw != baseline.raw) {
            learned = raw > baseline.raw ? "up" : "down";
        }
        if (samples.isEmpty() || samples.getLast().raw != raw) samples.add(new Sample(now, raw));
    }

    OptionalLong spawned(long now) {
        Snapshot before = snapshot(now);
        boolean known = confirmed && !before.stale;
        resetWindow();
        raw = down() ? max : 0;
        readAt = now;
        fresh = max > 0;
        confirmed = false; // A second spawn without a reading must not contribute a synthetic zero.
        return known ? OptionalLong.of(before.progress) : OptionalLong.empty();
    }

    private void trim(long now) {
        while (!samples.isEmpty() && now - samples.getFirst().at > 600_000) samples.removeFirst();
    }

    Snapshot snapshot(long now) {
        trim(now);
        long gained = 0;
        long active = 0;
        Sample previous = null;
        for (Sample sample : samples) {
            if (previous != null) {
                long gap = sample.at - previous.at;
                long delta = down() ? previous.raw - sample.raw : sample.raw - previous.raw;
                if (delta < 0) {
                    gained = active = 0;
                } else if (gap <= 180_000) {
                    gained += delta;
                    active += gap;
                }
            }
            previous = sample;
        }
        long left = down() ? raw : max - raw;
        double pace = active > 0 ? gained * 60_000.0 / active : 0;
        boolean stale = !fresh || now - readAt > staleMinutes * 60_000;
        OptionalLong eta = !stale && active >= 60_000 && pace > 0
                ? OptionalLong.of(Math.round(left * 60 / pace)) : OptionalLong.empty();
        if (estimates == null || estimatedLeft != left) {
            Map<String, Long> blocks = new LinkedHashMap<>();
            weights.forEach((name, weight) -> blocks.put(name, Math.ceilDiv(left, weight)));
            estimates = Collections.unmodifiableMap(blocks);
            estimatedLeft = left;
        }
        double multiplier = 1 + Math.max(0, surveyor) * SURVEYOR + (core >= 9 ? CORE : 0);
        double denominator = Math.max(1, Math.round(left * 10.0 / multiplier) / 10.0);
        return new Snapshot(max - left, max, left, max == 0 ? 0 : Math.round((max - left) * 1000.0 / max) / 10.0,
                denominator, estimates, pace, eta, stale, mode.equals("auto") ? learned : down() ? "down" : "up",
                surveyor < 0 || core < 0, boost);
    }
}
