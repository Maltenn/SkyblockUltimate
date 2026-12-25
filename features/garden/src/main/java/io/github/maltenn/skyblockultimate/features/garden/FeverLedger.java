package io.github.maltenn.skyblockultimate.features.garden;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class FeverLedger {
    static final String UNKNOWN = "Unknown";
    private static final long GRACE = 3000;
    record Fever(String crop, long start, long end, long breaksDuring, Map<String, Long> drops) {}
    /** @param crops the crops farmed in it, in their order */
    record Finish(Fever fever, boolean timeout, List<String> crops) {}
    record Drop(String crop, String tier, String item, long amount) {}
    /** What one crop had of the session. {@code fevers} counts every fever it was farmed in, so a shared one twice. */
    record Share(String crop, long fevers, long during, long outside, long millis, long coins) {}

    private static final class Part {
        long fevers;
        long during;
        long outside;
        long millis;
        long coins;
    }
    /** Breaks of another crop in a row before a fever moves over to it. A stray block does not split it. */
    private static final int SWAP = 3;

    private final List<Fever> history = new ArrayList<>();
    private final Map<String, Long> starts = new HashMap<>();
    private final Map<String, Long> outside = new HashMap<>();
    private final Map<String, Long> items = new HashMap<>();
    private final Map<String, Long> tiers = new LinkedHashMap<>();
    private final List<Drop> unmatched = new ArrayList<>();
    private final Map<String, Part> parts = new LinkedHashMap<>();
    private String crop;
    /** The crop of the running part of the fever, since when, and those the fever had. */
    private String farmed;
    private long partStart;
    private final Set<String> crops = new LinkedHashSet<>();
    private String swap;
    private long swapAt;
    private int swapBreaks;
    private long start;
    private long endsAt;
    private long breaks;
    private long during;
    private long elapsed;

    Finish start(String name, long seconds, long now) {
        Finish old = interrupt(now);
        crop = name == null || name.isBlank() ? UNKNOWN : name;
        starts.merge(crop, 1L, Long::sum);
        farmed = crop;
        crops.clear();
        swap = null;
        start = partStart = now;
        endsAt = now + seconds * 1000;
        breaks = 0;
        items.clear();
        return old;
    }

    Finish end(long now) {
        return close(now, !active(now));
    }

    Finish interrupt(long now) {
        return close(now, true);
    }

    Finish expire(long now) {
        return active(now) ? null : interrupt(now);
    }

    private Finish close(long now, boolean timeout) {
        if (crop == null) return null;
        // Grace waits for a late cure message, never adds bonus time.
        long end = Math.clamp(now, start, endsAt);
        Fever fever = new Fever(crop, start, end, breaks, Map.copyOf(items));
        history.add(fever);
        elapsed += end - start;
        credit(end);
        crop = null;
        return new Finish(fever, timeout, List.copyOf(crops));
    }

    private Part part(String name) {
        return parts.computeIfAbsent(name, ignored -> new Part());
    }

    /** Books the running part of the fever up to a time. */
    private void credit(long until) {
        long end = Math.clamp(until, partStart, Math.max(partStart, endsAt));
        var part = part(farmed);
        part.millis += end - partStart;
        if (crops.add(farmed)) part.fevers++;
        partStart = end;
    }

    private void follow(String name, long now) {
        if (name.equals(farmed)) {
            swap = null;
            return;
        }
        if (!name.equals(swap)) {
            swap = name;
            swapAt = now;
            swapBreaks = 0;
        }
        if (++swapBreaks < SWAP) return;
        credit(swapAt);
        farmed = name;
        swap = null;
    }

    void broke(String name, long now) {
        if (!active(now)) {
            outside.merge(name, 1L, Long::sum);
            part(name).outside++;
            return;
        }
        if (UNKNOWN.equals(crop) && !UNKNOWN.equals(name)) {
            starts.compute(UNKNOWN, (key, count) -> count == 1 ? null : count - 1);
            crop = farmed = name;
            starts.merge(name, 1L, Long::sum);
        }
        follow(name, now);
        part(name).during++;
        breaks++;
        during++;
    }

    void drop(String tier, String item, long amount, long now) {
        tiers.merge(tier, 1L, Long::sum);
        if (active(now)) items.merge(item, amount, Long::sum);
        else unmatched.add(new Drop(UNKNOWN, tier, item, amount));
    }

    /** Coins of a drop, for the crop farmed when it came. */
    void coins(long value, long now) {
        part(active(now) ? farmed : UNKNOWN).coins += value;
    }

    /** Every crop with a fever or a drop, the most valuable first. */
    List<Share> shares(long now) {
        var result = new ArrayList<Share>();
        parts.forEach((name, part) -> result.add(share(name, part, now)));
        if (crop != null && !parts.containsKey(farmed)) result.add(share(farmed, new Part(), now));
        result.removeIf(share -> share.fevers == 0 && share.coins == 0);
        result.sort(Comparator.comparingLong(Share::coins).thenComparingLong(Share::millis).reversed()
                .thenComparing(Share::crop));
        return List.copyOf(result);
    }

    private Share share(String name, Part part, long now) {
        boolean running = crop != null && name.equals(farmed);
        return new Share(name, part.fevers + (running && !crops.contains(name) ? 1 : 0), part.during, part.outside,
                part.millis + (running ? Math.clamp(now, partStart, Math.max(partStart, endsAt)) - partStart : 0),
                part.coins);
    }

    boolean active(long now) { return crop != null && now < endsAt + GRACE; }
    long remainingMillis(long now) { return active(now) ? Math.max(0, endsAt - now) : 0; }
    long duration() { return endsAt - start; }
    long elapsed(long now) { return elapsed + (crop == null ? 0 : Math.clamp(now - start, 0, duration())); }
    long count() { return history.size() + (crop == null ? 0L : 1L); }
    long count(String name) { return starts.getOrDefault(name, 0L); }
    long outside(String name) { return outside.getOrDefault(name, 0L); }
    long outside() { return outside.values().stream().mapToLong(Long::longValue).sum(); }
    long during() { return during; }
    Map<String, Long> tiers() { return new LinkedHashMap<>(tiers); }
    List<Drop> unknownDrops() { return List.copyOf(unmatched); }
    int unknownCount() { return unmatched.size(); }
}
