package io.github.maltenn.skyblockultimate.core.text;

import io.github.maltenn.skyblockultimate.api.text.ChatMotion;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.ui.anim.Motion;
import java.util.ArrayList;
import java.util.List;
import java.util.function.LongSupplier;

/** Distances in rows, independent of the chat scale. Only arrivals and active draws read the clock. */
public final class ChatMotionRegistry implements ChatMotion {
    private final ClientThread thread;
    private final LongSupplier nanos;
    private final List<Request> requests = new ArrayList<>();
    private int tick;
    private int rows;
    private float distance;
    private long start;
    private boolean opening;
    private long opened;

    public ChatMotionRegistry(ClientThread thread, LongSupplier nanos) {
        this.thread = thread;
        this.nanos = nanos;
    }

    @Override
    public Handle apply(boolean messages, boolean input, int millis) {
        Request request = new Request();
        request.set(messages, input, millis);
        return request;
    }

    private final class Request implements Handle {
        boolean messages;
        boolean input;
        long duration;
        boolean closed;

        @Override
        public void set(boolean glide, boolean settle, int millis) {
            thread.check("ChatMotion.set");
            if (closed) return;
            messages = glide;
            input = settle;
            duration = Math.clamp(millis, 60, 250) * 1_000_000L;
            requests.remove(this);
            requests.add(this);
            reset();
        }

        @Override
        public void close() {
            thread.check("ChatMotion.close");
            if (closed) return;
            closed = true;
            if (requests.getLast() == this) reset();
            requests.remove(this);
        }
    }

    public void reset() {
        rows = 0;
        distance = 0;
        opening = false;
    }

    public void arrive(int guiTick, int count) {
        if (requests.isEmpty() || !requests.getLast().messages || count < 1) return;
        if (tick != guiTick) {
            tick = guiTick;
            rows = 0;
        }
        rows += Math.min(count, 4);
        if (rows > 3) {
            distance = 0;
            return;
        }
        long now = nanos.getAsLong();
        distance = Math.min(2, count + remaining(now - start) * distance);
        start = now;
    }

    private float remaining(long elapsed) {
        return 1 - Motion.spring((float) elapsed / requests.getLast().duration, 0);
    }

    public float lines() {
        if (distance == 0) return 0;
        float left = distance * remaining(nanos.getAsLong() - start);
        if (left == 0) distance = 0;
        return left;
    }

    public void open() {
        opening = !requests.isEmpty() && requests.getLast().input;
        if (opening) opened = nanos.getAsLong();
    }

    public float input() {
        if (!opening) return 0;
        float left = remaining(nanos.getAsLong() - opened);
        if (left == 0) opening = false;
        return left;
    }
}
