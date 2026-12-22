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

    /** Heartbeats between their arrival and their turn on the client thread. */
    private static final int WAITING = 256;
    private static final int[] beatIds = new int[WAITING];
    private static final long[] beatStamps = new long[WAITING];
    private static int beatHead, beatsWaiting, lastBeat;
    private static boolean beatSeen;
    private static long beats;
    private static HeartbeatSink heartbeatSink;

    interface HeartbeatSink {
        void accept(long count, long atMillis);
    }

    private NetworkHooks() {}

    static synchronized void heartbeats(HeartbeatSink sink) {
        heartbeatSink = sink;
    }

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
        beatHead = beatsWaiting = 0;
        beatSeen = false;
        beats = 0;
    }

    public static synchronized void serverTick(int id) {
        add(TICK, id);
        if (beatsWaiting == WAITING) {
            beatHead = (beatHead + 1) % WAITING;
            beatsWaiting--;
        }
        int i = (beatHead + beatsWaiting++) % WAITING;
        beatIds[i] = id;
        beatStamps[i] = System.nanoTime();
    }

    /** The same heartbeat on the client thread. Counts always, hands on only what is listened to. */
    public static void heartbeat(int id) {
        HeartbeatSink sink;
        long count, stamp;
        synchronized (NetworkHooks.class) {
            stamp = arrival(id);
            if (beatSeen && id == lastBeat) return;
            beatSeen = true;
            lastBeat = id;
            count = ++beats;
            sink = heartbeatSink;
        }
        if (sink == null) return;
        try {
            sink.accept(count, stamp / 1_000_000);
        } catch (RuntimeException | LinkageError e) {
            // Thrown out of a packet handler it would disconnect the player.
            heartbeats(null);
            System.getLogger(NetworkHooks.class.getName()).log(System.Logger.Level.WARNING,
                    "Per-tick timing disabled", e);
        }
    }

    /** Matched by id, so a reset while packets wait cannot shift every later stamp. */
    private static long arrival(int id) {
        for (int n = 0; n < beatsWaiting; n++) {
            int i = (beatHead + n) % WAITING;
            if (beatIds[i] == id) {
                beatHead = (i + 1) % WAITING;
                beatsWaiting -= n + 1;
                return beatStamps[i];
            }
        }
        return System.nanoTime();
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
