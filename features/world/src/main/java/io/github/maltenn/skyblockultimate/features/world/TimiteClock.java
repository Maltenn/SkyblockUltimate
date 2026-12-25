package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.TimiteSignals.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.Arrays;

final class TimiteClock {
    /** Source: SkyHanni TimiteHelper. Defaults until the server supplies a sample. */
    private final Samples young = new Samples(2000, 500, 6000);
    private final Samples timite = new Samples(1800, 500, 6000);
    private final Samples expire = new Samples(31000, 10000, 60000);
    private Vec3 position;
    private Ore stage;
    private long start, last;

    private static final class Samples {
        final int[] recent = new int[9];
        final int fallback, min, max;
        int count, next, median;

        Samples(int fallback, int min, int max) {
            median = this.fallback = fallback;
            this.min = min;
            this.max = max;
        }

        void add(long ms) {
            if (ms < min || ms > max) return;
            recent[next] = (int) ms;
            next = (next + 1) % recent.length;
            count = Math.min(count + 1, recent.length);
            int[] sorted = Arrays.copyOf(recent, count);
            Arrays.sort(sorted);
            median = (sorted[(count - 1) / 2] + sorted[count / 2]) / 2;
        }

        String encode() { return median + "," + count; }

        void restore(String field, String key) {
            if (!field.startsWith(key)) throw new IllegalArgumentException();
            String[] parts = field.substring(key.length()).split(",", -1);
            if (parts.length != 2) throw new IllegalArgumentException();
            int ms = Integer.parseInt(parts[0]), n = Integer.parseInt(parts[1]);
            if (ms < min || ms > max || n < 0 || n > recent.length || n == 0 && ms != fallback)
                throw new IllegalArgumentException();
            // Only the summary survives restart. Seed the window until fresh observations replace it.
            for (int i = 0; i < n; i++) add(ms);
        }
    }

    static TimiteClock parse(String saved) {
        var clock = new TimiteClock();
        if (saved == null || saved.isEmpty()) return clock;
        try {
            String[] parts = saved.split(";", -1);
            if (parts.length != 3) return clock;
            clock.young.restore(parts[0], "young=");
            clock.timite.restore(parts[1], "timite=");
            clock.expire.restore(parts[2], "expire=");
            return clock;
        } catch (IllegalArgumentException invalid) {
            return new TimiteClock();
        }
    }

    String encode() {
        return "young=" + young.encode() + ";timite=" + timite.encode() + ";expire=" + expire.encode();
    }

    void forget() {
        for (var samples : new Samples[]{young, timite, expire}) {
            samples.count = samples.next = 0;
            samples.median = samples.fallback;
        }
    }

    int expiry() { return expire.median; }
    void expired(long age) { expire.add(age); }
    private Samples times(Ore source) { return source == Ore.YOUNGITE ? young : timite; }
    int learned(Ore source) { return times(source).count >= 3 ? times(source).median : 0; }
    Vec3 position() { return position; }
    void end() { position = null; }

    void tick(long now) {
        if (now - last > 400 || now < last) end();
    }

    boolean use(BlockUsed event) {
        boolean running = position != null;
        tick(event.atMillis());
        if (!event.position().equals(position)) end();
        Ore ore = ore(event.block());
        if (ore != Ore.YOUNGITE && ore != Ore.TIMITE) return running && position == null;
        boolean started = position == null || stage != ore;
        if (started) {
            position = event.position();
            stage = ore;
            start = event.atMillis();
        }
        last = event.atMillis();
        return started;
    }

    record Evolution(Ore to, long ms, long learned) {}

    Evolution change(BlockChanged event) {
        tick(event.atMillis());
        if (!event.position().equals(position)) return null;
        Ore to = ore(event.to());
        if (stage != ore(event.from()) || !evolves(stage, to)) {
            end();
            return null;
        }
        long ms = event.atMillis() - start;
        Samples samples = times(stage);
        samples.add(ms);
        stage = to;
        start = event.atMillis();
        return new Evolution(to, ms, samples.median);
    }

    static Ore target(String choice, boolean chrono) {
        return choice.equals("obsolite") || choice.equals("auto") && chrono ? Ore.OBSOLITE : Ore.TIMITE;
    }

    boolean at(Ore target) { return position != null && stage == target; }

    long left(long now, Ore target) {
        if (position == null || stage.compareTo(target) >= 0) return 0;
        return Math.max(0, (start + times(stage).median - now + 99) / 100);
    }

    static String seconds(long tenths) { return tenths / 10 + "." + tenths % 10 + "s"; }

    String cue(Ore target, long left) {
        if (position == null) return "";
        if (at(target)) return target == Ore.TIMITE ? "Stop · Timite" : "Stop · Obsolite";
        if (stage == Ore.OBSOLITE) return "Obsolite · needs Chrono Pickaxe";
        return left == 0 ? "Any moment" : seconds(left);
    }
}
