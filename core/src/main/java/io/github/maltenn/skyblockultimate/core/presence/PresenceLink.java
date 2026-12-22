package io.github.maltenn.skyblockultimate.core.presence;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.maltenn.skyblockultimate.api.presence.PresenceStatus;
import java.io.IOException;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.LockSupport;
import java.util.function.Consumer;

/** Only the worker touches the machine and the pipe. A mailbox replaces stale renders. */
final class PresenceLink {
    private record Request(String id, String payload, long retry) {}
    private final AtomicReference<Request> mailbox = new AtomicReference<>();
    private final DiscordTransport pipe;
    private final Consumer<Throwable> errors;
    private final Set<String> reported = new HashSet<>();
    private final Thread worker;
    private volatile boolean stopping;
    private volatile PresenceStatus status = PresenceStatus.OFF;
    private PresenceMachine machine = new PresenceMachine();
    private String app = "";
    private long nonce, retry, lastCheck;
    private boolean started;

    PresenceLink(DiscordTransport pipe, Consumer<Throwable> errors, boolean manual) {
        this.pipe = pipe;
        this.errors = errors;
        worker = manual ? null : Thread.ofPlatform().daemon().name("sbu-discord").unstarted(this::run);
    }

    PresenceStatus status() { return status; }

    void submit(String id, String payload, long generation) {
        if (stopping) return;
        mailbox.set(new Request(id, payload, generation));
        if (worker == null) return;
        if (!started) {
            started = true;
            worker.start();
        }
        LockSupport.unpark(worker);
    }

    private void run() {
        try {
            while (!stopping) {
                if (!step(System.nanoTime())) LockSupport.parkNanos(machine.sleepNanos(System.nanoTime()));
            }
        } finally {
            finish();
        }
    }

    boolean step(long now) {
        try {
            Request request = mailbox.getAndSet(null);
            if (request != null) {
                if (!app.equals(request.id()) || (retry != request.retry() && machine.online())) {
                    close();
                    machine = new PresenceMachine();
                    app = request.id();
                }
                if (retry != request.retry()) {
                    retry = request.retry();
                    machine.retry(now);
                }
                if (request.payload() == null || app.isEmpty()) machine.release(now);
                else machine.want(request.payload(), now);
            }
            if (machine.online() && now - lastCheck >= 5_000_000_000L) {
                lastCheck = now;
                if (pipe.gone()) throw new IOException("Discord endpoint disappeared");
            }
            var action = machine.next(now);
            status = machine.status();
            switch (action.kind()) {
                case NONE -> { return false; }
                case CONNECT -> connect(now);
                case SEND, CLEAR -> send(action.json());
                case DISCONNECT -> close();
            }
            return true;
        } catch (Throwable failure) {
            long failedAt = worker == null ? now : System.nanoTime();
            if (machine.online()) machine.lost(failedAt);
            else machine.connectFailed(failedAt);
            close();
            if (!(failure instanceof IOException)) report(failure);
            return false;
        } finally {
            status = machine.status();
        }
    }

    private void connect(long now) throws IOException {
        pipe.open();
        pipe.write(DiscordFrames.encode(DiscordFrames.HANDSHAKE, DiscordPayloads.handshake(app)));
        var frame = reply();
        JsonObject body = JsonParser.parseString(frame.json()).getAsJsonObject();
        String event = event(body);
        if (frame.op() == DiscordFrames.FRAME && event.equals("READY")) {
            machine.connected(now);
            lastCheck = now;
        } else if (event.equals("ERROR") || (frame.op() == DiscordFrames.CLOSE
                && body.has("code") && body.get("code").getAsInt() == 4000)) {
            machine.rejected(now);
            close();
        } else {
            throw new IOException("Discord handshake failed");
        }
    }

    private static String event(JsonObject body) {
        return body.has("evt") && !body.get("evt").isJsonNull() ? body.get("evt").getAsString() : "";
    }

    private void send(String json) throws IOException {
        pipe.write(DiscordFrames.encode(DiscordFrames.FRAME, DiscordPayloads.command(json, ++nonce)));
        var frame = reply();
        if (frame.op() != DiscordFrames.FRAME) throw new IOException("Discord closed");
        JsonObject body = JsonParser.parseString(frame.json()).getAsJsonObject();
        if (event(body).equals("ERROR")) {
            var data = body.has("data") ? body.getAsJsonObject("data") : body;
            String message = data.has("message") ? data.get("message").getAsString() : "Activity refused";
            if (reported.add(message)) System.getLogger("sbu-discord").log(System.Logger.Level.DEBUG, message);
        }
    }

    private DiscordFrames reply() throws IOException {
        while (true) {
            var frame = DiscordFrames.decode(pipe);
            if (frame.op() != DiscordFrames.PING) return frame;
            pipe.write(DiscordFrames.encode(DiscordFrames.PONG, frame.json()));
        }
    }

    private void report(Throwable error) {
        if (reported.add(error.toString())) errors.accept(error);
    }

    private void close() {
        try {
            pipe.close();
        } catch (Throwable error) {
            report(error);
        }
    }

    private void finish() {
        try {
            if (machine.online()) send(null);
        } catch (Throwable ignored) {
            // Best effort during client shutdown.
        } finally {
            close();
        }
    }

    void shutdown() {
        stopping = true;
        if (worker == null) {
            finish();
        } else if (started) {
            LockSupport.unpark(worker);
            try {
                worker.join(500);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            }
        }
    }
}
