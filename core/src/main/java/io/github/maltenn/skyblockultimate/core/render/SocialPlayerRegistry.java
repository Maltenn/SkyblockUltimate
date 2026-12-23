package io.github.maltenn.skyblockultimate.core.render;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.render.SocialPlayers;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public final class SocialPlayerRegistry implements SocialPlayers {
    private final ClientThread thread;
    private final List<Entry> entries = new ArrayList<>();
    private Runnable refresh = () -> {};
    private boolean available;

    public SocialPlayerRegistry(ClientThread thread) {
        this.thread = thread;
    }

    public void install(boolean applied, Runnable refreshScreen) {
        thread.check("SocialPlayers.install");
        refresh = refreshScreen;
        report(applied);
    }

    public void report(boolean applied) {
        thread.check("SocialPlayers.report");
        if (available == applied) return;
        available = applied;
        for (Entry entry : List.copyOf(entries)) entry.health.accept(applied);
    }

    @Override public boolean available() {
        thread.check("SocialPlayers.available");
        return available;
    }

    public boolean active() {
        thread.check("SocialPlayers.active");
        return available && !entries.isEmpty();
    }

    @Override public Subscription filter(Consumer<Boolean> health) {
        thread.check("SocialPlayers.filter");
        health.accept(available);
        Entry entry = new Entry(health);
        entries.add(entry);
        if (available && entries.size() == 1) refresh.run();
        return entry;
    }

    private final class Entry implements Subscription {
        private final Consumer<Boolean> health;

        Entry(Consumer<Boolean> health) {
            this.health = health;
        }

        @Override public void close() {
            thread.check("SocialPlayers.close");
            if (entries.remove(this) && entries.isEmpty()) refresh.run();
        }
    }
}
