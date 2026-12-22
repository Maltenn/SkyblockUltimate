package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.api.skyblock.DojoPatterns.*;

import java.util.*;

final class DojoRun {
    enum Phase { IDLE, ARENA, TEST, ENDED, ABANDONED }
    Phase phase = Phase.IDLE;
    DojoTest test;
    Long points;
    String gain, difficulty, time, result;
    long started, ended, missingSince = -1;
    private int highest = -1;
    int previousRank;
    private boolean stale;

    static long number(String text) { return Long.parseLong(text.replace(",", "")); }
    boolean active() { return phase == Phase.TEST; }

    long seconds() {
        if (time == null) return 0;
        int m = time.indexOf('m');
        long minutes = m < 0 ? 0 : number(time.substring(0, m));
        return minutes * 60 + (time.endsWith("s") ? number(time.substring(m + 1, time.length() - 1).strip()) : 0);
    }

    void begin(DojoTest name, long now) {
        phase = name == null ? Phase.ARENA : Phase.TEST;
        test = name;
        started++;
        missingSince = now;
        highest = -1;
        stale = false;
        gain = difficulty = time = result = null;
        points = null;
    }

    void chat(String line, long now) {
        if (line.contains("Master Tao")) {
            if (START.compiled().matcher(line).matches()) begin(null, now);
            var protection = PROTECTION.compiled().matcher(line);
            if (protection.matches() && protection.group("leave") != null) finish("abandoned", now);
        } else if (line.contains("Test of")) {
            var objective = TEST.compiled().matcher(line);
            if (objective.matches()) begin(DojoTest.valueOf(objective.group("test")), now);
        } else if (line.contains("CHALLENGE")) {
            var end = END.compiled().matcher(line);
            if (end.matches()) finish(end.group("result").toLowerCase(Locale.ROOT), now);
        }
    }

    void finish(String outcome, long now) {
        if (!active() && phase != Phase.ARENA) return;
        phase = outcome.equals("abandoned") || test == null ? Phase.ABANDONED : Phase.ENDED;
        ended = now;
        result = outcome;
        stale = true;
    }

    void tick(long now) {
        if (missingSince >= 0 && now - missingSince >= 5000) finish("abandoned", now);
    }

    // Returns only a newly crossed rank. The first score establishes the high water mark.
    boolean sidebar(List<String> lines, long now) {
        DojoTest challenge = null;
        String clock = null, level = null, delta = null;
        Long score = null;
        for (String line : lines) {
            var c = CHALLENGE.compiled().matcher(line);
            var p = POINTS.compiled().matcher(line);
            var t = TIME.compiled().matcher(line);
            var d = DIFFICULTY.compiled().matcher(line);
            if (c.matches()) challenge = DojoTest.valueOf(c.group("test"));
            if (p.matches()) {
                score = number(p.group("points"));
                delta = p.group("gain");
            }
            if (t.matches()) clock = t.group("time");
            if (d.matches()) level = d.group("difficulty");
        }
        if (challenge == null && score == null) {
            stale = false;
            if (missingSince < 0) missingSince = now;
        } else {
            if (stale && (challenge == null || challenge == test)) return false;
            if (challenge != null && (!active() || challenge != test)) begin(challenge, now);
            missingSince = -1;
        }
        if (!active()) return false;
        difficulty = level;
        time = clock;
        if (score == null) return false;
        points = score;
        if (delta != null) gain = delta;
        int index = DojoRanks.RANKS.indexOf(DojoRanks.rank(score).name());
        previousRank = highest;
        boolean up = highest >= 0 && index > highest;
        highest = Math.max(index, highest);
        return up;
    }
}
