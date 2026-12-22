package io.github.maltenn.skyblockultimate.core.presence;

import io.github.maltenn.skyblockultimate.api.presence.PresenceStatus;

/** Single worker state. Times are monotonic nanoseconds, including across clock wrap. */
final class PresenceMachine {
    private static final long SECOND = 1_000_000_000L;
    private static final int[] DELAYS = {5, 10, 20, 40, 80, 120};
    enum Kind { NONE, CONNECT, SEND, CLEAR, DISCONNECT }
    record Action(Kind kind, String json) {}
    private static final Action NONE = new Action(Kind.NONE, null);
    private static final Action CONNECT = new Action(Kind.CONNECT, null);
    private static final Action CLEAR = new Action(Kind.CLEAR, null);
    private static final Action DISCONNECT = new Action(Kind.DISCONNECT, null);

    private boolean connected, rejected, connecting, released, sent;
    private long lastSentNanos, nextAttemptNanos, closedSinceNanos;
    private int backoffIndex;
    private String pending, lastSentPayload;

    PresenceStatus status() {
        if (pending == null) return PresenceStatus.OFF;
        if (rejected) return PresenceStatus.REJECTED;
        if (connected) return PresenceStatus.CONNECTED;
        return connecting ? PresenceStatus.CONNECTING : PresenceStatus.WAITING;
    }

    boolean online() { return connected; }

    long sleepNanos(long now) {
        if (connected || released) return 250_000_000L;
        if (pending == null || rejected) return Long.MAX_VALUE;
        return Math.max(1, nextAttemptNanos - now);
    }

    void want(String json, long now) {
        if (released && now - closedSinceNanos >= 60 * SECOND) backoffIndex = 0;
        released = false;
        pending = json;
    }

    void release(long now) {
        if (!released) closedSinceNanos = now;
        released = true;
        pending = null;
    }

    void connected(long now) {
        connected = true;
        connecting = false;
        backoffIndex = 0;
        lastSentPayload = null;
        sent = false;
    }

    void connectFailed(long now) {
        connecting = connected = false;
        nextAttemptNanos = now + SECOND * DELAYS[backoffIndex];
        if (backoffIndex < DELAYS.length - 1) backoffIndex++;
    }

    void lost(long now) { connectFailed(now); }

    void rejected(long now) {
        connecting = connected = false;
        rejected = true;
    }

    void retry(long now) {
        rejected = false;
        backoffIndex = 0;
        nextAttemptNanos = now;
    }

    Action next(long now) {
        if (released && now - closedSinceNanos >= 60 * SECOND) {
            released = false;
            backoffIndex = 0;
            if (connected) {
                connected = false;
                return DISCONNECT;
            }
        }
        if (!connected) {
            if (pending == null || rejected || connecting || (backoffIndex > 0 && now - nextAttemptNanos < 0)) {
                return NONE;
            }
            connecting = true;
            return CONNECT;
        }
        if (pending == null && (!released || now - closedSinceNanos < 10 * SECOND)) return NONE;
        if (java.util.Objects.equals(pending, lastSentPayload)) return NONE;
        if (sent && now - lastSentNanos < 15 * SECOND) return NONE;
        sent = true;
        lastSentNanos = now;
        lastSentPayload = pending;
        return pending == null ? CLEAR : new Action(Kind.SEND, pending);
    }

}
