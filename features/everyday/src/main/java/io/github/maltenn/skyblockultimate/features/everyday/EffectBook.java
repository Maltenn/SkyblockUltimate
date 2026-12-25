package io.github.maltenn.skyblockultimate.features.everyday;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Absolute deadlines except for suspended mixins, whose time is a remaining duration. */
final class EffectBook {
    static final String MOBY_DUCK = "Moby-Duck";
    /** Hypixel's short name for the effect of a Refined Bottle of Jyrre. */
    static final String JYRRE = "Refined Jyrre";
    // Feesh observed server lag beyond the estimate. Wait for the game's expiry announcement.
    static final long GRACE_MS = 300_000;
    static final String SMOLDERING = "Smoldering Polarization";
    /** Saved in place of a timer source: the effect is known not to run. */
    private static final String NONE = "none";
    boolean smolderingKnown;
    static final String GOD = "God Potion";
    private static final Set<String> BUNDLE = Set.of("Speed", "Strength", "Haste", "Jump Boost",
            "Regeneration", "Night Vision", "Fire Resistance", "Water Breathing", "Resistance",
            "Critical", "Magic Find", "Pet Luck", "Pet Growth", "Experience", "Rabbit", "Archery");
    private static final Set<String> MIXINS = Set.of("Hot Chocolate", "Zombie Brain", "Spider Egg", "Deepterror",
            "Wolf Fur", "Spirit", "End Portal Fumes", "Gabagoey");
    private final Map<String, Timer> timers = new LinkedHashMap<>();
    private final List<Change> changes = new ArrayList<>();
    long warnSeconds = 60;
    private long godSeconds;
    private long godAt;

    private record Timer(long deadline, String source, long observed, boolean warned, boolean paused) {}
    record Effect(String name, long seconds, String group) {}
    record Change(Effect effect, boolean ended, boolean warned) {}

    static String group(String name) {
        if (name.equals(GOD) || BUNDLE.contains(name)) return "god";
        return MIXINS.contains(name) || name.endsWith(" Mixin") ? "mixin" : "other";
    }

    private static boolean track(String name) {
        return !name.isBlank() && !BUNDLE.contains(name) && !name.equals("Cookie Buff")
                && !name.equals("Booster Cookie");
    }

    void read(EffectPatterns.Reading reading, String source, long now) {
        // Not ended, only counted as the potion they come from.
        reading.godParts().forEach(timers::remove);
        Long menuGod = source.equals("menu") ? reading.times().get(GOD) : null;
        if (menuGod != null) {
            godSeconds = menuGod;
            godAt = now;
        }
        if (reading.full()) {
            smolderingKnown = true;
            // Nobody has recorded whether /effects lists the bottle, so its absence there proves nothing.
            List.copyOf(timers.keySet()).stream().filter(n -> !reading.times().containsKey(n) && !n.equals(JYRRE))
                    .forEach(this::remove);
        }
        reading.times().forEach((name, seconds) -> {
            if (source.equals("menu") && partOfGod(name, seconds, now)) timers.remove(name);
            else set(name, seconds, source, now);
        });
        suspend(now);
    }

    /**
     * The last page of the menu can hold only a few of the God Potion's effects. They have its time from the page
     * before, less what passed since then, or not even that: the menu says the timers are paused on some islands.
     */
    private boolean partOfGod(String name, long seconds, long now) {
        long passed = (now - godAt) / 1000;
        return godSeconds > 0 && passed < 600 && !name.equals(GOD) && !group(name).equals("mixin")
                && seconds <= godSeconds + 1 && seconds >= godSeconds - passed - 1;
    }

    void set(String name, long seconds, String source, long now) {
        if (!track(name)) return;
        if (SMOLDERING.equals(name)) smolderingKnown = true;
        Timer old = timers.get(name);
        long deadline = now + seconds * 1000;
        if (old != null && source.equals("tab")) {
            if (!old.source.equals("tab") && now - old.observed < 60000) return;
            long rounding = seconds >= 3600 ? 3600000 : 60000;
            if (old.source.equals("menu") && old.deadline - deadline > rounding) return;
            // "4 days" stands there for up to a day: a time we count that still fits it is the better one.
            long unit = seconds % 86400 == 0 ? 86400 : seconds % 3600 == 0 ? 3600 : seconds % 60 == 0 ? 60 : 1;
            long left = remaining(old, now);
            if (seconds > 0 && left >= seconds && left < seconds + unit) return;
        }
        boolean paused = group(name).equals("mixin") && !timers.containsKey(GOD);
        boolean warned = old != null && old.warned && !source.equals("chat");
        timers.put(name, new Timer(paused ? seconds * 1000 : deadline, source, now, warned, paused));
        if (name.equals(GOD)) suspend(now);
    }

    void sync(String name, long seconds, long now) {
        boolean warned = warned(name);
        set(name, seconds, "chat", now);
        if (warned) timers.computeIfPresent(name, (key, t) ->
                new Timer(t.deadline, t.source, t.observed, true, t.paused));
    }

    boolean warned(String name) {
        Timer timer = timers.get(name);
        return timer != null && timer.warned;
    }

    String match(String chatName) {
        if (timers.containsKey(chatName)) return chatName;
        return timers.keySet().stream().filter(n -> n.startsWith(chatName + " ")).findFirst().orElse(null);
    }

    void salts(Map<String, Long> times, long now) {
        times.forEach((name, seconds) -> set(name, seconds, "salts", now));
        for (String name : List.copyOf(timers.keySet())) {
            if (timers.get(name).source.equals("salts") && !times.containsKey(name)) remove(name);
        }
    }

    void add(String name, long seconds, long now) {
        Timer old = timers.get(name);
        long left = old == null ? 0 : remaining(old, now);
        set(name, left + seconds, "chat", now);
    }

    void remove(String name) {
        Timer timer = timers.remove(name);
        if (timer != null) changes.add(new Change(new Effect(name, 0, group(name)), true, timer.warned));
    }

    void clear() {
        smolderingKnown = true;
        List.copyOf(timers.keySet()).forEach(this::remove);
    }

    private void suspend(long now) {
        boolean pause = !timers.containsKey(GOD);
        timers.replaceAll((name, t) -> {
            if (t.paused == pause || !group(name).equals("mixin")) return t;
            return new Timer(pause ? Math.max(0, t.deadline - now) : now + t.deadline,
                    t.source, t.observed, t.warned, pause);
        });
    }

    private static long remaining(Timer t, long now) {
        return Math.max(0, (t.deadline - (t.paused ? 0 : now) + 999) / 1000);
    }

    List<Effect> active(long now) {
        if (timers.isEmpty()) return List.of();
        return timers.entrySet().stream().filter(e -> !e.getValue().paused)
                .map(e -> new Effect(e.getKey(), remaining(e.getValue(), now), group(e.getKey())))
                .sorted(Comparator.comparingLong(Effect::seconds)).toList();
    }

    List<Change> tick(long now) {
        return tick(now, warnSeconds);
    }

    /** Skip stale endings after time away, keeping live warnings eligible. */
    void age(long now) {
        tick(now, 0);
    }

    private List<Change> tick(long now, long threshold) {
        Timer god = timers.get(GOD);
        if (god == null) suspend(now);
        for (Effect e : active(now)) {
            Timer t = timers.get(e.name);
            if (god != null && god.deadline <= now && e.group.equals("mixin") && t.deadline > god.deadline) continue;
            if (e.seconds == 0) {
                if (!MOBY_DUCK.equals(e.name) || now >= t.deadline + GRACE_MS) remove(e.name);
            } else if (!t.warned && e.seconds <= threshold) {
                changes.add(new Change(e, false, false));
                timers.put(e.name, new Timer(t.deadline, t.source, t.observed, true, false));
            }
        }
        if (god != null && god.deadline <= now) suspend(god.deadline);
        List<Change> result = List.copyOf(changes);
        changes.clear();
        return result;
    }

    String save() {
        StringBuilder out = new StringBuilder();
        // "None running" is news too. Without it every warp makes the bear unknown again and its reminder silent.
        if (smolderingKnown && !timers.containsKey(SMOLDERING)) {
            out.append("0,").append(NONE).append(",0,true,false,").append(SMOLDERING).append('\n');
        }
        timers.forEach((name, t) -> out.append(t.deadline).append(',').append(t.source).append(',')
                .append(t.observed).append(',').append(t.warned).append(',').append(t.paused)
                .append(',').append(name).append('\n'));
        return out.toString();
    }

    void load(String saved, long now) {
        timers.clear();
        changes.clear();
        smolderingKnown = false;
        for (String row : saved.lines().toList()) {
            String[] fields = row.split(",", 6);
            if (fields.length != 6) continue;
            if (fields[1].equals(NONE)) {
                smolderingKnown |= fields[5].equals(SMOLDERING);
                continue;
            }
            try {
                timers.put(fields[5], new Timer(Long.parseLong(fields[0]), fields[1], Long.parseLong(fields[2]),
                        Boolean.parseBoolean(fields[3]), Boolean.parseBoolean(fields[4])));
            } catch (NumberFormatException ignored) {
                // Skip a damaged row without losing the rest of the profile.
            }
        }
        smolderingKnown |= timers.containsKey(SMOLDERING);
        age(now);
    }
}
