package io.github.maltenn.skyblockultimate.core.render;

import io.github.maltenn.skyblockultimate.api.render.SteadyBlocks;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** Combines drawing requests on mutation so the platform tick only reads a cached rule. */
public final class SteadyBlockRegistry implements SteadyBlocks {
    private final ClientThread thread;
    private final Map<Entry, Rule> rules = new HashMap<>();
    private Rule current = Rule.NONE;
    private boolean available;
    private long version;

    public SteadyBlockRegistry(ClientThread thread) {
        this.thread = thread;
    }

    @Override
    public Handle show(Rule rule) {
        thread.check("SteadyBlocks.show");
        Entry entry = new Entry();
        rules.put(entry, Objects.requireNonNull(rule));
        merge();
        return entry;
    }

    private final class Entry implements Handle {
        @Override
        public void set(Rule rule) {
            thread.check("SteadyBlocks.set");
            if (rules.replace(this, Objects.requireNonNull(rule)) != null) merge();
        }

        @Override
        public void close() {
            thread.check("SteadyBlocks.close");
            if (rules.remove(this) != null) merge();
        }
    }

    private void merge() {
        version++;
        if (rules.size() <= 1) {
            current = rules.isEmpty() ? Rule.NONE : rules.values().iterator().next();
            return;
        }
        Set<String> centered = new HashSet<>();
        Set<String> steady = new HashSet<>();
        for (Rule rule : rules.values()) {
            centered.addAll(rule.centered());
            steady.addAll(rule.steady());
        }
        current = new Rule(centered, steady);
    }

    public Rule current() {
        thread.check("SteadyBlocks.current");
        return current;
    }

    public long version() {
        thread.check("SteadyBlocks.version");
        return version;
    }

    public int handles() {
        thread.check("SteadyBlocks.handles");
        return rules.size();
    }

    public void report(boolean value) {
        thread.check("SteadyBlocks.report");
        available = value;
    }

    @Override
    public boolean available() {
        thread.check("SteadyBlocks.available");
        return available;
    }
}
