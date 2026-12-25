package io.github.maltenn.skyblockultimate.platform.ui;

import com.google.gson.JsonElement;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.setting.SavedStyles;
import io.github.maltenn.skyblockultimate.core.setting.SavedStyles.Entry;
import io.github.maltenn.skyblockultimate.core.setting.StyleCode.BadCode;
import io.github.maltenn.skyblockultimate.core.setting.StyleCode.Style;
import io.github.maltenn.skyblockultimate.core.ui.AlphaPainter;
import io.github.maltenn.skyblockultimate.core.ui.Colors;
import io.github.maltenn.skyblockultimate.core.ui.Painter;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.core.ui.anim.Motion;
import io.github.maltenn.skyblockultimate.core.ui.input.Clipboard;
import io.github.maltenn.skyblockultimate.core.ui.input.Key;
import io.github.maltenn.skyblockultimate.core.ui.widget.TextEditState;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.TourStage;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * The player's styles (docs/style-builder.md section 9): what they wear now if it is not saved yet,
 * then every saved style as a small picture of itself. Pointing at one tries it on, Use wears it.
 * A style is passed on as a code: Copy code here, Paste a code there ({@code /sbu style}).
 */
public final class StylesScreen extends SheetScreen {
    private static final int ACROSS = 3;
    private static final float GAP = 8;
    private static final float TILE_H = 75;
    private static final float NAME_H = 16;
    private static final int CARET_MS = 530;

    private final TourStage stage;
    private final AlphaPainter fade = new AlphaPainter();
    private final Clipboard clipboard = new Clipboard() {
        @Override
        public String get() {
            return Minecraft.getInstance().keyboardHandler.getClipboard();
        }

        @Override
        public void set(String text) {
            Minecraft.getInstance().keyboardHandler.setClipboard(text);
        }
    };
    private final List<Rect> tiles = new ArrayList<>();
    private List<Entry> shown = List.of();
    /** What the player wears is in no saved style, so it stands first as a tile of its own. */
    private boolean unsaved;
    private Style now;
    private String look;
    private String nowName;
    private Optional<Entry> edited = Optional.empty();
    private int selected;
    private int firstRow;
    private String said = "";
    private Entry deleted;
    private int deletedAt;
    private TextEditState naming;
    private double openedAt = Double.NaN;
    /** Opened from the setup, so there is a page to go back to. */
    private final boolean step;

    public StylesScreen(HudHost host, net.minecraft.client.gui.screens.Screen parent) {
        super(host, "Styles", parent);
        this.step = parent instanceof WelcomeScreen;
        this.stage = new TourStage(host);
        refresh();
        selected = unsaved ? 0 : Styles.savedAs(settings).map(shown::indexOf).orElse(0);
    }

    // ---- for the game test ----------------------------------------------------------------------

    /** The names on the tiles, in order. */
    public List<String> names() {
        List<String> names = new ArrayList<>();
        for (int i = 0; i < count(); i++) {
            names.add(name(i));
        }
        return names;
    }

    /** Where a tile was drawn last frame, or {@link Rect#EMPTY}. */
    public Rect tileRect(int index) {
        return index < tiles.size() ? tiles.get(index) : Rect.EMPTY;
    }

    /** The line that says what just happened. */
    public String said() {
        return said;
    }

    // ---- what is there --------------------------------------------------------------------------

    private void refresh() {
        // Which look this is can only be told while nothing is tried on over it.
        present(Map.of());
        now = Styles.current(settings);
        look = Looks.name(now.look());
        nowName = Looks.untouched(settings) ? look : "Your mix";
        unsaved = Styles.savedAs(settings).isEmpty();
        edited = Styles.edited(settings);
        // A kept mix the player wears again is the tile of what they wear.
        shown = Styles.saved().entries().stream().filter(entry -> !entry.last()
                || Styles.style(entry).filter(s -> Styles.wears(settings, s)).isEmpty()).toList();
        selected = Math.clamp(selected, 0, count() - 1);
    }

    private int count() {
        return shown.size() + (unsaved ? 1 : 0);
    }

    /** The saved style on a tile; null on the tile of what the player wears now. */
    private Entry entry(int index) {
        int at = index - (unsaved ? 1 : 0);
        return at < 0 || at >= shown.size() ? null : shown.get(at);
    }

    private String name(int index) {
        Entry entry = entry(index);
        if (entry != null) {
            return entry.name();
        }
        return edited.map(e -> e.name() + ", edited").orElse(nowName);
    }

    private Optional<Style> style(int index) {
        Entry entry = entry(index);
        return entry == null ? Optional.of(now) : Styles.style(entry);
    }

    private boolean worn(int index) {
        return entry(index) == null || style(index).filter(s -> Styles.wears(settings, s)).isPresent();
    }

    private void select(int index) {
        endNaming(true);
        selected = Math.clamp(index, 0, count() - 1);
        said = "";
    }

    private void select(Entry entry) {
        refresh();
        selected = Math.max(0, shown.indexOf(entry) + (unsaved ? 1 : 0));
        int row = selected / ACROSS;
        firstRow = Math.clamp(firstRow, Math.max(0, row - 1), row);
    }

    // ---- what can be done -----------------------------------------------------------------------

    private void use() {
        endNaming(true);
        Entry entry = entry(selected);
        style(selected).filter(s -> entry != null).ifPresent(style -> {
            present(Map.of());
            Styles.wear(settings, style, entry.name());
            select(entry);
            said = "This is your SkyBlock now.";
        });
    }

    private void save() {
        endNaming(true);
        Optional<Entry> added = Styles.saved().add(look + " mix", Styles.table().write(now));
        if (added.isEmpty()) {
            said = "That's all the room there is. Delete one first.";
            return;
        }
        Styles.named(settings, added.get().name());
        select(added.get());
        rename();
        said = "Saved. Give it a name.";
    }

    private void saveChanges() {
        edited.ifPresent(entry -> {
            select(Styles.saved().replace(entry, Styles.table().write(now)));
            said = "Saved.";
        });
    }

    private void copy() {
        endNaming(true);
        Entry entry = entry(selected);
        clipboard.set(entry == null ? Styles.table().write(now) : entry.code());
        said = "Copied. Send it to a friend.";
    }

    private void paste() {
        add(clipboard.get());
    }

    /** Adds the style in a text to the saved ones and tries it on. */
    public void add(String text) {
        endNaming(true);
        try {
            Style style = Styles.read(text);
            Optional<Entry> have = shown.stream()
                    .filter(entry -> Styles.style(entry).filter(s -> s.values().equals(style.values())).isPresent()).findFirst();
            Optional<Entry> entry = have.isPresent() ? have
                    : Styles.saved().add("Shared style", Styles.table().write(style));
            if (entry.isEmpty()) {
                said = "That's all the room there is. Delete one first.";
                return;
            }
            select(entry.get());
            said = have.isPresent() ? "You have this one already." : "Added. Press Use to wear it.";
        } catch (BadCode e) {
            said = e.getMessage() + ".";
        }
    }

    private void delete() {
        endNaming(false);
        Entry entry = entry(selected);
        if (entry == null) {
            return;
        }
        present(Map.of());
        deleted = entry;
        deletedAt = Styles.saved().remove(entry);
        refresh();
        said = "Deleted.";
    }

    private void undo() {
        if (deleted == null) {
            return; // two clicks in one frame: the first one brought it back
        }
        Styles.saved().restore(deleted, deletedAt);
        Entry back = deleted;
        deleted = null;
        select(back);
        said = "";
    }

    private void rename() {
        Entry entry = entry(selected);
        if (entry != null) {
            naming = new TextEditState(SavedStyles.NAME_LENGTH, c -> c >= 32 && c != 127 && c != '§');
            naming.setText(entry.name());
            naming.moveTo(0, false);
            naming.moveTo(entry.name().length(), true);
            said = "";
        }
    }

    private void endNaming(boolean keep) {
        if (naming == null) {
            return;
        }
        String name = naming.text();
        naming = null;
        Entry entry = entry(selected);
        if (keep && entry != null) {
            Entry renamed = Styles.saved().rename(entry, name);
            if (worn(selected)) {
                Styles.named(settings, renamed.name());
            }
            select(renamed);
        }
        said = "";
    }

    /** Back, or another screen: a name still being typed is kept, as with a click beside it. */
    @Override
    public void removed() {
        endNaming(true);
        super.removed();
    }

    // ---- drawing --------------------------------------------------------------------------------

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        if (minecraft == null || minecraft.level == null) {
            super.extractBackground(graphics);
        } else {
            veil(graphics);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        host.advanceClocks();
        hits.clear();
        tiles.clear();
        try {
            draw(graphics);
        } catch (RuntimeException | LinkageError e) {
            failed("the styles", e);
        } finally {
            host.painter().end();
        }
    }

    private void draw(GuiGraphicsExtractor graphics) {
        Theme theme = Themes.blocky(host.runtime().theme());
        MinecraftPainter base = host.painter().begin(graphics);
        Rect s = sheetRect();
        if (Double.isNaN(openedAt)) {
            openedAt = host.clock().now();
        }
        float there = EASE.apply(progress(openedAt, Motion.OPEN_MS));
        base.pushTransform(Motion.slide(there, Motion.SLIDE_PANEL, Surfaces.pixel(theme)), 0, 1);
        Painter out = there < 1 ? fade.wrap(base, there) : base;
        Surfaces.sheet(out, theme, s.x(), s.y(), s.width(), s.height(), 0, solid(theme), true);
        out.grain(s.x(), s.y(), s.width(), s.height(), 0, theme.number(ThemeTokens.GRAIN_SURFACE, 0) / 1000f);
        out.text("Styles", s.x() + PAD, s.y() + PAD - 1, TextStyle.TITLE, theme.color(ThemeTokens.ACCENT_TEXT), TextShadow.NONE);
        button(out, theme, "Paste a code", "paste", new Rect(s.right() - 30 - 92, s.y() + PAD - 4, 92, 18), false, this::paste);
        cross(out, theme, new Rect(s.right() - 26, s.y() + PAD - 5, 20, 20));

        float foot = s.bottom() - PAD - 20;
        Rect grid = new Rect(s.x() + PAD, s.y() + PAD + 20, s.width() - 2 * PAD, foot - 20 - (s.y() + PAD + 20));
        int pointed = grid(out, base, graphics, theme, grid);
        said(out, theme, s.x() + PAD, foot - 14, s.width() - 2 * PAD);
        footer(out, theme, s.x() + PAD, foot, s.width() - 2 * PAD);
        base.popTransform();
        int tried = pointed >= 0 ? pointed : selected;
        Map<String, JsonElement> values = entry(tried) == null || naming != null ? Map.of()
                : style(tried).map(Style::values).orElse(Map.of());
        present(values);
    }

    /** As tall as the styles need, up to the full sheet. */
    @Override
    Rect sheetRect() {
        Rect full = super.sheetRect();
        int rows = Math.ceilDiv(Math.max(1, count()), ACROSS);
        float h = Math.min(full.height(), 2 * PAD + 60 + rows * (TILE_H + GAP) - GAP);
        return new Rect(full.x(), Math.round((height - h) / 2), full.width(), h);
    }

    /** The tiles, three across; returns the one under the pointer, or -1. */
    private int grid(Painter out, MinecraftPainter base, GuiGraphicsExtractor graphics, Theme theme, Rect area) {
        int rows = (count() + ACROSS - 1) / ACROSS;
        int fit = Math.max(1, (int) ((area.height() + GAP) / (TILE_H + GAP)));
        firstRow = Math.clamp(firstRow, 0, Math.max(0, rows - fit));
        boolean more = rows > fit;
        float w = Math.round((area.width() - (more ? 7 : 0) - (ACROSS - 1) * GAP) / ACROSS);
        int pointed = -1;
        for (int i = 0; i < count(); i++) {
            int row = i / ACROSS - firstRow;
            if (row < 0 || row >= fit) {
                tiles.add(Rect.EMPTY);
                continue;
            }
            Rect r = new Rect(area.x() + i % ACROSS * (w + GAP), area.y() + row * (TILE_H + GAP), w,
                    Math.min(TILE_H, area.height()));
            tiles.add(r);
            boolean hover = over(r);
            if (hover) {
                pointed = i;
            }
            tile(out, base, graphics, theme, i, r, hover);
            int index = i;
            if (naming == null || i != selected) {
                hits.add(new Hit(r, () -> {
                    select(index);
                    click(1.1f);
                }, "tile " + i));
            }
        }
        if (more) {
            float tall = area.height();
            float x = area.right() - 3;
            out.fillRect(x, area.y(), 3, tall, 0, theme.color(ThemeTokens.SURFACE_SUNKEN) | 0xFF000000);
            out.fillRect(x, Math.round(area.y() + tall * firstRow / rows), 3, Math.round(tall * fit / rows), 0,
                    theme.color(ThemeTokens.TEXT_MUTED) | 0xFF000000);
        }
        return pointed;
    }

    private void tile(Painter out, MinecraftPainter base, GuiGraphicsExtractor graphics, Theme theme, int index, Rect r,
            boolean hover) {
        boolean on = index == selected;
        Surfaces.fill(out, theme, Surfaces.Kind.SUNKEN, r.x(), r.y(), r.width(), r.height(), 0,
                theme.color(ThemeTokens.SURFACE_SUNKEN) | 0xFF000000);
        Rect picture = new Rect(r.x() + 2, r.y() + 2, r.width() - 4, r.height() - NAME_H - 3);
        Optional<Style> style = style(index);
        if (style.isPresent()) {
            stage.style(graphics, base, style.get().values(), picture);
        } else {
            centred(out, "Needs a newer version", r.centerX(), picture.y() + picture.height() / 2 - 4, TextStyle.CAPTION,
                    theme.color(ThemeTokens.TEXT_MUTED));
        }
        float ty = r.bottom() - NAME_H + 3;
        if (on && naming != null) {
            field(out, theme, new Rect(r.x() + 2, r.bottom() - NAME_H, r.width() - 4, NAME_H - 2));
        } else {
            boolean worn = worn(index);
            String mark = worn ? "In use" : "";
            float marked = worn ? measure.width(mark, TextStyle.CAPTION) + 6 : 0;
            out.pushClip(r.x(), r.bottom() - NAME_H, r.width() - 5 - marked, NAME_H);
            out.text(name(index), r.x() + 5, ty, TextStyle.CAPTION,
                    theme.color(on || hover ? ThemeTokens.TEXT : ThemeTokens.TEXT_SECONDARY), TextShadow.NONE);
            out.popClip();
            if (worn) {
                out.text(mark, r.right() - 5 - measure.width(mark, TextStyle.CAPTION), ty, TextStyle.CAPTION,
                        theme.color(ThemeTokens.ACCENT_TEXT), TextShadow.NONE);
            }
        }
        if (on || hover) {
            int ring = theme.color(ThemeTokens.ACCENT);
            out.strokeRect(r.x(), r.y(), r.width(), r.height(), 1, 0, on ? ring : Colors.withAlpha(ring, 0x70));
        }
    }

    private void field(Painter out, Theme theme, Rect r) {
        out.fillRect(r.x(), r.y(), r.width(), r.height(), 0, theme.color(ThemeTokens.SURFACE_RAISED) | 0xFF000000);
        float x = r.x() + 3;
        String text = naming.text();
        float from = measure.width(text.substring(0, naming.selectionStart()), TextStyle.CAPTION);
        float to = measure.width(text.substring(0, naming.selectionEnd()), TextStyle.CAPTION);
        if (naming.hasSelection()) {
            out.fillRect(x + from, r.y() + 2, to - from, r.height() - 4, 0, Colors.withAlpha(theme.color(ThemeTokens.ACCENT), 0x90));
        }
        out.text(text, x, r.y() + 3, TextStyle.CAPTION, theme.color(ThemeTokens.TEXT), TextShadow.NONE);
        if (host.clock().reducedMotion() || (long) host.clock().now() / CARET_MS % 2 == 0) {
            float caret = measure.width(text.substring(0, naming.caret()), TextStyle.CAPTION);
            out.fillRect(Math.round(x + caret), r.y() + 2, 1, r.height() - 4, 0, theme.color(ThemeTokens.TEXT));
        }
    }

    private void said(Painter out, Theme theme, float x, float y, float w) {
        String text = !said.isEmpty() ? said : shown.isEmpty() ? "Save your look, or paste a friend's code."
                : "Point at a style to try it on.";
        out.text(text, x, y, TextStyle.BODY, theme.color(said.isEmpty() ? ThemeTokens.TEXT_MUTED : ThemeTokens.TEXT_SECONDARY),
                TextShadow.NONE);
        if (deleted != null && said.equals("Deleted.")) {
            quiet(out, theme, "Undo", "Undo", new Rect(x + Math.round(measure.width(text, TextStyle.BODY)) + 8, y - 2, 34, 13),
                    true, this::undo);
        }
    }

    /** Back at the left when the setup led here; at the right what the selected style allows, the main thing last. */
    private void footer(Painter out, Theme theme, float x, float y, float w) {
        if (step) {
            button(out, theme, "Back", "back", new Rect(x, y, 46, 20), false, this::onClose);
        }
        float right = x + w;
        Entry entry = entry(selected);
        if (entry == null) {
            if (edited.isPresent()) {
                right = key(out, theme, "Save changes", right, y, true, this::saveChanges);
                right = key(out, theme, "Save as new", right, y, false, this::save);
            } else {
                right = key(out, theme, "Save this look", right, y, true, this::save);
            }
            key(out, theme, "Copy code", right, y, false, this::copy);
            return;
        }
        if (!worn(selected) && style(selected).isPresent()) {
            right = key(out, theme, "Use", right, y, true, this::use);
        }
        right = key(out, theme, "Copy code", right, y, false, this::copy);
        right = key(out, theme, "Rename", right, y, false, () -> {
            if (naming != null) {
                endNaming(true);
            } else {
                rename();
            }
        });
        key(out, theme, "Delete", right, y, false, this::delete);
    }

    private float key(Painter out, Theme theme, String label, float right, float y, boolean primary, Runnable action) {
        float w = Math.max(primary ? 64 : 0, Math.round(measure.width(label, TextStyle.MEDIUM)) + 18);
        button(out, theme, label, label, new Rect(right - w, y, w, 20), primary, () -> {
            click(1);
            action.run();
        });
        return right - w - 5;
    }

    // ---- input ----------------------------------------------------------------------------------

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (MouseButtons.toolkit(event) != io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent.LEFT) {
            return false;
        }
        boolean onTile = tiles.stream().anyMatch(r -> r.contains((float) event.x(), (float) event.y()));
        if (press(event)) {
            if (doubleClick && onTile && !worn(selected)) {
                use();
            }
            return true;
        }
        if (!onTile) {
            endNaming(true);
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        firstRow -= (int) Math.signum(vertical);
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        Key key = HudEditorScreen.key(event);
        if (naming != null) {
            if (key == Key.ESCAPE || key == Key.ENTER) {
                endNaming(key == Key.ENTER);
            } else if (!naming.key(new io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent(key,
                    HudEditorScreen.modifiers(event)), clipboard)) {
                int typed = KeyText.typed(event);
                if (typed != 0) {
                    naming.typed(typed);
                }
            }
            return true;
        }
        boolean control = event.hasControlDownWithQuirk();
        switch (key) {
            case ESCAPE -> onClose();
            case LEFT -> step(-1);
            case RIGHT, TAB -> step(1);
            case UP -> step(-ACROSS);
            case DOWN -> step(ACROSS);
            case DELETE -> delete();
            case ENTER, SPACE -> {
                if (entry(selected) != null) {
                    if (!worn(selected)) {
                        use();
                    }
                } else if (edited.isPresent()) {
                    saveChanges();
                } else {
                    save();
                }
            }
            case C, V -> {
                if (!control) {
                    return super.keyPressed(event);
                }
                if (key == Key.C) {
                    copy();
                } else {
                    paste();
                }
            }
            default -> {
                return super.keyPressed(event);
            }
        }
        return true;
    }

    private void step(int by) {
        int to = selected + by;
        if (to >= 0 && to < count()) {
            select(to);
            int row = selected / ACROSS;
            firstRow = Math.clamp(firstRow, Math.max(0, row - 1), row);
        }
    }

    @Override
    protected void updateNarrationState(NarrationElementOutput output) {
        output.add(NarratedElementType.TITLE, getTitle());
        output.add(NarratedElementType.HINT, Component.literal(naming != null
                ? "Name: " + naming.text() + ". Enter keeps it."
                : name(selected) + (worn(selected) ? ", in use" : "") + ", " + (selected + 1) + " of " + count() + ". " + said
                        + " Arrow keys choose, Enter " + (entry(selected) == null ? "saves" : "uses")
                        + " it, Control C copies its code, Control V adds one."));
    }
}
