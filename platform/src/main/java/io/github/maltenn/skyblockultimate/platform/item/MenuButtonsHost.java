package io.github.maltenn.skyblockultimate.platform.item;

import io.github.maltenn.skyblockultimate.api.item.MenuButtons.MenuButton;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.State;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.core.item.MenuButtonRegistry;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.platform.CommandSend;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftPainter;
import io.github.maltenn.skyblockultimate.platform.ui.MouseButtons;
import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;

/** Hit tests only the last painted snapshot. No held-button or deferred commands. */
public final class MenuButtonsHost {
    private final MenuButtonRegistry registry;
    private final CommandSend sender;
    private final BooleanSupplier active;
    private Screen screen;
    private Optional<Menu> menu = Optional.empty();
    private long revision;
    private long refresh;
    private MenuButton armed;
    private long deadline;
    private List<MenuButton> buttons = List.of();
    private MenuButtonsLayout layout = MenuButtonsLayout.EMPTY;

    public MenuButtonsHost(MenuButtonRegistry registry, CommandSend sender, BooleanSupplier active) {
        this.registry = registry;
        this.sender = sender;
        this.active = active;
    }

    MenuButtonsLayout lastLayout() { return layout; }

    public Optional<Rect> bounds(String id) {
        for (int i = 0; i < layout.tabs().size(); i++) {
            if (buttons.get(i).id().equals(id)) return Optional.of(layout.tabs().get(i));
        }
        return Optional.empty();
    }

    private boolean enabled() {
        var player = Minecraft.getInstance().player;
        return active.getAsBoolean() && player != null && !player.getAbilities().instabuild;
    }

    void close() {
        if (screen != null) registry.closed();
        screen = null;
        armed = null;
        layout = MenuButtonsLayout.EMPTY;
    }

    boolean allowClick(Screen target, MouseButtonEvent event) {
        var previous = armed;
        armed = null;
        if (screen != target || !enabled()) return true;
        for (int i = 0; i < layout.tabs().size(); i++) {
            if (!layout.tabs().get(i).contains((float) event.x(), (float) event.y())) continue;
            var button = buttons.get(i);
            if (MouseButtons.toolkit(event) != 0 || button.state() != State.NORMAL
                    || registry.revision() != revision) return false;
            long now = System.nanoTime();
            if (button.confirm() && (!button.equals(previous) || now >= deadline)) {
                armed = button;
                deadline = now + 3_000_000_000L;
            } else if (sender.send(button.command(), "Menu button " + button.id(), "")) {
                registry.used(button);
            }
            return false;
        }
        return true;
    }

    void draw(Screen target, Optional<Menu> current, Rect frame, List<Rect> blocked,
              GuiGraphicsExtractor graphics, MinecraftPainter painter, Theme theme) {
        if (!enabled()) {
            close();
            return;
        }
        long now = System.nanoTime();
        boolean changed = screen != target || !menu.equals(current) || revision != registry.revision();
        if (changed || now >= refresh) {
            screen = target;
            menu = current;
            revision = registry.revision();
            refresh = now + 1_000_000_000L;
            var next = registry.buttons(menu);
            if (changed || !buttons.equals(next)) armed = null;
            buttons = next;
        }
        if (now >= deadline) armed = null;
        layout = MenuButtonsLayout.fit(frame, graphics.guiWidth(), graphics.guiHeight(), buttons.size(),
                blocked, registry.layout());
        for (int i = 0; i < layout.tabs().size(); i++) {
            Rect r = layout.tabs().get(i);
            MenuButton button = buttons.get(i);
            boolean waiting = button.equals(armed);
            Tone tone = waiting ? Tone.WARNING : button.state() == State.CURRENT ? Tone.ACCENT : Tone.NEUTRAL;
            boolean hover = r.contains(graphics.mouseX(), graphics.mouseY());
            boolean marked = tone != Tone.NEUTRAL;
            float top = r.y();
            if (Surfaces.blocky(theme)) {
                // A blocky key: the open menu's own one is pressed in, the pointer lifts the others.
                top = Surfaces.control(painter, theme, Surfaces.Kind.RAISED, r.x(), r.y(), 20, 20, 1,
                        marked ? 1 : hover ? -1 : 0,
                        theme.color(hover ? ThemeTokens.SURFACE_HOVER : ThemeTokens.SURFACE_RAISED)) - 0.5f;
                if (marked) {
                    painter.fillRect(r.x(), top + 0.5f, 20, 19, 0, theme.color(tone.soft()));
                }
            } else {
                painter.fillRect(r.x(), r.y(), 20, 20, 4,
                        theme.color(hover ? ThemeTokens.SURFACE_HOVER : ThemeTokens.SURFACE));
                painter.fillRect(r.x(), r.y(), 20, 20, 4, theme.color(tone.soft()));
            }
            if (marked || !Surfaces.blocky(theme)) {
                painter.strokeRect(r.x(), r.y(), 20, 20, 1, Surfaces.round(theme, 4),
                        theme.color(marked ? tone.color() : ThemeTokens.BORDER));
            }
            var icon = new Element.ItemIcon(button.icon(), 16);
            painter.item(icon.itemId(), r.x() + 2, Math.round(top) + (Surfaces.blocky(theme) ? 1 : 2), icon.size());
            if (hover) graphics.setTooltipForNextFrame(net.minecraft.network.chat.Component.literal(
                    button.label() + (waiting ? " · Click again to warp" : "")), graphics.mouseX(), graphics.mouseY());
        }
    }
}
