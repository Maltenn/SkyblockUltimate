package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.LeashEnd;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.NameTag;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/** One cast, including any subsequent bars. All times are client milliseconds. */
final class LassoRun {
    enum State { IDLE, CAST, HOLD, READY, FINISHED }
    enum Outcome { CAUGHT, EARLY, ESCAPED, GONE }
    private record Sample(long at, double fill) {}

    // Keep the individual observations too: avg|count alone cannot evict the oldest sample.
    static final class Average {
        private final ArrayDeque<Double> samples = new ArrayDeque<>();

        Average(String summary, String history, double limit) {
            try {
                for (String part : history.split(",", 21)) {
                    if (!part.isEmpty()) add(Double.parseDouble(part), limit);
                }
                if (samples.isEmpty() && !summary.isEmpty()) {
                    int split = summary.indexOf('|');
                    if (split < 1) return;
                    double mean = Double.parseDouble(summary.substring(0, split));
                    int count = Math.min(20, Integer.parseInt(summary.substring(split + 1)));
                    for (int i = 0; i < count; i++) add(mean, limit);
                }
            } catch (NumberFormatException ignored) {
                samples.clear();
            }
        }

        void add(double value, double limit) {
            if (!(value >= 0 && value <= limit)) return;
            if (samples.size() == 20) samples.removeFirst();
            samples.add(value);
        }

        double mean() {
            return samples.stream().mapToDouble(Double::doubleValue).average().orElse(0);
        }

        boolean empty() {
            return samples.isEmpty();
        }

        String summary() {
            return mean() + "|" + samples.size();
        }

        String history() {
            return String.join(",", samples.stream().map(Object::toString).toList());
        }
    }

    private final ArrayDeque<Sample> samples = new ArrayDeque<>();
    private Mob target;
    private Integer barId;
    private Integer cueId;
    private boolean oriented, reversed;
    private double start, fill;
    private long claimed, lastRead, readyAt;
    private long attempted = -1;
    private long away = -1;
    Double reelFill;
    double reelSeconds;
    State state = State.IDLE;
    Outcome outcome;
    long started, finished;
    int stage = 1;
    /** The bar hangs at the player's own leash, so other bars cannot compete. */
    boolean ambiguous, confirmed, proven;
    Long reaction;
    String how;

    String name() {
        return target == null ? "Unknown" : target.name();
    }

    boolean holding() {
        return state == State.HOLD || state == State.READY;
    }

    void begin(long now) {
        state = State.CAST;
        started = now;
    }

    void cast(long now, Vec3 eye, Vec3 look, List<Mob> mobs) {
        if (holding()) {
            attempt(now);
            return;
        }
        if (state != State.IDLE) return;
        begin(now);
        double best = Math.cos(Math.toRadians(10));
        double nearest = 24;
        double length = Math.sqrt(look.x() * look.x() + look.y() * look.y() + look.z() * look.z());
        for (Mob mob : mobs) {
            Vec3 p = mob.box().map(Box::center).orElse(mob.position());
            double distance = p.distanceTo(eye);
            if (distance > 24 || distance == 0) continue;
            double cosine = ((p.x() - eye.x()) * look.x() + (p.y() - eye.y()) * look.y()
                    + (p.z() - eye.z()) * look.z()) / (length * distance);
            if (cosine > best || (target != null && cosine == best && distance < nearest)) {
                target = mob;
                best = cosine;
                nearest = distance;
            }
        }
    }

    void bar(LassoBar bar, long now, boolean firstSeen) {
        if (state == State.IDLE) return;
        boolean fresh = firstSeen && bar.fraction() >= .75;
        boolean next = state == State.READY && now - Math.max(readyAt, attempted) <= 4000;
        if (fresh && target != null && (next || outcome == Outcome.EARLY && now - finished <= 4000)) {
            stage++;
            outcome = null;
            ambiguous = false;
            attempted = -1;
            reaction = null;
            confirmed = false;
            claim(bar, now);
        } else if (state == State.CAST && fresh && now - started <= 2500) {
            claim(bar, now);
        } else if (state == State.HOLD && !ambiguous && !proven && fresh
                && now - (stage == 1 ? started : claimed) <= 2500 && !barId.equals(bar.entityId())) {
            ambiguous = true;
            barId = null;
            samples.clear();
        } else if ((state == State.HOLD || outcome == Outcome.EARLY) && barId != null
                && barId == bar.entityId() && (outcome == null || now - finished <= 3000)) {
            outcome = null;
            state = State.HOLD;
            double raw = bar.fraction();
            if (raw == 1) {
                fill = 0;
            } else {
                if (!oriented && raw != start) {
                    oriented = true;
                    reversed = raw > start;
                    if (reversed) {
                        start = 1 - start;
                        samples.clear();
                        samples.add(new Sample(claimed, start));
                    }
                }
                fill = reversed ? 1 - raw : raw;
            }
            sample(now);
        }
    }

    /** The player's own leash proves this bar, first seen at {@code at}. */
    void own(LassoBar first, LassoBar last, long at, long now) {
        if (state == State.HOLD && proven && !Integer.valueOf(first.entityId()).equals(barId)) return;
        if (barId == null || barId != first.entityId()) {
            if (state == State.CAST || state == State.HOLD) {
                ambiguous = false;
                claim(first, at);
            } else {
                bar(first, at, true);
            }
            if (barId == null || barId != first.entityId()) return;
            if (!last.equals(first)) bar(last, now, false);
        }
        ambiguous = false;
        proven = true;
    }

    /** The claimed bar hangs on someone else's leash. */
    void disown() {
        if (state != State.HOLD || proven) return;
        barId = null;
        samples.clear();
        ambiguous = stage > 1;
        if (stage == 1) state = State.CAST;
    }

    /** The mob at the end of the player's leash replaces a wrong guess from the aim. */
    void leash(List<LeashEnd> ends, List<Mob> mobs) {
        if (state != State.CAST && state != State.HOLD) return;
        Mob best = null;
        double nearest = 4;
        for (var end : ends) {
            if (target != null && (target.id() == end.id() || target.position().distanceTo(end.position()) <= 4)) return;
            for (Mob mob : mobs) {
                double distance = mob.id() == end.id() ? 0 : mob.position().distanceTo(end.position());
                if (distance <= nearest) {
                    nearest = distance;
                    best = mob;
                }
            }
        }
        if (best != null) target = best;
    }

    Optional<Integer> bar() {
        return Optional.ofNullable(barId);
    }

    private void claim(LassoBar bar, long now) {
        state = State.HOLD;
        proven = false;
        barId = bar.entityId();
        claimed = now;
        start = fill = bar.fraction();
        oriented = reversed = false;
        samples.clear();
        sample(now);
    }

    private void sample(long now) {
        lastRead = now;
        samples.add(new Sample(now, fill));
        prune(now);
    }

    private void prune(long now) {
        while (!samples.isEmpty() && now - samples.getFirst().at > 3000) samples.removeFirst();
    }

    private static boolean near(Vec3 tag, Vec3 feet) {
        return Math.abs(tag.y() - feet.y()) <= 4 && Math.hypot(tag.x() - feet.x(), tag.z() - feet.z()) <= 3;
    }

    void reelTag(List<NameTag> tags, Optional<Vec3> player, List<Mob> mobs, Pattern reel, long now) {
        if (state != State.CAST && !holding()) return;
        if (target != null) {
            Mob latest = null;
            for (Mob mob : mobs) {
                if (mob.id() == target.id()) {
                    latest = mob;
                    break;
                }
            }
            if (latest != null) target = latest;
            if (player.isPresent() && target.position().distanceTo(player.get()) > 30) {
                finish(Outcome.GONE, now);
                return;
            }
            if (latest == null) {
                if (pending(now)) caught("gone", now);
                else finish(Outcome.ESCAPED, now);
                return;
            }
        }
        if (state == State.READY) return;
        NameTag found = null;
        boolean lingering = false;
        var matcher = reel.matcher("");
        for (NameTag tag : tags) {
            if (!matcher.reset(tag.text()).matches()) continue;
            if (cueId != null && cueId == tag.id()) {
                lingering = true;
                continue;
            }
            if (target != null) {
                if (!near(tag.position(), target.position())) continue;
                found = tag;
                if (barId != null && barId == tag.id()) break;
            } else if (player.isPresent() && tag.position().distanceTo(player.get()) <= 16) {
                if (found != null) return;
                found = tag;
            }
        }
        if (!lingering) cueId = null;
        if (found == null) return;
        if (target == null) {
            double best = Double.MAX_VALUE;
            for (Mob mob : mobs) {
                Vec3 pos = mob.position();
                double distance = found.position().distanceTo(pos);
                if (mob.id() != found.id() && pos.y() <= found.position().y()
                        && near(found.position(), pos) && distance < best) {
                    best = distance;
                    target = mob;
                }
            }
        }
        cueId = found.id();
        confirmed = cueId.equals(barId);
        state = State.READY;
        readyAt = now;
    }

    Double observedFill() {
        return barId == null || fill > .9 ? null : fill;
    }

    double observedSeconds() {
        return barId == null ? 0 : (readyAt - claimed) / 1000.0;
    }

    void attempt(long now) {
        if (state == State.HOLD) finish(Outcome.EARLY, now);
        else if (state == State.READY && attempted < 0) {
            attempted = now;
            reaction = Math.max(0, now - readyAt);
        }
    }

    private boolean pending(long now) {
        return state == State.READY && attempted >= 0 && now - attempted <= 3000;
    }

    void caught(String proof, long now) {
        if (!pending(now)) return;
        how = proof;
        finish(Outcome.CAUGHT, now);
    }

    /** The game confirms the catch: the click before the REEL tag was read was in time. */
    boolean confirmed(String name, long now) {
        if (outcome != Outcome.EARLY || now - finished > 3000
                || target != null && !target.name().equalsIgnoreCase(name.strip())) return false;
        how = "chat";
        finish(Outcome.CAUGHT, now);
        return true;
    }

    void finish(Outcome result, long now) {
        state = State.FINISHED;
        outcome = result;
        finished = now;
    }

    void tick(long now, boolean putAway) {
        if (state == State.IDLE || state == State.FINISHED) return;
        if (!putAway) away = -1;
        else if (away < 0) away = now;
        if (away >= 0 && now - away >= 3000) finish(Outcome.GONE, now);
        else if (state == State.READY) {
            // Proof expires at 3 seconds. Leave the fourth second for a new stage.
            if (now - (attempted < 0 ? readyAt : attempted) > (attempted < 0 ? 6000 : 4000)) {
                finish(Outcome.ESCAPED, now);
            }
        } else if (now - (barId == null ? started : lastRead) >=
                (barId == null ? Math.max(6000, reelSeconds * 1000 + 3000) : 6000)) {
            finish(Outcome.ESCAPED, now);
        }
    }

    boolean learning() {
        return barId == null || reelFill == null;
    }

    Long progress(long now) {
        if (state == State.READY) return 100L;
        double ratio;
        if (barId == null) {
            if (reelSeconds <= 0) return null;
            ratio = (now - started) / (1000 * reelSeconds);
        } else {
            double reel = reelFill == null ? .2 : reelFill;
            ratio = start <= reel ? 1 : (start - fill) / (start - reel);
        }
        // Avoid rounding a half-percent down due to binary subtraction (e.g. 70 / 80).
        return Math.clamp(Math.round(Math.nextUp(100 * ratio)), 0L, 100L);
    }

    // Re-evaluate the projection between sparse tag changes so short sound leads still work.
    long remainingMillis(long now) {
        prune(now);
        if (state != State.HOLD || samples.size() < 2) return -1;
        Sample first = samples.getFirst();
        long duration = lastRead - first.at;
        double remaining = fill - (reelFill == null ? .2 : reelFill);
        if (duration < 300 || first.fill <= fill || remaining <= 0) return -1;
        return Math.max(0, Math.round(remaining * duration / (first.fill - fill)) - (now - lastRead));
    }

    Double secondsLeft(long now) {
        long remaining = remainingMillis(now);
        return remaining <= 0 ? null : Math.round(remaining / 100.0) / 10.0;
    }
}
