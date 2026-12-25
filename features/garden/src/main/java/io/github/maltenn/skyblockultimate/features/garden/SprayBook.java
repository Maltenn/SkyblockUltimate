package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.track.Tracker;
import java.time.DateTimeException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** The empty plot key is reserved for the Garden-wide repellent. */
final class SprayBook {
    static final String REPELLENT = "";
    record Effect(String material, Instant expiresAt, boolean warned) {
        long left(Instant now) {
            return Math.max(0, expiresAt.getEpochSecond() - now.getEpochSecond());
        }

        /** Whether a saved label is this same effect. The tab list may round to minutes. */
        boolean same(String saved) {
            int split = saved.lastIndexOf('|');
            if (split <= 0 || !saved.substring(0, split).equalsIgnoreCase(material)) return false;
            return GardenTab.number(saved.substring(split + 1))
                    .stream().anyMatch(end -> Math.abs(end - expiresAt.getEpochSecond()) <= 90);
        }
    }

    private final Map<String, Effect> effects = new LinkedHashMap<>();
    // Explicit clears before profile identification take precedence over saved timers.
    private final Set<String> cleared = new HashSet<>();
    private boolean washed;
    // The tab list can still count the last second of an effect whose end was already told.
    private final Map<String, Instant> ended = new HashMap<>();
    private static final long STRAGGLER = 3;
    private String held = "";
    private Instant swapped = Instant.MIN;

    void hold(String id, Instant now) {
        if (SprayTable.isSprayonator(held)) swapped = now;
        if (SprayTable.isSprayonator(id)) lastTool = id;
        held = id;
    }

    private String lastTool = "";

    int minutes(Instant now) {
        return SprayTable.sprayonatorMinutes(SprayTable.isSprayonator(held) || !now.isAfter(swapped.plusSeconds(5))
                ? lastTool : "");
    }

    Effect get(String plot) {
        return effects.get(plot);
    }

    Map<String, Effect> plots() {
        var plots = new LinkedHashMap<>(effects);
        plots.remove(REPELLENT);
        return plots;
    }

    void sprayed(String plot, String material, Instant now, int minutes) {
        ended.remove(plot);
        effects.put(plot, new Effect(material, now.plusSeconds(minutes * 60L), false));
    }

    void drank(String tier, Instant now, long seconds) {
        Effect old = get(REPELLENT);
        if (old != null && old.left(now) > 0 && old.material.equals("max") && tier.equals("regular")) return;
        ended.remove(REPELLENT);
        effects.put(REPELLENT, new Effect(tier, now.plusSeconds(seconds), false));
    }

    void tab(String plot, String material, long secondsLeft, Instant now) {
        if (material.equalsIgnoreCase("None")) {
            effects.remove(plot);
            cleared.add(plot);
            return;
        }
        Effect old = get(plot);
        boolean same = old != null && old.material.equalsIgnoreCase(material);
        if (secondsLeft < 0) {
            if (old != null) effects.put(plot, new Effect(material, old.expiresAt, same && old.warned));
            return;
        }
        Instant told = ended.get(plot);
        if (old == null && told != null && secondsLeft <= STRAGGLER && now.isBefore(told.plusSeconds(STRAGGLER))) return;
        boolean warned = same && old.warned && secondsLeft <= old.left(now) + 1;
        effects.put(plot, new Effect(material, now.plusSeconds(secondsLeft), warned));
    }

    void washed() {
        washed = true;
        effects.keySet().removeIf(key -> !key.isEmpty());
    }

    Map<String, Effect> expired(Instant now) {
        Map<String, Effect> ended = new LinkedHashMap<>();
        effects.forEach((key, effect) -> {
            if (effect.left(now) == 0) ended.put(key, effect);
        });
        effects.keySet().removeAll(ended.keySet());
        ended.keySet().forEach(key -> this.ended.put(key, now));
        return ended;
    }

    Map<String, Effect> soon(Instant now, long leadSeconds) {
        Map<String, Effect> due = new LinkedHashMap<>();
        effects.replaceAll((key, effect) -> {
            if (effect.warned || effect.left(now) <= 0 || effect.left(now) > leadSeconds) return effect;
            due.put(key, effect);
            return new Effect(effect.material, effect.expiresAt, true);
        });
        return due;
    }

    // Tracker has no label enumeration. Plot names are single sidebar lines.
    private static List<String> index(Tracker tracker) {
        return tracker.label("plots").stream().flatMap(String::lines).toList();
    }

    private static String key(String plot) {
        return plot.isEmpty() ? "repellent" : "spray." + plot;
    }

    void save(Tracker tracker) {
        for (String plot : index(tracker)) {
            if (!effects.containsKey(plot)) tracker.removeLabel(key(plot));
        }
        if (!effects.containsKey(REPELLENT)) tracker.removeLabel("repellent");
        tracker.setLabel("plots", String.join("\n", plots().keySet()));
        tracker.setLabel("warned", effects.entrySet().stream().filter(e -> e.getValue().warned)
                .map(e -> key(e.getKey())).collect(Collectors.joining("\n")));
        effects.forEach((plot, e) -> tracker.setLabel(key(plot), e.material + "|" + e.expiresAt.getEpochSecond()));
    }

    Map<String, Effect> load(Tracker tracker, Instant now) {
        effects.clear();
        cleared.clear();
        washed = false;
        return attach(tracker, now);
    }

    Map<String, Effect> attach(Tracker tracker, Instant now) {
        var warned = tracker.label("warned").stream().flatMap(String::lines).toList();
        var keys = new ArrayList<>(index(tracker));
        keys.add(REPELLENT);
        for (String plot : keys) {
            Effect early = effects.get(plot);
            if (early != null && warned.contains(key(plot)) && early.same(tracker.label(key(plot)).orElse(""))) {
                effects.put(plot, new Effect(early.material, early.expiresAt, true));
            }
            if (early != null || cleared.contains(plot) || (washed && !plot.isEmpty())) continue;
            String value = tracker.label(key(plot)).orElse("");
            int split = value.lastIndexOf('|');
            if (split <= 0) continue;
            try {
                Instant end = Instant.ofEpochSecond(Long.parseLong(value.substring(split + 1)));
                effects.put(plot, new Effect(value.substring(0, split), end, warned.contains(key(plot))));
            } catch (NumberFormatException | DateTimeException ignored) {
                // Ignore a damaged label without losing the other plots.
            }
        }
        var away = expired(now);
        away.remove(REPELLENT);
        save(tracker);
        return away;
    }
}
