package io.github.maltenn.skyblockultimate.platform.ui;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.setting.SettingsStore;
import io.github.maltenn.skyblockultimate.core.setting.StyleCatalog;
import io.github.maltenn.skyblockultimate.core.setting.StyleCatalog.Choice;
import io.github.maltenn.skyblockultimate.core.setting.StyleCatalog.Control;
import io.github.maltenn.skyblockultimate.core.setting.StyleCatalog.Option;
import io.github.maltenn.skyblockultimate.core.setting.StyleCatalog.Part;
import io.github.maltenn.skyblockultimate.core.setting.StyleCatalog.Slider;
import io.github.maltenn.skyblockultimate.core.setting.StyleCatalog.Toggle;
import io.github.maltenn.skyblockultimate.core.setting.StyleCatalog.View;
import io.github.maltenn.skyblockultimate.core.ui.AlphaPainter;
import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import io.github.maltenn.skyblockultimate.core.ui.Colors;
import io.github.maltenn.skyblockultimate.core.ui.Painter;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiSound;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.TourStage;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * The controls of one part of the setup tour ({@link WelcomeScreen}): pictures to pick from, short
 * choices, sliders and switches, stacked in a column. Pointing at an option only tries it on; a click
 * keeps it. Client thread only.
 */
final class TourPanel {
    /** Between two controls; it closes up before the panel has to scroll. */
    private static final float GAP = 6;
    private static final float LEAST_GAP = 3;
    private static final float LABEL = 11;
    private static final float SEGMENT = 15;
    private static final float SLIDER = 18;
    private static final float TOGGLE = 14;
    /** Half a switch: room for ON or OFF. */
    private static final float HALF = 20;
    private static final float NAME = 12;
    private static final float LEAST_PICTURE = 17;
    private static final float MOST_PICTURE = 64;
    private static final MinecraftTextMeasurer MEASURE = new MinecraftTextMeasurer();

    /** A clickable option of this frame. */
    private record Spot(Rect rect, int control, int option) {
    }

    private final SettingsStore settings;
    private final Map<String, Setting<?>> known;
    private final TourStage stage;
    private final java.util.function.Consumer<UiSound> tick;
    private final AlphaPainter dim = new AlphaPainter();
    private final List<Spot> spots = new ArrayList<>();
    private final List<Rect> tracks = new ArrayList<>();
    /** The part as the file has it, and with the controls that are there now. */
    private Part whole;
    private Part part;
    private Map<String, JsonElement> starts = Map.of();
    private int view;
    private int focus;
    private boolean keyboard;
    private int dragging = -1;
    private float gap = GAP;
    /** Too little room even so: the colours stand beside their label, without names. */
    private boolean tight;
    /** Many controls: a slider stands in one row with its name and value. */
    private boolean rows;
    private static final float SLIDER_ROW = 12;
    private float scroll;
    private float most;
    private Rect area = Rect.EMPTY;

    /** @param tick plays what just happened */
    TourPanel(SettingsStore settings, Map<String, Setting<?>> known, TourStage stage,
            java.util.function.Consumer<UiSound> tick) {
        this.settings = settings;
        this.known = known;
        this.stage = stage;
        this.tick = tick;
    }

    /** @param start what this part has in the look the player started from; a slider also stops there */
    void show(Part value, Map<String, JsonElement> start) {
        whole = value;
        refit();
        starts = start;
        focus = 0;
        while (focus < part.controls().size() - 1 && part.controls().get(focus) instanceof View) {
            focus++;
        }
        view = 0;
        scroll = 0;
        dragging = -1;
        spots.clear();
        tracks.clear();
    }

    /** Which sample the part's {@link View} control shows. */
    int view() {
        return view;
    }

    private void refit() {
        part = new Part(whole.id(), whole.name(), whole.controls().stream()
                .filter(control -> control.only() == null || !control.only().hide() || live(control)).toList());
        focus = Math.min(focus, part.controls().size() - 1);
    }

    private boolean live(Control control) {
        return control.only() == null || control.only().met(settings, known);
    }

    private int chosen(Choice choice) {
        for (int i = 0; i < choice.options().size(); i++) {
            if (StyleCatalog.chosen(choice.options().get(i), settings, known)) {
                return i;
            }
        }
        return -1;
    }

    // ---- layout ---------------------------------------------------------------------------------

    private static float caption(String text) {
        return MEASURE.width(text, TextStyle.CAPTION);
    }

    /** How many options stand side by side: as many as their names and pictures allow. */
    private static int columns(List<String> names, String picture, float width) {
        float widest = 0;
        for (String name : names) {
            widest = Math.max(widest, caption(name));
        }
        float least = switch (picture) {
            case "" -> widest + 8;
            case "font", "edge", "accent", "effect", "boss", "notice", "tab", "xp", "hotbar" -> Math.max(34, widest + 2);
            case "menu", "motion" -> Math.max(46, widest + 2);
            default -> Math.max(66, widest + 4);
        };
        int most = (int) ((width + 4) / (least + 4));
        int count = names.size();
        most = Math.max(most, picture.isEmpty() ? 1 : 2);
        // Even rows (2 by 2, 3 and 2) over a full row and a lone last option.
        return Math.ceilDiv(count, Math.ceilDiv(count, most));
    }

    private static List<String> names(Control control) {
        return switch (control) {
            case Choice choice -> choice.options().stream().map(Option::name).toList();
            case View v -> v.options();
            default -> List.of();
        };
    }

    private static String picture(Control control) {
        return control instanceof Choice choice ? choice.picture() : "";
    }

    private static boolean labelled(Control control) {
        return !control.name().equals("Style");
    }

    private boolean beside(Control control) {
        return tight && picture(control).equals("accent");
    }

    private float height(Control control, float width, float tile) {
        if (beside(control)) {
            return LEAST_PICTURE;
        }
        return switch (control) {
            case Slider slider -> rows ? SLIDER_ROW : SLIDER;
            case Toggle toggle -> TOGGLE;
            default -> {
                List<String> names = names(control);
                int rows = Math.ceilDiv(names.size(), columns(names, picture(control), width));
                float each = picture(control).isEmpty() ? SEGMENT : tile + NAME;
                yield (labelled(control) ? LABEL : 0) + rows * (each + 4) - 4;
            }
        };
    }

    private float total(float width, float tile, float between) {
        float sum = -between;
        for (Control control : part.controls()) {
            sum += height(control, width, tile) + between;
        }
        return sum;
    }

    /** Pictures as tall as the panel allows, so a part fits without scrolling where it can. */
    private float fit(float width, float room) {
        float tile = MOST_PICTURE;
        gap = GAP;
        tight = false;
        rows = false;
        rows = total(width, LEAST_PICTURE + 8, GAP) > room;
        while (tile > LEAST_PICTURE && total(width, tile, gap) > room) {
            tile -= 1;
        }
        while (gap > LEAST_GAP && total(width, tile, gap) > room) {
            gap -= 1;
        }
        tight = total(width, tile, gap) > room;
        return tile;
    }

    // ---- drawing --------------------------------------------------------------------------------

    /**
     * Draws the controls in {@code where} and returns the option under the pointer as the values it
     * would set, empty when there is none (or it is already the player's).
     */
    Map<String, JsonElement> draw(Painter out, MinecraftPainter base, GuiGraphicsExtractor graphics, Theme theme,
            Rect where, float mouseX, float mouseY) {
        area = where;
        refit();
        spots.clear();
        tracks.clear();
        float tile = fit(where.width(), where.height());
        most = Math.max(0, total(where.width(), tile, gap) - where.height());
        scroll = Math.clamp(scroll, 0, most);
        boolean inside = where.contains(mouseX, mouseY) && dragging < 0;
        Map<String, JsonElement> tried = Map.of();
        out.pushClip(where.x() - 3, where.y() - 2, where.width() + 6, where.height() + 4);
        float y = where.y() - Math.round(scroll);
        for (int i = 0; i < part.controls().size(); i++) {
            Control control = part.controls().get(i);
            boolean live = live(control);
            Painter pen = live ? out : dim.wrap(out, 0.4f);
            float tall = height(control, where.width(), tile);
            Rect box = new Rect(where.x(), y, where.width(), tall);
            tracks.add(Rect.EMPTY);
            if (keyboard && focus == i) {
                pen.strokeRect(box.x() - 3, box.y() - 2, box.width() + 6, box.height() + 4, 1, 0,
                        theme.color(ThemeTokens.FOCUS_RING));
            }
            boolean over = live && inside;
            switch (control) {
                case Slider slider -> slider(pen, theme, slider, box, i, over && box.contains(mouseX, mouseY));
                case Toggle toggle -> toggle(pen, theme, toggle, box, i, over && box.contains(mouseX, mouseY));
                default -> {
                    int hit = options(pen, base, graphics, theme, control, box, i, tile, live, over ? mouseX : -1, mouseY);
                    if (hit >= 0 && control instanceof Choice choice && hit != chosen(choice)) {
                        tried = choice.options().get(hit).values();
                    }
                }
            }
            y += tall + gap;
        }
        if (scroll < most) {
            // More below: the last row fades out instead of ending in a cut.
            int flat = theme.color(ThemeTokens.SURFACE) & 0xFFFFFF;
            out.fillGradient(where.x() - 3, where.bottom() - 10, where.width() + 6, 12, 0, flat, flat | 0x80000000, 0.5f,
                    flat | 0xFF000000);
        }
        out.popClip();
        if (most > 0) {
            float track = where.height();
            float thumb = Math.max(14, track * track / (track + most));
            out.fillRect(where.right() + 4, where.y(), 2, track, 0, theme.color(ThemeTokens.BAR_TRACK));
            out.fillRect(where.right() + 4, where.y() + (track - thumb) * scroll / most, 2, thumb, 0,
                    theme.color(ThemeTokens.TEXT_MUTED));
        }
        return tried;
    }

    private int options(Painter out, MinecraftPainter base, GuiGraphicsExtractor graphics, Theme theme, Control control,
            Rect box, int index, float tile, boolean live, float mouseX, float mouseY) {
        List<String> names = names(control);
        String picture = picture(control);
        float y = box.y();
        boolean beside = beside(control);
        if (beside) {
            out.text(control.name(), box.x(), y + 4, TextStyle.CAPTION, theme.color(ThemeTokens.TEXT_MUTED), TextShadow.NONE);
            float from = Math.round(caption(control.name())) + 8;
            box = new Rect(box.x() + from, y, box.width() - from, box.height());
        } else if (labelled(control)) {
            out.text(control.name(), box.x(), y, TextStyle.CAPTION, theme.color(ThemeTokens.TEXT_MUTED), TextShadow.NONE);
            y += LABEL;
        }
        int columns = beside ? names.size() : columns(names, picture, box.width());
        float each = beside ? LEAST_PICTURE : picture.isEmpty() ? SEGMENT : tile + NAME;
        int on = control instanceof Choice choice ? chosen(choice) : view;
        int hit = -1;
        for (int i = 0; i < names.size(); i++) {
            int column = i % columns;
            float left = Math.round(box.x() + column * (box.width() + 4) / columns);
            float right = Math.round(box.x() + (column + 1) * (box.width() + 4) / columns) - 4;
            Rect r = new Rect(left, y + i / columns * (each + 4), right - left, each);
            boolean hover = r.contains(mouseX, mouseY);
            if (hover) {
                hit = i;
            }
            if (live) {
                spots.add(new Spot(r, index, i));
            }
            option(out, base, graphics, theme, beside ? "" : names.get(i), picture,
                    control instanceof Choice choice ? choice.options().get(i).values() : Map.of(), r, i == on, hover, live);
        }
        return hit;
    }

    private void option(Painter out, MinecraftPainter base, GuiGraphicsExtractor graphics, Theme theme, String name,
            String picture, Map<String, JsonElement> values, Rect r, boolean on, boolean hover, boolean live) {
        TextStyle style = TextStyle.CAPTION;
        float tx = Math.round(r.x() + (r.width() - MEASURE.width(name, style)) / 2);
        if (picture.isEmpty()) {
            // As in the settings: the chosen one is lit, accent stays for the one main button.
            out.strokeRect(r.x() - 1, r.y() - 1, r.width() + 2, r.height() + 2, 1, 0, theme.color(ThemeTokens.PIXEL_OUTLINE));
            Surfaces.fill(out, theme, on ? Surfaces.Kind.SELECTED : Surfaces.Kind.SUNKEN, r.x(), r.y(), r.width(), r.height(), 0,
                    theme.color(on ? ThemeTokens.SURFACE_SELECTED : ThemeTokens.SURFACE_SUNKEN) | 0xFF000000);
            TextStyle word = on ? TextStyle.CHIP : style;
            out.text(name, Math.round(r.x() + (r.width() - MEASURE.width(name, word)) / 2), r.y() + 4, word,
                    theme.color(on ? ThemeTokens.TEXT : hover ? ThemeTokens.TEXT_SECONDARY : ThemeTokens.TEXT_MUTED),
                    TextShadow.NONE);
            return;
        }
        float well = name.isEmpty() ? r.height() : r.height() - NAME;
        out.strokeRect(r.x() - 1, r.y() - 1, r.width() + 2, well + 2, 1, 0,
                theme.color(on ? ThemeTokens.ACCENT : ThemeTokens.PIXEL_OUTLINE));
        out.fillRect(r.x(), r.y(), r.width(), well, 0, theme.color(ThemeTokens.SURFACE_SUNKEN) | 0xFF000000);
        if (live) {
            boolean gameFont = !UiFonts.smooth();
            boolean pixel = UiFonts.pixelShadow();
            fonts.run();
            try {
                stage.picture(graphics, base, picture, values, new Rect(r.x(), r.y(), r.width(), well));
            } finally {
                UiFonts.setGameFont(gameFont);
                UiFonts.setPixelShadow(pixel);
            }
        }
        if (on) {
            out.strokeRect(r.x(), r.y(), r.width(), well, 1, 0, theme.color(ThemeTokens.ACCENT));
            // A lit corner, so the pick reads without the colour as well.
            for (int i = 0; i < 6; i++) {
                out.fillRect(r.right() - 7 + i, r.y() + 1, 1, i + 1, 0, theme.color(ThemeTokens.ACCENT));
            }
        } else if (hover) {
            out.strokeRect(r.x(), r.y(), r.width(), well, 1, 0, Colors.withAlpha(theme.color(ThemeTokens.TEXT), 0x90));
        }
        out.text(name, tx, r.bottom() - 8, style, theme.color(on ? ThemeTokens.ACCENT_TEXT : hover ? ThemeTokens.TEXT
                : ThemeTokens.TEXT_SECONDARY), TextShadow.NONE);
    }

    /** Sets the font of the look being built, for the pictures; the panel itself keeps its own. */
    private Runnable fonts = () -> { };

    void setFonts(Runnable value) {
        fonts = value;
    }

    private void slider(Painter out, Theme theme, Slider slider, Rect box, int index, boolean hover) {
        long value = number(slider);
        boolean lit = hover || dragging == index;
        out.text(slider.name(), box.x(), box.y(), TextStyle.CAPTION,
                theme.color(lit ? ThemeTokens.TEXT : ThemeTokens.TEXT_SECONDARY), TextShadow.NONE);
        String shown = value + slider.unit();
        out.text(shown, box.right() - caption(shown), box.y(), TextStyle.CAPTION, theme.color(ThemeTokens.TEXT), TextShadow.NONE);
        float from = rows ? Math.round(box.width() * 0.44f) : 0;
        Rect track = new Rect(box.x() + from, box.y() + (rows ? 4 : 12), box.width() - from - (rows ? 28 : 0), 4);
        tracks.set(index, new Rect(track.x(), box.y(), track.width(), box.height()));
        out.strokeRect(track.x() - 1, track.y() - 1, track.width() + 2, track.height() + 2, 1, 0,
                theme.color(ThemeTokens.PIXEL_OUTLINE));
        out.fillRect(track.x(), track.y(), track.width(), track.height(), 0, theme.color(ThemeTokens.SURFACE_SUNKEN) | 0xFF000000);
        float share = (value - slider.min()) / (float) (slider.max() - slider.min());
        float knob = Math.round(track.x() + (track.width() - 6) * share);
        out.fillRect(track.x(), track.y(), knob - track.x() + 2, track.height(), 0, theme.color(ThemeTokens.ACCENT));
        // The settings' light handle.
        out.strokeRect(knob - 1, track.y() - 4, 8, 12, 1, 0, theme.color(ThemeTokens.PIXEL_OUTLINE));
        out.fillRect(knob, track.y() - 3, 6, 10, 0, lit ? 0xFFF4F4FF : 0xFFD9DAF5);
        Surfaces.bevel(out, theme, knob, track.y() - 3, 6, 10, false);
    }

    private long number(Slider slider) {
        return slider.shown(settings.own(known.get(slider.setting())));
    }

    private long start(Slider slider) {
        JsonElement value = starts.get(slider.setting());
        Setting<?> setting = known.get(slider.setting());
        return value == null ? slider.min() : slider.shown(setting.defaultValue() instanceof Double ? (Object) value.getAsDouble() : value.getAsLong());
    }

    private boolean on(Toggle toggle) {
        return Boolean.TRUE.equals(settings.own(known.get(toggle.setting())));
    }

    private void toggle(Painter out, Theme theme, Toggle toggle, Rect box, int index, boolean hover) {
        boolean on = on(toggle);
        if (live(toggle)) {
            spots.add(new Spot(box, index, 0));
        }
        out.text(toggle.name(), box.x(), box.y() + 3, TextStyle.CAPTION,
                theme.color(hover ? ThemeTokens.TEXT : ThemeTokens.TEXT_SECONDARY), TextShadow.NONE);
        // The settings screen's switch: ON and OFF side by side, the one in force raised.
        float x = box.right() - 2 * HALF - 3;
        out.strokeRect(x - 1, box.y(), 2 * HALF + 4, 14, 1, 0, theme.color(ThemeTokens.PIXEL_OUTLINE));
        out.fillRect(x, box.y() + 1, 2 * HALF + 2, 12, 0, theme.color(ThemeTokens.SURFACE_SUNKEN) | 0xFF000000);
        float face = on ? x : x + HALF + 2;
        out.fillRect(face, box.y() + 1, HALF, 12, 0,
                theme.color(on ? ThemeTokens.ACCENT : ThemeTokens.SURFACE_SELECTED) | 0xFF000000);
        Surfaces.bevel(out, theme, face, box.y() + 1, HALF, 12, false);
        half(out, theme, "ON", x, box.y() + 3, on ? ThemeTokens.TEXT_ON_ACCENT : ThemeTokens.TEXT_MUTED);
        half(out, theme, "OFF", x + HALF + 2, box.y() + 3, on ? ThemeTokens.TEXT_MUTED : ThemeTokens.TEXT);
    }

    private static void half(Painter out, Theme theme, String word, float x, float y, ColorRef color) {
        out.text(word, Math.round(x + (HALF - caption(word)) / 2), y, TextStyle.CAPTION, theme.color(color), TextShadow.NONE);
    }

    // ---- input ----------------------------------------------------------------------------------

    /** Where an option was drawn last frame, for the game test. */
    Rect spot(String control, String option) {
        for (Spot spot : spots) {
            Control c = part.controls().get(spot.control());
            if (c.name().equals(control) && (names(c).isEmpty() || names(c).get(spot.option()).equals(option))) {
                return spot.rect();
            }
        }
        for (int i = 0; i < tracks.size(); i++) {
            if (part.controls().get(i).name().equals(control)) {
                return tracks.get(i);
            }
        }
        return Rect.EMPTY;
    }

    boolean click(float x, float y) {
        keyboard = false;
        if (!area.contains(x, y)) {
            return false;
        }
        for (Spot spot : spots) {
            if (spot.rect().contains(x, y)) {
                focus = spot.control();
                pick(part.controls().get(focus), spot.option());
                return true;
            }
        }
        for (int i = 0; i < tracks.size(); i++) {
            if (tracks.get(i).contains(x, y) && live(part.controls().get(i))) {
                focus = i;
                dragging = i;
                drag(x);
                return true;
            }
        }
        return false;
    }

    /** Where the controls are, for the game test. */
    Rect area() {
        return area;
    }

    boolean dragging() {
        return dragging >= 0;
    }

    void drag(float x) {
        if (dragging >= 0 && part.controls().get(dragging) instanceof Slider slider) {
            Rect track = tracks.get(dragging);
            set(slider, slider.at((x - track.x() - 3) / (track.width() - 6), start(slider)));
        }
    }

    void release() {
        dragging = -1;
    }

    private void set(Slider slider, long value) {
        if (value != number(slider)) {
            keep(Map.of(slider.setting(), slider.value(known.get(slider.setting()), value)));
            tick.accept(UiSound.SLIDE);
        }
    }

    private void keep(Map<String, JsonElement> values) {
        Appearance.batch(() -> {
            StyleCatalog.hide(values.keySet(), settings, known);
            StyleCatalog.keep(values, settings, known);
        });
    }

    private void pick(Control control, int option) {
        switch (control) {
            case Choice choice -> keep(choice.options().get(option).values());
            case Toggle toggle -> keep(Map.of(toggle.setting(), new JsonPrimitive(!on(toggle))));
            case View v -> view = option;
            case Slider slider -> { }
        }
        tick.accept(control instanceof Toggle toggle ? on(toggle) ? UiSound.SWITCH_ON : UiSound.SWITCH_OFF : UiSound.CLICK);
    }

    boolean wheel(double amount) {
        if (most <= 0) {
            return false;
        }
        scroll = Math.clamp(scroll - (float) amount * 18, 0, most);
        return true;
    }

    /** Up and down: the next control that can be used. */
    void move(int by) {
        int count = part.controls().size();
        if (keyboard) {
            for (int i = 0; i < count; i++) {
                focus = Math.floorMod(focus + by, count);
                if (live(part.controls().get(focus))) {
                    break;
                }
            }
        }
        keyboard = true;
        float tile = fit(area.width(), area.height());
        float top = 0;
        for (int i = 0; i < focus; i++) {
            top += height(part.controls().get(i), area.width(), tile) + gap;
        }
        float bottom = top + height(part.controls().get(focus), area.width(), tile);
        scroll = Math.clamp(scroll, bottom - area.height(), Math.max(top, bottom - area.height()));
    }

    /** Left and right: the control's previous or next value. */
    void flip(int by) {
        keyboard = true;
        Control control = part.controls().get(focus);
        if (!live(control)) {
            return;
        }
        switch (control) {
            case Choice choice -> pick(choice, Math.floorMod(Math.max(chosen(choice), by > 0 ? -1 : 0) + by, choice.options().size()));
            case View v -> pick(v, Math.floorMod(view + by, v.options().size()));
            case Toggle toggle -> pick(toggle, 0);
            case Slider slider -> set(slider, slider.next(number(slider), by, start(slider)));
        }
    }

    /** What a screen reader says of the control in use. */
    String spoken() {
        Control control = part.controls().get(focus);
        return control.name() + ": " + switch (control) {
            case Choice choice -> chosen(choice) < 0 ? "your own" : choice.options().get(chosen(choice)).name();
            case View v -> v.options().get(view);
            case Toggle toggle -> on(toggle) ? "on" : "off";
            case Slider slider -> number(slider) + slider.unit();
        };
    }
}
