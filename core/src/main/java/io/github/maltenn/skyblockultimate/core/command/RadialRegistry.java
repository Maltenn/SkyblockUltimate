package io.github.maltenn.skyblockultimate.core.command;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.MenuButton;
import io.github.maltenn.skyblockultimate.api.command.RadialMenus;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.ErrorSink;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public final class RadialRegistry implements RadialMenus {
    private record Entry(Id owner, Provider provider) {}
    private record Listener(Id owner, Consumer<MenuButton> action) {}
    private final ClientThread thread;
    private final ErrorSink errors;
    private final List<Entry> providers = new ArrayList<>();
    private final List<Listener> listeners = new ArrayList<>();
    private long revision;

    public RadialRegistry(ClientThread thread, ErrorSink errors) {
        this.thread = thread;
        this.errors = errors;
    }

    @Override public Subscription add(Id owner, Provider provider) {
        invalidate();
        var entry = new Entry(owner, provider);
        providers.add(entry);
        return () -> {
            invalidate();
            providers.remove(entry);
        };
    }

    @Override public void invalidate() {
        thread.check("RadialMenus.invalidate");
        revision++;
    }

    public long revision() { thread.check("RadialMenus.revision"); return revision; }

    @Override public Subscription onUsed(Id owner, Consumer<MenuButton> action) {
        thread.check("RadialMenus.onUsed");
        var listener = new Listener(owner, action);
        listeners.add(listener);
        return () -> {
            thread.check("RadialMenus.close");
            listeners.remove(listener);
        };
    }

    public void used(MenuButton button) {
        thread.check("RadialMenus.used");
        for (var listener : List.copyOf(listeners)) {
            try {
                listener.action.accept(button);
            } catch (RuntimeException | LinkageError | AssertionError e) {
                errors.report(listener.owner, "radial selection", e);
            }
        }
    }

    public List<MenuButton> open() {
        thread.check("RadialMenus.open");
        var result = new ArrayList<MenuButton>(8);
        for (var entry : List.copyOf(providers)) {
            try {
                for (var slice : List.copyOf(entry.provider.slices())) {
                    result.add(slice);
                    if (result.size() == 8) return List.copyOf(result);
                }
            } catch (RuntimeException | LinkageError | AssertionError e) {
                errors.report(entry.owner, "radial slices", e);
            }
        }
        return List.copyOf(result);
    }
}
