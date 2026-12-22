package io.github.maltenn.skyblockultimate.core.item;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.ErrorSink;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

public final class MenuButtonRegistry implements MenuButtons {
    private record Entry(Id owner, Provider provider) {}
    private record Listener(Id owner, Consumer<MenuButton> action) {}
    private final ClientThread thread;
    private final ErrorSink errors;
    private final List<Entry> providers = new ArrayList<>();
    private final List<Listener> listeners = new ArrayList<>();
    private long revision;
    private String layout = "top";

    public MenuButtonRegistry(ClientThread thread, ErrorSink errors) {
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
        thread.check("MenuButtons.invalidate");
        revision++;
    }

    public long revision() { return revision; }
    public String layout() { return layout; }

    @Override public Subscription onUsed(Id owner, Consumer<MenuButton> action) {
        thread.check("MenuButtons.onUsed");
        var listener = new Listener(owner, action);
        listeners.add(listener);
        return () -> {
            thread.check("MenuButtons.close");
            listeners.remove(listener);
        };
    }

    private final java.util.Map<MenuButton, Id> owners = new java.util.WeakHashMap<>();

    public void used(MenuButton button) {
        used(owners.get(button), button);
    }

    public void used(Id owner, MenuButton button) {
        thread.check("MenuButtons.used");
        for (var listener : List.copyOf(listeners)) {
            if (owner != null && !owner.equals(listener.owner)) continue;
            try {
                listener.action.accept(button);
            } catch (RuntimeException | LinkageError | AssertionError e) {
                errors.report(listener.owner, "menu button used", e);
            }
        }
    }

    public List<MenuButton> buttons(Optional<Menu> menu) {
        return buttons(menu, null);
    }

    public List<MenuButton> buttons(Optional<Menu> menu, String placement) {
        var result = new LinkedHashMap<String, MenuButton>();
        layout = "top";
        visit(entry -> {
            var provider = entry.provider;
            if (placement != null && !placement.equals(provider.layout())) return;
            var buttons = List.copyOf(provider.buttons(menu));
            if (result.isEmpty()) layout = provider.layout();
            for (var button : buttons) {
                if (result.size() == ("side".equals(layout) ? 27 : 16)) break;
                if (result.putIfAbsent(button.id(), button) == null) owners.put(button, entry.owner);
            }
        });
        return List.copyOf(result.values());
    }

    public void closed() { visit(entry -> entry.provider.closed()); }

    private void visit(Consumer<Entry> action) {
        thread.check("MenuButtons.visit");
        for (var entry : List.copyOf(providers)) {
            try {
                action.accept(entry);
            } catch (RuntimeException | LinkageError | AssertionError e) {
                providers.remove(entry);
                errors.report(entry.owner, "menu buttons", e);
            }
        }
    }
}
