package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/** Times are milliseconds. A merged point keeps a separate lifetime for each sender. */
final class ShareBook {
    /** @param key names this one mob, also while its first position is still approximate */
    record Target(RareKind kind, Vec3 point, boolean approximate, boolean own, String key) {}
    record Report(String sender, String channel, RareKind kind, Vec3 point, long time) {}
    record Removal(Report report, String reason) {}

    static final class Entry {
        private final List<Report> reports = new ArrayList<>();
        private Long missingSince;

        Report latest() { return reports.getLast(); }

        String names() {
            String first = reports.getFirst().sender;
            return switch (reports.size()) {
                case 1 -> first;
                case 2 -> first + " + " + latest().sender;
                default -> first + " +" + (reports.size() - 1);
            };
        }

        boolean near(Vec3 feet, double radius) {
            Vec3 p = latest().point;
            return feet != null && Math.hypot(p.x() - feet.x(), p.z() - feet.z()) <= radius;
        }
    }

    private final List<Entry> entries = new ArrayList<>();
    private Target target;
    private Integer bound;
    private long dugAt, seenAt;
    private int missing;
    private long lifetime = 60_000;
    private Set<String> extras = Set.of();
    private final RareNames names = new RareNames();
    private boolean others;
    private String last;
    private long filledAt;

    void configure(long seconds, Set<String> names, boolean shareOthers) {
        lifetime = seconds * 1000;
        if (target != null && ((!target.own && !shareOthers)
                || (target.kind == RareKind.OTHER_RARE && !extras.equals(names)))) forgetTarget();
        others = shareOthers;
        extras = names;
    }

    void forgetTarget() {
        target = null;
        bound = null;
        missing = 0;
    }

    void dug(RareKind kind, Vec3 feet, long now) {
        forgetTarget();
        target = new Target(kind, feet, true, true, "own@" + now);
        dugAt = seenAt = now;
    }

    /** It died: from further away than {@link #seen} trusts an empty spot, only this tells. */
    void killed(int id) {
        if (target != null && bound != null && bound == id) forgetTarget();
    }

    /** Whether the target was read within the last minute, so its point is still worth sending. */
    boolean fresh(long now) {
        return now - seenAt < 60_000;
    }

    Target target(long now) {
        if (target != null && target.approximate && now - dugAt >= lifetime) forgetTarget();
        return target;
    }

    private RareKind kind(Mob mob) {
        return mob.health().orElse(1) <= 0 ? null : names.kind(mob);
    }

    void seen(Vec3 feet, List<Mob> mobs, long now) {
        names.begin(extras);
        if (target(now) != null && target.own) {
            if (bound == null) {
                if (now - dugAt <= 5000) mobs.stream()
                        .filter(m -> m.position().distanceTo(target.point) <= 12 && kind(m) == target.kind)
                        .min(Comparator.comparingDouble(m -> m.position().distanceTo(target.point)))
                        .ifPresent(m -> {
                            bound = m.id();
                            seenAt = now;
                            target = new Target(target.kind, m.position(), false, true, target.key);
                        });
                return;
            }
            for (Mob mob : mobs) {
                if (mob.id() != bound || kind(mob) != target.kind) continue;
                missing = 0;
                seenAt = now;
                target = new Target(target.kind, mob.position(), false, true, target.key);
                return;
            }
            missing = feet != null && feet.distanceTo(target.point) <= 20 ? missing + 1 : 0;
            if (missing < 3) return;
        }
        forgetTarget();
        if (!others || feet == null) return;
        double best = Double.POSITIVE_INFINITY;
        for (Mob mob : mobs) {
            double distance = mob.position().distanceTo(feet);
            if (distance > 32 || distance >= best) continue;
            RareKind type = kind(mob);
            if (type == null) continue;
            best = distance;
            bound = mob.id();
            seenAt = now;
            target = new Target(type, mob.position(), false, false, "other" + mob.id());
        }
    }

    List<Entry> entries() { return List.copyOf(entries); }

    /** Whether someone already shared this mob. */
    boolean alreadyShared(Target mob) {
        return entries.stream().anyMatch(e -> e.latest().kind == mob.kind && e.latest().point.distanceTo(mob.point) <= 10);
    }

    boolean needsScan(Vec3 feet) {
        boolean near = false;
        for (Entry entry : entries) {
            if (!entry.near(feet, 20)) entry.missingSince = null;
            if (entry.near(feet, 25)) near = true;
        }
        return near;
    }

    long seconds(Entry entry, long now) {
        return Math.max(0, (entry.latest().time + lifetime - now + 999) / 1000);
    }

    List<Removal> received(String sender, String channel, RareKind kind, Vec3 point, long now) {
        var removed = remove(r -> r.sender.equalsIgnoreCase(sender), "replaced");
        var group = entries.stream().filter(e -> e.latest().kind == kind && e.latest().point.distanceTo(point) <= 10)
                .findFirst().orElseGet(() -> {
                    var entry = new Entry();
                    entries.add(entry);
                    return entry;
                });
        group.reports.add(new Report(sender, channel, kind, point, now));
        group.missingSince = null;
        return removed;
    }

    List<Removal> dead(String sender, RareKind kind) {
        return remove(r -> r.sender.equalsIgnoreCase(sender) && (kind == null || kind == r.kind), "dead");
    }

    List<Removal> died(String player) {
        return remove(r -> r.sender.equalsIgnoreCase(player), "died");
    }

    List<Removal> expire(long now) {
        return remove(r -> now - r.time >= lifetime, "expired");
    }

    List<Removal> checkArrival(Vec3 feet, List<Mob> mobs, long now) {
        if (entries.isEmpty()) return List.of();
        names.begin(extras);
        var removed = new ArrayList<Removal>();
        entries.removeIf(entry -> {
            Report r = entry.latest();
            if (!entry.near(feet, 20) || mobs.stream().anyMatch(m ->
                    m.position().distanceTo(r.point) <= 30 && kind(m) == r.kind)) {
                entry.missingSince = null;
                return false;
            }
            if (entry.missingSince == null) entry.missingSince = now;
            if (now - entry.missingSince < 5000) return false;
            entry.reports.forEach(report -> removed.add(new Removal(report, "not_found")));
            return true;
        });
        return removed;
    }

    private List<Removal> remove(Predicate<Report> test, String reason) {
        var result = new ArrayList<Removal>();
        for (Entry e : entries) e.reports.removeIf(r -> {
            if (!test.test(r)) return false;
            result.add(new Removal(r, reason));
            return true;
        });
        entries.removeIf(e -> e.reports.isEmpty());
        return result;
    }

    List<Removal> clearReceived() { return remove(r -> true, "left_island"); }

    void filled(String line, long now) {
        last = line;
        filledAt = now;
    }

    boolean repeat(String line, long now) {
        return last != null && (line.equals(last) || line.endsWith(" " + last)) && now - filledAt < 60_000;
    }

    List<Removal> reset() {
        forgetTarget();
        last = null;
        return clearReceived();
    }
}
