package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.world.MobDied;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Match sidebar gains and deaths in arrival order. Only the XP history outlives a profile switch. */
final class SlayerKillXp {
    // A single title-cased word can be a real mob (Revenant, Zealot).
    private static final Pattern PLAYER = Pattern.compile("[a-zA-Z0-9]{1,16}");
    private static final Pattern SINGLE_MOB = Pattern.compile("[A-Z][a-z]+");
    private static final long WINDOW = 1_500;
    private static final long RECENT = 300_000;

    private record Death(long time, String name, boolean own, boolean special) {}

    // The pace window also holds this step so a late death can correct its kill count.
    static final class Step {
        private final long time;
        private final long delta;
        private int count = 1;

        Step(long time, long delta) {
            this.time = time;
            this.delta = delta;
        }

        int count() {
            return count;
        }
    }

    private record History(double xp, long samples) {
        static History parse(String text) {
            int split = text.indexOf(';');
            if (split > 0) {
                try {
                    double xp = Double.parseDouble(text.substring(0, split));
                    long count = Long.parseLong(text.substring(split + 1));
                    if (Double.isFinite(xp) && xp > 0 && count > 0 && count < Long.MAX_VALUE) {
                        return new History(xp, count);
                    }
                } catch (NumberFormatException ignored) {
                    // Replace malformed history on the next unambiguous kill.
                }
            }
            return new History(0, 0);
        }
    }

    record Estimate(String name, double xp, long left) {}
    record Result(Estimate target, String list) {}

    private final Tracker tracker;
    private final Triggers triggers;
    private final ArrayDeque<Death> deaths = new ArrayDeque<>();
    private final ArrayDeque<Step> steps = new ArrayDeque<>();
    private final ArrayDeque<Death> own = new ArrayDeque<>();
    private final Map<String, Long> seen = new HashMap<>();
    private final Set<String> killed = new HashSet<>();
    private final Set<String> notified = new HashSet<>();
    private String latest;

    SlayerKillXp(Tracker tracker, Triggers triggers) {
        this.tracker = tracker;
        this.triggers = triggers;
    }

    void reset(boolean forgetNearby) {
        deaths.clear();
        steps.clear();
        killed.clear();
        notified.clear();
        latest = null;
        if (forgetNearby) {
            seen.clear();
            own.clear();
        }
    }

    void death(long now, String boss, MobDied event) {
        String name = event.name().strip();
        if (name.isBlank() || name.contains("|") || name.contains("·") || name.contains("\n")
                || name.startsWith("[") || name.contains("_")
                || (PLAYER.matcher(name).matches() && !SINGLE_MOB.matcher(name).matches())) {
            return;
        }
        boolean skull = name.contains("☠") || event.lines().stream().anyMatch(line -> line.contains("☠"));
        boolean mini = SlayerMinibosses.NAMES.contains(name);
        Death death = new Death(now, name, event.hitByPlayerRecently(), skull || mini);
        if (!skull || mini) {
            seen.put(name, now);
            if (death.own()) {
                own.addLast(death);
            }
        }
        expire(now);
        if (boss != null) {
            if (death.own() && (!skull || mini)) {
                killed.add(name);
            }
            deaths.addLast(death);
            pair(boss);
        }
    }

    Step step(long now, String boss, long delta) {
        expire(now);
        Step step = new Step(now, delta);
        steps.addLast(step);
        pair(boss);
        return step;
    }

    private void expire(long now) {
        while (!deaths.isEmpty() && deaths.getFirst().time < now - WINDOW) {
            deaths.removeFirst();
        }
        while (!steps.isEmpty() && steps.getFirst().time < now - WINDOW) {
            steps.removeFirst();
        }
        while (!own.isEmpty() && own.getFirst().time < now - RECENT) {
            own.removeFirst();
        }
        seen.values().removeIf(time -> time < now - RECENT);
    }

    private void pair(String boss) {
        if (steps.isEmpty() || deaths.isEmpty()) {
            return;
        }
        Step step = steps.removeFirst();
        List<Death> batch = List.copyOf(deaths);
        deaths.clear();
        List<Death> attributed = batch.size() == 1 ? batch : batch.stream().filter(Death::own).toList();
        if (attributed.isEmpty()) {
            return;
        }
        String name = attributed.getFirst().name;
        boolean special = batch.stream().anyMatch(Death::special);
        if (attributed.stream().anyMatch(d -> !d.name.equals(name))
                || (special && (!SlayerMinibosses.NAMES.contains(name)
                        || batch.stream().anyMatch(d -> !d.name.equals(name))))) {
            return;
        }
        step.count = attributed.size();
        latest = name;
        killed.add(name);
        learn(boss, name, (double) step.delta / step.count);
    }

    private History history(String prefix, String name) {
        return History.parse(tracker.label(prefix + name).orElse(""));
    }

    private void learn(String boss, String name, double sample) {
        String prefix = typePrefix(boss);
        History old = history(prefix, name);
        double xp = old.samples == 0 ? sample : old.xp + 0.3 * (sample - old.xp);
        // The empty mob key holds the oldest-to-newest index, including across restarts.
        LinkedHashSet<String> order = new LinkedHashSet<>();
        tracker.label(prefix).ifPresent(index -> order.addAll(List.of(index.split("\\|"))));
        order.addLast(name);
        while (order.size() > 24) {
            tracker.removeLabel(prefix + order.removeFirst());
        }
        tracker.setLabel(prefix, String.join("|", order));
        tracker.setLabel(prefix + name, xp + ";" + (old.samples + 1));
        if (old.samples >= 3 && Math.abs(sample - old.xp) > 0.3 * old.xp && notified.add(name)) {
            triggers.fire(Id.of("slayer.mob_xp_changed"),
                    Map.of("boss", boss, "mob", name, "old", old.xp, "new", sample));
        }
    }

    private static String typePrefix(String boss) {
        return boss.substring(0, boss.lastIndexOf(' ')) + "|";
    }

    Result estimates(long now, String boss, long remaining, long total) {
        expire(now);
        String target = latest;
        if (target == null) {
            Map<String, Integer> counts = new HashMap<>();
            int best = 0;
            for (Death death : own) {
                int count = counts.merge(death.name, 1, Integer::sum);
                if (count >= best) {
                    best = count;
                    target = death.name;
                }
            }
        }
        String prefix = typePrefix(boss);
        Set<String> candidates = new HashSet<>(seen.keySet());
        candidates.addAll(killed);
        List<Estimate> estimates = new ArrayList<>();
        Estimate selected = null;
        for (String name : candidates) {
            double xp = history(prefix, name).xp;
            if (xp > 0) {
                long left = (long) Math.ceil(remaining / Math.min(xp, total * 0.75));
                Estimate estimate = new Estimate(name, xp, left);
                estimates.add(estimate);
                if (name.equals(target)) {
                    selected = estimate;
                }
            }
        }
        String list = estimates.stream().sorted(Comparator.comparingLong(Estimate::left).thenComparing(Estimate::name))
                .limit(3).map(e -> e.name + " " + e.left).collect(Collectors.joining(" · "));
        return new Result(selected, list);
    }
}
