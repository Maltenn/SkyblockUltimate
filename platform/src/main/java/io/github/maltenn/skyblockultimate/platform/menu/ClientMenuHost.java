package io.github.maltenn.skyblockultimate.platform.menu;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.ClientMenus;
import io.github.maltenn.skyblockultimate.core.item.ItemAppearance;
import io.github.maltenn.skyblockultimate.features.items.RecipeBook;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.Minecraft;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Keeps one subscription across changes of chest size and title. */
public final class ClientMenuHost implements ClientMenus {
    private static final Logger LOG = LoggerFactory.getLogger("skyblockultimate");
    private Handle active;
    private final Function<String, Optional<ItemAppearance>> icons;

    public ClientMenuHost(Function<String, Optional<ItemAppearance>> icons) {
        this.icons = icons;
    }

    @Override
    public Optional<Subscription> open(Id owner, Model model) {
        var client = Minecraft.getInstance();
        if (active != null || client.player == null) return Optional.empty();
        if (owner.equals(RecipeBook.ID) && !client.player.containerMenu.getCarried().isEmpty()) return Optional.empty();
        if (client.player.containerMenu != client.player.inventoryMenu
                && (!owner.equals(RecipeBook.ID) || !(client.gui.screen() instanceof AbstractContainerScreen<?> parent)
                || parent.getMenu() != client.player.containerMenu))
            return Optional.empty();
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
        private final AbstractContainerScreen<?> parent;

        Optional<ItemAppearance> icon(String key) { return icons.apply(key); }
        private long version;
        private boolean failed;

        Handle(Id owner, Model model, Minecraft client) {
            this.owner = owner;
            this.model = model;
            this.client = client;
            // Suspend a hovered container without invoking onClose or sending a packet.
            parent = owner.equals(RecipeBook.ID) && client.gui.screen() instanceof AbstractContainerScreen<?> previous
                    && previous.getMenu() == client.player.containerMenu ? previous : null;
        }

        void tick() { update(model::tick); }
        void click(int slot, int button) { update(() -> model.click(slot, button)); }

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
            if (screen != null && client.gui.screen() == screen)
                client.gui.setScreen(parent != null && client.player != null
                        && client.player.containerMenu == parent.getMenu() ? parent : null);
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
