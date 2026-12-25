package io.github.maltenn.skyblockultimate.core.command;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.CommandAliases;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.ErrorSink;
import io.github.maltenn.skyblockultimate.core.keys.KeyShare;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

public final class CommandAliasRegistry implements CommandAliases {
    private record Entry(Id owner, Provider provider) {}
    private record Listener(Id owner, Consumer<Use> action) {}
    private final ClientThread thread;
    private final ErrorSink errors;
    private final List<Entry> providers = new ArrayList<>();
    private final List<Listener> listeners = new ArrayList<>();

    public CommandAliasRegistry(ClientThread thread, ErrorSink errors) {
        this.thread = thread;
        this.errors = errors;
    }

    @Override public Subscription add(Id owner, Provider provider) {
        return register(providers, new Entry(owner, provider));
    }

    @Override public Subscription onUsed(Id owner, Consumer<Use> action) {
        return register(listeners, new Listener(owner, action));
    }

    private <T> Subscription register(List<T> entries, T entry) {
        thread.check("CommandAliases.register");
        entries.add(entry);
        return () -> {
            thread.check("CommandAliases.close");
            entries.remove(entry);
        };
    }

    public Optional<String> replace(String name, String rest) {
        thread.check("CommandAliases.replace");
        for (var entry : List.copyOf(providers)) {
            try {
                var answer = entry.provider.replace(name, rest);
                if (answer.isPresent()) return validate(entry.owner, name, rest, answer.get());
            } catch (RuntimeException | LinkageError | AssertionError e) {
                failed(entry, e);
                return Optional.empty();
            }
        }
        return Optional.empty();
    }

    // Recheck risk here too, since settings can come from outside the command editor.
    private static Optional<String> validate(Id owner, String name, String rest, String raw) {
        String text = raw.startsWith("/") ? raw.substring(1) : raw;
        if (text.isBlank() || text.length() > 256 || text.stripLeading().startsWith("/")
                || text.contains(";") || text.contains("&&") || text.indexOf('§') >= 0
                || text.chars().anyMatch(c -> Character.isISOControl(c) || c == 0x2028 || c == 0x2029)
                || KeyShare.risk(text).isPresent() && !PartyShort.allows(owner, name, rest, text)) return Optional.empty();
        return Optional.of(text);
    }

    public Map<String, String> names() {
        thread.check("CommandAliases.names");
        var result = new LinkedHashMap<String, String>();
        for (var entry : List.copyOf(providers)) {
            try {
                Map.copyOf(entry.provider.names()).forEach(result::putIfAbsent);
            } catch (RuntimeException | LinkageError | AssertionError e) {
                failed(entry, e);
            }
        }
        return result;
    }

    private void failed(Entry entry, Throwable error) {
        providers.remove(entry);
        errors.report(entry.owner, "command aliases", error);
    }

    public void used(Use use) {
        thread.check("CommandAliases.used");
        for (var listener : List.copyOf(listeners)) {
            try {
                listener.action.accept(use);
            } catch (RuntimeException | LinkageError | AssertionError e) {
                errors.report(listener.owner, "command alias used", e);
            }
        }
    }
}
