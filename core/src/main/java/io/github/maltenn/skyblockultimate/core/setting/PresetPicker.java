package io.github.maltenn.skyblockultimate.core.setting;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.preset.Presets;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.widget.Button;
import io.github.maltenn.skyblockultimate.core.ui.widget.Component;
import io.github.maltenn.skyblockultimate.core.ui.widget.Role;
import io.github.maltenn.skyblockultimate.core.ui.widget.Segmented;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiContext;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntSupplier;

/**
 * How much the mod shows, for everything or for one area (docs/settings-presets.md): the levels side by side, and what
 * puts the player's own changes there back to it. On a narrow sheet the levels stand under the name.
 */
final class PresetPicker extends Component {
    static final float HEIGHT = 30;
    static final float NARROW_HEIGHT = 48;
    /** A setting's row and its control. */
    private static final float ROW = 16;
    /** The control column of the rows under it. */
    private static final float RIGHT = 16;

    private final String line;
    private final float labelX;
    private final boolean narrow;
    private final Segmented levels;
    private final Button reset;
    private final IntSupplier changed;
    private final boolean asks;
    private boolean asked;
    private int count = -1;

    /**
     * @param name of the area for the narrator, empty for the one for everything
     * @param line under its name: what picking one here does
     * @param changed how many settings the player has at something else than the preset
     * @param asks whether the first press on Reset only asks
     */
    PresetPicker(String name, List<String> levels, String level, String line, float labelX, boolean narrow,
            Consumer<String> pick, IntSupplier changed, Runnable putBack, boolean asks) {
        this.line = line;
        this.labelX = labelX;
        this.narrow = narrow;
        this.changed = changed;
        this.asks = asks;
        this.levels = adopt(new Segmented(name.isEmpty() ? "Preset" : "Preset for " + name, levels, PresetPicker::nameOf, level, pick));
        this.reset = adopt(new Button("", () -> {
            if (asks && !asked) {
                asked = true;
                count = -1;
                refresh();
            } else {
                putBack.run();
            }
        }));
    }

    static String nameOf(String level) {
        return switch (level) {
            case Presets.OFF -> "Off";
            case Presets.MINIMAL -> "Minimal";
            case Presets.BALANCED -> "Balanced";
            default -> "Everything";
        };
    }

    Segmented levels() {
        return levels;
    }

    Button reset() {
        return reset;
    }

    /** Counts again after a setting changed. */
    void refresh() {
        int now = changed.getAsInt();
        if (now == count) {
            return;
        }
        if (count >= 0) {
            asked = false;
        }
        count = now;
        reset.setText("Reset " + count + (asked ? "?" : ""));
        if (context != null) {
            arrange(context);
        }
        repaint();
    }

    private UiContext context;

    @Override
    public List<Component> children() {
        return count > 0 ? List.of(levels, reset) : List.of(levels);
    }

    @Override
    public Role role() {
        return Role.GROUP;
    }

    @Override
    public String label() {
        return levels.label();
    }

    @Override
    public Size measure(UiContext ctx, Constraints c) {
        return new Size(c.clampWidth(Float.MAX_VALUE), c.clampHeight(narrow ? NARROW_HEIGHT : HEIGHT));
    }

    @Override
    protected void arrange(UiContext ctx) {
        context = ctx;
        if (count < 0) {
            refresh();
            return;
        }
        Rect b = bounds();
        float right = b.right() - RIGHT;
        float button = reset.measure(ctx, Constraints.UNBOUNDED).width();
        // Beside the levels the line under the name keeps its room, as long as the levels stay readable.
        float room = right - b.x() - labelX;
        if (!narrow) {
            float text = ctx.measurer().width(line, TextStyle.CAPTION) + 9;
            room = Math.max(levels.least(ctx), room - text - (count > 0 ? button + 6 : 0));
        }
        float width = Math.min(levels.measure(ctx, Constraints.UNBOUNDED).width(), room);
        float y = b.y() + (narrow ? 28 : 6);
        levels.setBounds(new Rect(narrow ? b.x() + labelX : right - width, y, width, ROW), ctx);
        reset.setBounds(new Rect(narrow ? right - button : right - width - 6 - button, narrow ? b.y() + 3 : y - 1, button, ROW + 2), ctx);
    }

    @Override
    public void paint(DrawList out, UiContext ctx) {
        refresh();
        Rect b = bounds();
        var theme = ctx.theme();
        float x = b.x() + labelX;
        float end = count > 0 ? reset.bounds().x() : narrow ? b.right() - RIGHT : levels.bounds().x();
        float room = end - 8 - x;
        out.text(SettingsPage.fit(ctx, "Preset", TextStyle.MEDIUM, room), x, SettingsPage.textY(ctx, b.y() + 2, ROW, TextStyle.MEDIUM), TextStyle.MEDIUM,
                theme.color(ThemeTokens.TEXT), TextShadow.NONE);
        out.text(SettingsPage.fit(ctx, line, TextStyle.CAPTION, room), x, Math.round(b.y() + 2 + ROW - 3), TextStyle.CAPTION,
                theme.color(ThemeTokens.TEXT_MUTED), TextShadow.NONE);
        for (Component child : children()) {
            child.paint(out, ctx);
        }
    }
}
