package io.github.maltenn.skyblockultimate.platform.menu;

import io.github.maltenn.skyblockultimate.api.item.MenuButtons.MenuButton;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.State;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.ClientMenus;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Keeps one subscription across changes of chest size and title. */
public final class ClientMenuHost implements ClientMenus {
    private static final Logger LOG = LoggerFactory.getLogger("skyblockultimate");
    private Handle active;
    private final java.util.function.BiConsumer<Id, MenuButton> deliver;

    public ClientMenuHost(java.util.function.BiConsumer<Id, MenuButton> deliver) {
        this.deliver = deliver;
    }

    @Override
    public Optional<Subscription> open(Id owner, Model model) {
        var client = Minecraft.getInstance();
        if (active != null || client.player == null || client.player.containerMenu != client.player.inventoryMenu) {
            return Optional.empty();
        }
        var handle = new Handle(owner, model, client);
        active = handle;
        handle.update(() -> {});
        return Optional.ofNullable(active);
    }

    final class Handle implements Subscription {
        private final Id owner;
        private final Model model;
        private final Minecraft client;
        private ClientMenuScreen screen;
        private long version;
        private boolean failed;

        Handle(Id owner, Model model, Minecraft client) {
            this.owner = owner;
            this.model = model;
            this.client = client;
        }

        Id owner() { return owner; }
        void tick() { update(model::tick); }
        void click(int slot, int button) {
            update(() -> {
                var command = button == 0 ? model.command(slot) : Optional.<String>empty();
                if (command.isEmpty()) {
                    model.click(slot, button);
                    return;
                }
                var action = new MenuButton("client_" + owner.value().replace('.', '_'), "Open",
                        "minecraft:chest", command.get(), State.NORMAL, false);
                close();
                deliver.accept(owner, action);
            });
        }

        private void update(Runnable action) {
            if (active != this) return;
            try {
                action.run();
                if (active != this) return;
                long next = model.version();
                if (screen != null && next == version) return;
                version = next;
                int rows = model.rows();
                String title = model.title();
                if (screen == null || screen.rows != rows || !screen.getTitle().getString().equals(title)) {
                    var replacement = new ClientMenuScreen(this, client.player.getInventory(), rows, title);
                    replacement.fill(model.items());
                    screen = replacement;
                    client.gui.setScreen(replacement);
                } else screen.fill(model.items());
            } catch (RuntimeException error) {
                report(error);
                close();
            }
        }

        private void report(RuntimeException error) {
            if (!failed) LOG.warn("Closing broken client menu for {}", owner, error);
            failed = true;
        }

        void removed(ClientMenuScreen previous) {
            if (screen == previous) finish();
        }

        @Override
        public void close() {
            if (active != this) return;
            if (screen != null && client.gui.screen() == screen) client.gui.setScreen(null);
            finish();
        }

        private void finish() {
            if (active != this) return;
            active = null;
            try {
                model.closed();
            } catch (RuntimeException error) {
                report(error);
            }
        }
    }
}
