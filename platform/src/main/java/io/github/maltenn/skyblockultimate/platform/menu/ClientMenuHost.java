package io.github.maltenn.skyblockultimate.platform.menu;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.ClientMenus;
import io.github.maltenn.skyblockultimate.api.item.ItemTip;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.MenuButton;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.core.item.ItemAppearance;
import io.github.maltenn.skyblockultimate.core.item.MenuSearchState;
import io.github.maltenn.skyblockultimate.features.items.RecipeBook;
import io.github.maltenn.skyblockultimate.platform.ui.HudHost;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftPainter;
import io.github.maltenn.skyblockultimate.platform.ui.ItemPagesScreen;
import io.github.maltenn.skyblockultimate.platform.ui.PackPictures;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Keeps one subscription across changes of chest size and title, and between the chest and all pages at once. */
public final class ClientMenuHost implements ClientMenus {
    private static final Logger LOG = LoggerFactory.getLogger("skyblockultimate");
    private Handle active;
    private final Function<String, Optional<ItemAppearance>> icons;

    private final Predicate<String> sender;
    private final HudHost hud;

    /** @param sender the shared way out for one command of a click, false when it did not go out */
    public ClientMenuHost(Function<String, Optional<ItemAppearance>> icons, HudHost hud, Predicate<String> sender) {
        this.icons = icons;
        this.sender = sender;
        this.hud = hud;
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (screen instanceof ClientMenuScreen menu) {
                ScreenEvents.afterForeground(screen).register((current, graphics) -> {
                    menu.drawHints(graphics);
                    menu.drawCross(graphics, hud);
                    menu.drawSearch(graphics, hud);
                });
            }
        });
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

    final class Handle implements Subscription, ItemPagesScreen.Owner {
        private final Id owner;
        private final Model model;
        private final Minecraft client;
        /** What is on the screen: a chest, or every page at once. */
        private Screen screen;
        /** Kept while the title or size changes the screen, so typing goes on. */
        private final MenuSearchState search = new MenuSearchState();
        private final AbstractContainerScreen<?> parent;

        /** The item as the SkyBlock item list or, for a pet, its head shows it; empty when unknown. */
        ItemStack picture(String key) {
            return key.startsWith("PET:") ? hud.painter().stack(key).copy()
                    : icons.apply(key).map(MinecraftPainter::build).map(stack -> PackPictures.tag(stack, key)).orElse(ItemStack.EMPTY);
        }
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

        /** The model's search text, empty when it has no box. */
        Optional<String> searchText() {
            try {
                return active == this ? model.searchText() : Optional.empty();
            } catch (RuntimeException error) {
                report(error);
                return Optional.empty();
            }
        }

        Optional<SlotDecoration> hint(int slot) {
            try {
                return active == this ? model.hint(slot) : Optional.empty();
            } catch (RuntimeException error) {
                report(error);
                return Optional.empty();
            }
        }

        boolean rapidClicks() { return active == this && model.rapidClicks(); }

        @Override public void search(String text) { update(() -> model.search(text)); }
        @Override public void tick() { update(model::tick); }
        @Override public void press(int slot) { click(slot, 0); }

        @Override public Optional<ItemTip> tip(int page, int place) {
            try {
                return active == this ? model.tip(page, place) : Optional.empty();
            } catch (RuntimeException error) {
                report(error);
                return Optional.empty();
            }
        }

        void click(int slot, int button) {
            update(() -> {
                var command = button == 0 ? model.command(slot) : Optional.<MenuButton>empty();
                if (command.isEmpty()) {
                    model.click(slot, button);
                } else if (command.get().state() == MenuButtons.State.NORMAL && sender.test(command.get().command())) {
                    model.sent(slot);
                    close();
                }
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
                String title = model.title();
                var pages = model.pages();
                if (pages.isPresent()) {
                    if (screen instanceof ItemPagesScreen all) {
                        all.page().show(pages.get());
                    } else {
                        screen = new ItemPagesScreen(hud, this, title, pages.get(), model.searchText().orElse(""));
                        client.gui.setScreen(screen);
                    }
                    return;
                }
                int rows = model.rows();
                if (!(screen instanceof ClientMenuScreen chest) || chest.rows != rows
                        || !chest.getTitle().getString().equals(title)) {
                    var replacement = new ClientMenuScreen(this, client.player.getInventory(), rows, title, search);
                    replacement.fill(model.items());
                    screen = replacement;
                    client.gui.setScreen(replacement);
                } else chest.fill(model.items());
            } catch (RuntimeException error) {
                report(error);
                close();
            }
        }

        private void report(RuntimeException error) {
            if (!failed) LOG.warn("Closing broken client menu for {}", owner, error);
            failed = true;
        }

        @Override
        public void removed(Screen previous) {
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
