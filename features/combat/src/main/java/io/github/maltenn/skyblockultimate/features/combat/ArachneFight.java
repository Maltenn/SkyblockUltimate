package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.features.combat.ArachneCountdown.Kind;
import java.util.ArrayList;
import java.util.List;

final class ArachneFight {
    enum State { IDLE, SUMMONING, ALIVE, BROOD, DOWN, BORED }
    record Result(Kind kind, boolean runic, long millis, boolean startKnown, Long damage, Integer position) {}
    record Edges(List<Integer> thresholds, boolean returned) {}

    State state = State.IDLE;
    Kind kind = Kind.UNKNOWN;
    boolean runic;
    boolean startKnown;
    long venom;
    long brood;
    long ended;
    Long hp;
    Long maxHp;
    Result result;
    private long started;
    private boolean placed;
    private double previous = Double.NaN;
    private int next = 50;

    boolean running() { return state == State.ALIVE || state == State.BROOD; }
    long seconds(long now) { return Math.max(0, now - started) / 1000; }
    long despawn(long now) { return Math.max(0, 600 - seconds(now)); }

    void summon(Kind placement) {
        placed = placement != Kind.UNKNOWN;
        kind = placement;
        state = State.SUMMONING;
    }

    void start(Kind arrival, long now) {
        if (running()) return;
        state = State.ALIVE;
        confirm(arrival, now);
    }

    void confirm(Kind arrival, long now) {
        if (!placed && arrival != Kind.UNKNOWN) kind = arrival;
        started = now;
        startKnown = true;
    }

    Edges sighting(Mob boss, int count, long now) {
        if (boss != null && (state == State.IDLE || state == State.SUMMONING)) {
            start(kind, now);
            startKnown = false;
        }
        if (!running()) return new Edges(List.of(), false);
        boolean returned = brood > 0 && count == 0 && boss == null;
        state = count > brood || (count > 0 && boss == null) ? State.BROOD : State.ALIVE;
        brood = count;
        hp = null;
        maxHp = null;
        if (boss == null) return new Edges(List.of(), returned);

        long max = boss.maxHealth().orElse(0);
        if (kind == Kind.UNKNOWN) {
            int level = boss.level().orElse(0);
            kind = level == 500 || level == 143 || max >= 100_000 ? Kind.CRYSTAL : Kind.CALLING;
        }
        long runicMax = kind == Kind.CRYSTAL ? 400_000 : 80_000;
        if (Math.abs(max - runicMax) <= runicMax / 100) runic = true;
        if (max <= 0 || boss.health().isEmpty()) return new Edges(List.of(), false);
        maxHp = max;
        hp = boss.health().getAsLong();
        double percent = hp * 100.0 / max;
        List<Integer> crossed = new ArrayList<>(2);
        while (next > 0 && percent <= next) {
            if (previous > next) crossed.add(next);
            next = next == 50 ? 20 : 0;
        }
        previous = percent;
        return new Edges(crossed, false);
    }

    void venom(long now) {
        if (running() && now >= started) venom++;
    }

    void down(long now) {
        if (!running()) return;
        result = new Result(kind, runic, Math.max(0, now - started), startKnown, null, null);
        ended = now;
        state = State.DOWN;
    }

    void bored(long now) {
        if (!running()) return;
        ended = now;
        state = State.BORED;
    }

    boolean damage(long damage, int position, long now) {
        if (result == null || result.damage != null || now < ended || now - ended > 15000) return false;
        result = new Result(kind, runic, result.millis, startKnown, damage, position);
        return true;
    }
}
