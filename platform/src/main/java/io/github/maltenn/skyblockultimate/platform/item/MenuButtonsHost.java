package io.github.maltenn.skyblockultimate.platform.item;

import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.ContainerLook;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftTextMeasurer;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.MenuButton;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.State;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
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
            } else if (sender.send(button.command(), "Menu button " + button.id(), "", button.confirm())) {
                registry.used(button);
            }
            return false;
        }
        return true;
    }

    /** One command for a left click on a panel's part, under the rules of the buttons themselves. */
    void press(MenuButton button, MouseButtonEvent event) {
        if (enabled() && MouseButtons.toolkit(event) == 0 && button.state() == State.NORMAL && !button.confirm()) {
            sender.send(button.command(), "Menu button " + button.id(), "");
        }
    }

    /** The side list's width for the longest of its names. */
    private int wanted;

    /** Reads the buttons and places them, before the search box and the panels take their places. */
    MenuButtonsLayout arrange(Screen target, Optional<Menu> current, Rect frame, int width, int height) {
        if (!enabled()) {
            close();
            return layout;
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
            float widest = 0;
            for (var button : buttons) widest = Math.max(widest, MEASURE.width(button.label(), TextStyle.CAPTION));
            wanted = (int) Math.ceil(widest) + 26 + 2 * MenuButtonsLayout.LIST_PAD;
        }
        if (now >= deadline) armed = null;
        layout = MenuButtonsLayout.fit(frame, width, height, buttons.size(), List.of(), registry.layout(),
                wanted);
        return layout;
    }

    void draw(GuiGraphicsExtractor graphics, MinecraftPainter painter, Theme theme) {
        boolean list = layout.side().equals("left") || layout.side().equals("right");
        if (list) {
            Rect area = layout.occupied();
            ContainerLook.panel(painter, theme, (int) area.x(), (int) area.y(), (int) area.width(), (int) area.height(),
                    true);
        }
        for (int i = 0; i < layout.tabs().size(); i++) {
            Rect r = layout.tabs().get(i);
            MenuButton button = buttons.get(i);
            boolean waiting = button.equals(armed);
            Tone tone = waiting ? Tone.WARNING : button.state() == State.CURRENT ? Tone.ACCENT : Tone.NEUTRAL;
            boolean hover = r.contains(graphics.mouseX(), graphics.mouseY());
            boolean marked = tone != Tone.NEUTRAL;
            float top = r.y();
            if (Surfaces.blocky(theme)) {
                // A blocky key: the open menu's own one is lit, the pointer lights the others.
                int rest = theme.color(hover ? ThemeTokens.SURFACE_HOVER : ThemeTokens.SURFACE_RAISED);
                Surfaces.control(painter, theme, Surfaces.Kind.RAISED, r.x(), r.y(), r.width(), r.height(), 1, 0, rest);
                if (marked) {
                    painter.fillRect(r.x(), r.y(), r.width(), r.height() - 1, 0, theme.color(tone.soft()));
                }
            } else {
                painter.fillRect(r.x(), r.y(), r.width(), r.height(), 4,
                        theme.color(hover ? ThemeTokens.SURFACE_HOVER : ThemeTokens.SURFACE));
                painter.fillRect(r.x(), r.y(), r.width(), r.height(), 4, theme.color(tone.soft()));
            }
            if (marked || !Surfaces.blocky(theme)) {
                painter.strokeRect(r.x(), r.y(), r.width(), r.height(), 1, Surfaces.round(theme, 4),
                        theme.color(marked ? tone.color() : ThemeTokens.BORDER));
            }
            int color = theme.color(hover || marked ? ThemeTokens.TEXT : ThemeTokens.TEXT_SECONDARY);
            if (list) {
                float icon = Math.min(16, r.height() - 2);
                painter.item(button.icon(), r.x() + 3, r.y() + (r.height() - icon) / 2, icon);
                painter.text(fit(button.label(), r.width() - 26, TextStyle.CAPTION), r.x() + 22,
                        Math.round(r.y() + (r.height() - 8) / 2), TextStyle.CAPTION, color, TextShadow.NONE);
            } else {
                painter.item(button.icon(), r.x() + 2, r.y() + 2, 16);
                String number = number(button.label());
                if (!number.isEmpty()) {
                    // Pages share one picture: the number tells them apart, where the game puts a count.
                    painter.text(number, r.right() - 2 - MEASURE.width(number, TextStyle.CAPTION), r.bottom() - 10,
                            TextStyle.CAPTION, theme.color(ThemeTokens.TEXT), TextShadow.OUTLINE);
                }
            }
            if (hover && (waiting || !list)) {
                graphics.setTooltipForNextFrame(net.minecraft.network.chat.Component.literal(
                        button.label() + (waiting ? " · Click again to warp" : "")), graphics.mouseX(), graphics.mouseY());
            }
        }
    }

    private static final MinecraftTextMeasurer MEASURE = new MinecraftTextMeasurer();

    /** The page a button's name starts with ("2", "2 ★" or "Page 2"), or nothing. */
    static String number(String label) {
        String text = label.startsWith("Page ") ? label.substring(5) : label;
        int end = 0;
        while (end < text.length() && Character.isDigit(text.charAt(end))) end++;
        return end <= 2 ? text.substring(0, end) : "";
    }

    /** The whole name, else its first word, else as much as fits. */
    private static String fit(String name, float width, TextStyle style) {
        if (MEASURE.width(name, style) <= width) {
            return name;
        }
        String text = name.split(" ")[0];
        while (text.length() > 1 && MEASURE.width(text, style) > width) {
            text = text.substring(0, text.length() - 1);
        }
        return text;
    }
}
