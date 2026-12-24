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
import java.util.stream.Collectors;

/** Match sidebar gains and deaths in arrival order. Only the XP history outlives a profile switch. */
final class SlayerKillXp {
    private static final long WINDOW = 1_500;
    private static final long RECENT = 300_000;
    private static final long NEVER = Long.MIN_VALUE;

    /** The XP proof of a bow or ability kill comes after the death, so {@code own} can still turn true. */
    private static final class Death {
        private final int id;
        private final long time;
        private final String name;
        private final boolean special;
        private final boolean target;
        private boolean own;

        Death(int id, long time, String name, boolean special, boolean target, boolean own) {
            this.id = id;
            this.time = time;
            this.name = name;
            this.special = special;
            this.target = target;
            this.own = own;
        }

        boolean own() {
            return own;
        }

        boolean special() {
            return special;
        }
    }

    /** Several deaths and one XP step, none of them known to be the player's yet. */
    private record Open(String boss, Step step, List<Death> batch) {}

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
    private Open open;
    private long creditedAt = NEVER;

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
        open = null;
        creditedAt = NEVER;
        if (forgetNearby) {
            seen.clear();
            own.clear();
        }
    }

    static boolean countable(String name) {
        return !name.isBlank() && !name.contains("|") && !name.contains("·") && !name.contains("\n")
                && (!FightPatterns.PLAYER.compiled().matcher(name).matches()
                        || FightPatterns.SINGLE_MOB.compiled().matcher(name).matches());
    }

    private static boolean skull(MobDied event, String name) {
        return FightPatterns.SKULL.compiled().matcher(name).matches()
                || event.lines().stream().anyMatch(FightPatterns.SKULL.compiled().asMatchPredicate());
    }

    void death(long now, String boss, MobDied event) {
        String name = event.name().strip();
        if (!countable(name)) {
            return;
        }
        boolean skull = skull(event, name);
        boolean mini = SlayerMinibosses.NAMES.contains(name);
        Death death = new Death(event.id(), now, name, skull || mini, !skull || mini, event.hitByPlayerRecently());
        if (death.target) {
            seen.put(name, now);
        }
        if (death.own()) {
            count(boss, death);
        }
        expire(now);
        if (boss != null) {
            deaths.addLast(death);
            pair(boss);
        }
    }

    /** A death told before turns out to be the player's own. */
    void credited(long now, String boss, MobDied event) {
        expire(now);
        for (Death death : deaths) {
            if (credit(boss, death, event)) {
                return;
            }
        }
        if (open != null) {
            for (Death death : open.batch) {
                if (credit(boss, death, event)) {
                    creditedAt = now;
                    return;
                }
            }
        }
        // Paired already, or no quest was running: it still says which mob the player farms.
        Death death = seenDeath(now, event);
        if (death != null) {
            count(boss, death);
        }
    }

    private boolean credit(String boss, Death death, MobDied event) {
        if (death.id != event.id() || !death.name.equals(event.name().strip())) {
            return false;
        }
        if (!death.own) {
            death.own = true;
            count(boss, death);
        }
        return true;
    }

    private Death seenDeath(long now, MobDied event) {
        String name = event.name().strip();
        return seen.containsKey(name) && !skull(event, name) ? new Death(event.id(), now, name, false, true, true) : null;
    }

    private void count(String boss, Death death) {
        if (!death.target) {
            return;
        }
        own.addLast(death);
        if (boss != null) {
            killed.add(death.name);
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
        // One XP message credits every waiting kill at the same moment, so the count is whole after it.
        if (open != null && creditedAt != NEVER && now > creditedAt) {
            Open settled = open;
            open = null;
            creditedAt = NEVER;
            attribute(settled.boss, settled.step, settled.batch);
        }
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
        if (!attribute(boss, step, batch)) {
            // An older group still without proof stays untaught.
            open = new Open(boss, step, batch);
            creditedAt = NEVER;
        }
    }

    /** False while no death in a group is known to be the player's. */
    private boolean attribute(String boss, Step step, List<Death> batch) {
        List<Death> attributed = batch.size() == 1 ? batch : batch.stream().filter(Death::own).toList();
        if (attributed.isEmpty()) {
            return false;
        }
        String name = attributed.getFirst().name;
        boolean special = batch.stream().anyMatch(Death::special);
        if (attributed.stream().anyMatch(d -> !d.name.equals(name))
                || (special && (!SlayerMinibosses.NAMES.contains(name)
                        || batch.stream().anyMatch(d -> !d.name.equals(name))))) {
            return true;
        }
        step.count = attributed.size();
        latest = name;
        killed.add(name);
        learn(boss, name, (double) step.delta / step.count);
        return true;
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
