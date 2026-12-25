package io.github.maltenn.skyblockultimate.features.combat;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.EnumMap;
import java.util.Optional;
import java.util.Set;

/** Uses death times, even when a delayed scheduler drains several kills together. */
final class KillCheck {
    enum Kind { WRONG_TARGET, UNCOUNTED, NO_QUEST }
    record Warning(Kind kind, SlayerLevels quest, SlayerLevels mobLine, String mob,
                   int kills, long seconds, String reason) {}
    private record Kill(long at, String name, Set<SlayerLevels> lines, boolean exact) {}

    private final Deque<Kill> pending = new ArrayDeque<>();
    private final Deque<Kill> targets = new ArrayDeque<>();
    private final Deque<Long> streak = new ArrayDeque<>();
    private final Deque<Long> steps = new ArrayDeque<>();
    private SlayerLevels quest;
    private boolean fighting, exact, warned;
    private String reason;
    private long endedAt, wrong, current = -1;
    private int kills, uncountedKills;
    private long grace;

    KillCheck(int kills, int uncountedKills, long graceSeconds) {
        limits(kills, uncountedKills, graceSeconds);
    }

    void limits(int kills, int uncountedKills, long graceSeconds) {
        this.kills = kills;
        this.uncountedKills = uncountedKills;
        grace = graceSeconds * 1000;
    }

    void quest(Optional<SlayerLevels> line, String progress, long now) {
        if (quest != line.orElse(null)) {
            if (line.isPresent()) started(now);
            else if (reason == null) ended("none", now);
            quest = line.orElse(null);
        }
        fighting = SlayerTracker.fighting(progress);
        var m = SlayerTracker.SLAYER_PROGRESS.compiled().matcher(progress);
        exact = m.matches() && (m.group("unit").startsWith("Kill") || !rounded(m.group("current")));
        if (!exact) streak.clear();
        if (fighting) clearSamples();
    }

    private static boolean rounded(String amount) {
        return "kKmM".indexOf(amount.charAt(amount.length() - 1)) >= 0;
    }

    boolean progress(long amount, long now) {
        boolean changed = current >= 0 && amount != current;
        if (changed && amount < current) clearQuest();
        else if (changed) {
            steps.addLast(now);
            streak.clear();
        }
        current = amount;
        return changed;
    }

    void ended(String why, long now) {
        if (reason == null) {
            clearQuest();
            endedAt = now;
            reason = why;
        } else if (reason.equals("none")) {
            reason = why;
        }
    }

    void started(long now) {
        clearQuest();
        fighting = false;
        reason = null;
        warned = false;
    }

    void reset() {
        started(0);
        quest = null;
        exact = false;
    }

    private void clearSamples() {
        pending.clear();
        targets.clear();
        streak.clear();
        steps.clear();
    }

    private void clearQuest() {
        clearSamples();
        current = -1;
        wrong = 0;
    }

    void kill(String name, Set<SlayerLevels> lines, long now) {
        if (fighting || !MobLines.eligible(name)) return;
        if (quest == null) {
            if (reason == null || warned || lines.isEmpty() || now - endedAt < grace) return;
        } else if (reason != null) return; // End chat preceded the sidebar disappearing.
        pending.addLast(new Kill(now, name, lines, exact));
    }

    private void expire(long time) {
        while (!targets.isEmpty() && time - targets.getFirst().at > 30_000) targets.removeFirst();
        while (!streak.isEmpty() && time - streak.getFirst() > 60_000) streak.removeFirst();
        while (!steps.isEmpty() && time - steps.getFirst() > 1500) steps.removeFirst();
    }

    Optional<Warning> settle(long now) {
        return settle(now, true, true, true);
    }

    Optional<Warning> settle(long now, boolean targetOn, boolean streakOn, boolean gapOn) {
        Warning result = null;
        while (!pending.isEmpty() && now - pending.getFirst().at >= 2000) {
            Kill k = pending.removeFirst();
            expire(k.at);
            if (!steps.isEmpty() && steps.getFirst() <= k.at + 2000) continue;
            if (now - k.at > 60_000) continue;
            if (quest == null) {
                if (now - k.at > 30_000) continue;
                targets.addLast(k);
                if (!warned && gapOn && targets.size() >= kills) {
                    result = warning(Kind.NO_QUEST, k, (now - endedAt) / 1000);
                    warned = true;
                }
                continue;
            }
            if (k.exact && exact && steps.isEmpty()) streak.addLast(k.at);
            boolean other = !k.lines.isEmpty() && !k.lines.contains(quest);
            if (other) wrong++;
            if (other && now - k.at <= 30_000) {
                targets.addLast(k);
                if (targetOn && targets.size() >= kills) {
                    result = warning(Kind.WRONG_TARGET, k, (k.at - targets.getFirst().at) / 1000);
                    targets.clear();
                }
            }
            if (result == null && streakOn && streak.size() >= uncountedKills) {
                result = new Warning(Kind.UNCOUNTED, quest, null, k.name, streak.size(),
                        (k.at - streak.getFirst()) / 1000, "");
            }
        }
        // The oldest pending death may still need a step from before it.
        expire(pending.isEmpty() ? now : pending.getFirst().at);
        return Optional.ofNullable(result);
    }

    private Warning warning(Kind kind, Kill last, long seconds) {
        var counts = new EnumMap<SlayerLevels, Integer>(SlayerLevels.class);
        for (var kill : targets) {
            for (var line : kill.lines) counts.merge(line, 1, Integer::sum);
        }
        var best = counts.entrySet().stream().max(java.util.Map.Entry.comparingByValue()).orElseThrow();
        return new Warning(kind, quest, best.getKey(), last.name, targets.size(), seconds, reason);
    }

    int streak() { return streak.size(); }
    long wrongKills() { return wrong; }
}
