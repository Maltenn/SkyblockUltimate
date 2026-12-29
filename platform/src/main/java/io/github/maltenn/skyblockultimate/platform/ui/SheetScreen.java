package io.github.maltenn.skyblockultimate.platform.ui;

import com.google.gson.JsonElement;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.setting.SettingsStore;
import io.github.maltenn.skyblockultimate.core.setting.StyleCatalog;
import io.github.maltenn.skyblockultimate.core.ui.Colors;
import io.github.maltenn.skyblockultimate.core.ui.Entrance;
import io.github.maltenn.skyblockultimate.core.ui.Painter;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.core.ui.anim.Easing;
import io.github.maltenn.skyblockultimate.core.ui.widget.CloseButton;
import io.github.maltenn.skyblockultimate.core.ui.widget.Feel;
import io.github.maltenn.skyblockultimate.core.ui.widget.SheetFrame;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiSound;
import io.github.maltenn.skyblockultimate.platform.MenuSounds;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * What the screens that change the look share: one sheet over the world, keys that answer the
 * pointer, and trying values on ({@link #present}) without storing them. The world behind the sheet
 * wears what is tried on; closing the screen takes it off again.
 */
abstract class SheetScreen extends Screen {
    private static final Logger LOG = LoggerFactory.getLogger("skyblockultimate");
    private static final float SHEET_W = 424;
    private static final float SHEET_H = 248;
    static final float PAD = 14;
    static final Easing EASE = Easing.cubicBezier(.2f, .8f, .2f, 1);
    final Entrance entrance = new Entrance();

    final HudHost host;
    final SettingsStore settings;
    final Map<String, Setting<?>> known = Looks.tourKnown();
    final MinecraftTextMeasurer measure = new MinecraftTextMeasurer();
    final List<Hit> hits = new ArrayList<>();
    final Map<String, Feel> feels = new HashMap<>();
    /** The player is using the keys, so the focus is drawn. */
    boolean keyboard;
    double mouseX = -1;
    double mouseY = -1;
    private final Screen parent;
    /** What the screen shows over the player's own settings now, never stored. */
    private Map<String, JsonElement> shown = Map.of();
    private int drawFailures;
    private Rect cross = Rect.EMPTY;
    /** The cross was pressed; letting go on it closes, so the screen behind never gets half a click. */
    private boolean closing;

    /** A clickable area of this frame. */
    record Hit(Rect rect, Runnable action, String name) {
    }

    SheetScreen(HudHost host, String title, Screen parent) {
        super(Component.literal(title));
        this.host = host;
        this.parent = parent;
        this.settings = host.kernel().settings();
    }

    /** Where a button was drawn last frame, by its label; {@link Rect#EMPTY} without it. */
    public Rect hitRect(String name) {
        return hits.stream().filter(h -> h.name().equals(name)).map(Hit::rect).findFirst().orElse(Rect.EMPTY);
    }

    /** Shows these values over the player's own, in place of what was shown before. */
    final void present(Map<String, JsonElement> values) {
        if (values.equals(shown)) {
            return;
        }
        Appearance.batch(() -> {
            StyleCatalog.hide(shown.keySet(), settings, known);
            StyleCatalog.show(values, settings, known);
        });
        shown = values;
    }

    /** Our own sound, or the game's click where the look keeps the game's. */
    final void sound(UiSound sound) {
        if (MenuSounds.menus()) {
            MenuSounds.screen(sound);
        } else if (sound != UiSound.SLIDE) {
            click(1);
        }
    }

    final void click(float pitch) {
        if (MenuSounds.menus()) {
            MenuSounds.click();
        } else if (minecraft != null) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, pitch, 0.25f));
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        if (minecraft != null) {
            minecraft.gui.setScreen(parent);
        }
    }

    @Override
    public void removed() {
        present(Map.of());
        Styles.publish(settings);
        super.removed();
    }

    /** A light veil only: the HUD, chat and hotbar stay readable behind the sheet, since they change with it. */
    final void veil(GuiGraphicsExtractor graphics) {
        graphics.fill(0, 0, width, height, host.runtime().theme().color(ThemeTokens.EDITOR_SCRIM));
    }

    final void failed(String what, Throwable e) {
        if (drawFailures++ < 3) {
            LOG.error("Skyblock Ultimate could not draw {}", what, e);
        }
    }

    /** 0 to 1 over {@code ms} (as long as the player's motion takes for that) since {@code since}; 1 at once with reduced motion. */
    final float progress(double since, double ms) {
        if (Double.isNaN(since) || host.clock().reducedMotion()) {
            return 1;
        }
        return (float) Math.clamp((host.clock().now() - since) / host.clock().style().ms(ms), 0, 1);
    }

    /** A surface's colour with nothing showing through it. */
    static int solid(Theme theme) {
        int flat = theme.color(ThemeTokens.SURFACE);
        return flat >>> 24 < 0xF0 ? 0xF0000000 | flat & 0xFFFFFF : flat;
    }

    Rect sheetRect() {
        float w = Math.min(SHEET_W, width - 16f);
        float h = Math.min(SHEET_H, height - 12f);
        return new Rect(Math.round((width - w) / 2), Math.round((height - h) / 2), w, h);
    }

    final void quiet(Painter out, Theme theme, String label, String name, Rect r, boolean live, Runnable action) {
        boolean hover = live && over(r);
        out.fillRect(r.x(), r.y(), r.width(), r.height(), 0,
                theme.color(hover ? ThemeTokens.SURFACE_HOVER : ThemeTokens.SURFACE_SUNKEN) | 0xFF000000);
        out.text(label, Math.round(r.x() + (r.width() - measure.width(label, TextStyle.CAPTION)) / 2), r.y() + 3,
                TextStyle.CAPTION, theme.color(!live ? ThemeTokens.TEXT_DISABLED : hover ? ThemeTokens.TEXT
                        : ThemeTokens.TEXT_SECONDARY), TextShadow.NONE);
        if (live) {
            hits.add(new Hit(r, action, name));
        }
    }

    /** The way out at the top right, as on every sheet of ours ({@code CloseButton}). */
    final void cross(Painter out, Theme theme, Rect r) {
        CloseButton.paint(out, theme, r, over(r));
        cross = r;
        hits.add(new Hit(r, () -> closing = true, "Close"));
    }

    /** The bar of every full screen of ours with the cross in it ({@link SheetFrame}), and the band of the foot. */
    final void frame(Painter out, Theme theme, Rect s, String title, int count, float room) {
        SheetFrame.paint(out, theme, measure, s, false, true, solid(theme), title, count == 0 ? "" : Integer.toString(count), room);
        cross(out, theme, new Rect(s.right() - CloseButton.INSET - CloseButton.SIZE,
                s.y() + (SheetFrame.BAR - CloseButton.SIZE) / 2, CloseButton.SIZE, CloseButton.SIZE));
    }

    /** One action of the foot. */
    record Action(String label, boolean primary, Runnable run) {
    }

    /** The actions along the bottom: the usual ones left, Delete and the main one right. Returns the room between them. */
    final Rect foot(Painter out, Theme theme, Rect s, List<Action> usual, List<Action> last) {
        float y = s.bottom() - SheetFrame.FOOT + (SheetFrame.FOOT - SheetFrame.CONTROL) / 2;
        float need = -5;
        for (Action a : usual) need += footWidth(a) + 5;
        for (Action a : last) need += footWidth(a) + 5;
        int n = usual.size() + last.size();
        float less = n == 0 ? 0 : (float) Math.clamp(Math.ceil((need - (s.width() - 2 * SheetFrame.PAD)) / n), 0, 12);
        float x = s.x() + SheetFrame.PAD;
        for (Action a : usual) {
            footKey(out, theme, a, new Rect(x, y, footWidth(a) - less, SheetFrame.CONTROL));
            x += footWidth(a) - less + 5;
        }
        float right = s.right() - SheetFrame.PAD;
        for (Action a : last.reversed()) {
            float w = footWidth(a) - less;
            footKey(out, theme, a, new Rect(right - w, y, w, SheetFrame.CONTROL));
            right -= w + 5;
        }
        return new Rect(x + 3, y, Math.max(0, right - x - 3), SheetFrame.CONTROL);
    }

    private float footWidth(Action a) {
        return Math.max(a.primary() ? 48 : 34, Math.round(measure.width(a.label(), TextStyle.MEDIUM)) + 16);
    }

    private void footKey(Painter out, Theme theme, Action a, Rect r) {
        button(out, theme, a.label(), a.label(), r, a.primary(), () -> {
            click(1);
            a.run().run();
        });
    }

    final boolean over(Rect r) {
        return r.contains((float) mouseX, (float) mouseY);
    }

    /** A key; {@code place} keeps its feel when the label changes ("Next" into "Play"). */
    final void button(Painter out, Theme theme, String label, String place, Rect r, boolean primary, Runnable action) {
        Feel feel = feels.computeIfAbsent(place, k -> new Feel(host.clock()));
        boolean hover = over(r);
        feel.update(hover);
        int rest = theme.color(primary ? ThemeTokens.ACCENT : ThemeTokens.SURFACE_RAISED);
        int lit = theme.color(primary ? ThemeTokens.ACCENT_HOVER : ThemeTokens.SURFACE_HOVER);
        int glow = theme.color(ThemeTokens.GLOW);
        if (primary && feel.light() > 0 && glow >>> 24 != 0) {
            out.shadow(r.x(), r.y(), r.width(), r.height(), 0, 4, 0, Colors.scaleAlpha(glow, feel.light()));
        }
        float top = Surfaces.control(out, theme, primary ? Surfaces.Kind.ACCENT : Surfaces.Kind.RAISED, r.x(), r.y(),
                r.width(), r.height(), Surfaces.BUTTON_DEPTH, feel.offset(Surfaces.pixel(theme)),
                Colors.mix(rest, lit, feel.light()));
        out.text(label, Math.round(r.x() + (r.width() - measure.width(label, TextStyle.MEDIUM)) / 2),
                top + Math.round((r.height() - 10) / 2), TextStyle.MEDIUM,
                theme.color(primary ? ThemeTokens.TEXT_ON_ACCENT : hover ? ThemeTokens.TEXT : ThemeTokens.TEXT_SECONDARY),
                TextShadow.NONE);
        hits.add(new Hit(r, () -> {
            feel.press();
            action.run();
        }, label));
    }

    final void centred(Painter out, String text, float cx, float y, TextStyle style, int argb) {
        out.text(text, Math.round(cx - measure.width(text, style) / 2), y, style, argb, TextShadow.NONE);
    }

    @Override
    public void mouseMoved(double x, double y) {
        mouseX = x;
        mouseY = y;
        keyboard = false;
    }

    /** Runs what was drawn under the pointer; false when there was nothing. */
    final boolean press(MouseButtonEvent event) {
        for (Hit hit : List.copyOf(hits)) {
            if (hit.rect().contains((float) event.x(), (float) event.y())) {
                hit.action().run();
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        feels.values().forEach(Feel::release);
        if (closing) {
            closing = false;
            if (cross.contains((float) event.x(), (float) event.y())) {
                onClose();
            }
            return true;
        }
        return super.mouseReleased(event);
    }
}
