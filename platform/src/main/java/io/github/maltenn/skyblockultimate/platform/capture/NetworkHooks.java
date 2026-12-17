package io.github.maltenn.skyblockultimate.platform.capture;

import io.github.maltenn.skyblockultimate.core.health.HookWatch;
import io.github.maltenn.skyblockultimate.domain.net.NetworkWindow;
import java.util.List;

/** Primitive arrival ring. Only the client thread touches watches or the accumulator. */
public final class NetworkHooks {
    public interface CommonApplied {}
    public interface ListenerApplied {}

    private static final List<HookWatch> WATCHES = List.of(new HookWatch("server tick hook"),
            new HookWatch("world time hook"), new HookWatch("pong hook"));
    private static final int SIZE = 512;
    private static final byte TICK = 0, TIME = 1, PONG = 2;
    private static final byte[] kinds = new byte[SIZE];
    private static final long[] values = new long[SIZE], stamps = new long[SIZE];
    private static int head, count;
    private static long dropped, generation;

    private NetworkHooks() {}

    public static synchronized List<HookWatch> watches() {
        return WATCHES;
    }

    public static synchronized boolean installed(boolean commonApplied, boolean listenerApplied) {
        WATCHES.get(TICK).applied(commonApplied);
        WATCHES.get(TIME).applied(listenerApplied);
        WATCHES.get(PONG).applied(listenerApplied);
        return commonApplied && listenerApplied;
    }

    static synchronized long generation() {
        return generation;
    }

    static synchronized long dropped() {
        return dropped;
    }

    static synchronized void reset() {
        generation++;
        head = count = 0;
        dropped = 0;
    }

    public static synchronized void serverTick(int id) {
        add(TICK, id);
    }

    public static synchronized void gameTime(long value) {
        add(TIME, value);
    }

    public static synchronized void pong(long rttMillis) {
        add(PONG, rttMillis);
    }

    private static synchronized void add(byte kind, long value) {
        if (count == SIZE) {
            head = (head + 1) % SIZE;
            count--;
            dropped++;
        }
        int i = (head + count++) % SIZE;
        kinds[i] = kind;
        values[i] = value;
        stamps[i] = System.nanoTime();
    }

    static synchronized void drain(NetworkWindow window) {
        int seen = 0;
        while (count > 0) {
            int i = head;
            head = (head + 1) % SIZE;
            count--;
            seen |= 1 << kinds[i];
            switch (kinds[i]) {
                case TICK -> window.serverTick((int) values[i], stamps[i]);
                case TIME -> window.gameTime(values[i], stamps[i]);
                case PONG -> window.pong(values[i], stamps[i]);
            }
        }
        for (int i = 0; i < WATCHES.size(); i++) {
            if ((seen & (1 << i)) != 0) WATCHES.get(i).fired();
        }
    }
}
