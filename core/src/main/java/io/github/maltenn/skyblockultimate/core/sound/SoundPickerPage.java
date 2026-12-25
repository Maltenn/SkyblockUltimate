package io.github.maltenn.skyblockultimate.core.sound;

import io.github.maltenn.skyblockultimate.api.alert.SoundChoice;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.core.ui.input.Key;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import io.github.maltenn.skyblockultimate.core.ui.widget.Button;
import io.github.maltenn.skyblockultimate.core.ui.widget.CloseButton;
import io.github.maltenn.skyblockultimate.core.ui.widget.Component;
import io.github.maltenn.skyblockultimate.core.ui.widget.Marks;
import io.github.maltenn.skyblockultimate.core.ui.widget.Role;
import io.github.maltenn.skyblockultimate.core.ui.widget.ScrollList;
import io.github.maltenn.skyblockultimate.core.ui.widget.Slider;
import io.github.maltenn.skyblockultimate.core.ui.widget.TextEditState;
import io.github.maltenn.skyblockultimate.core.ui.widget.TextField;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * The sound picker ({@code /sbu sound}, docs/everyday.md): the mod's alerts on the left with what each
 * plays now, every sound the game can play on the right. Clicking a sound plays it, Use keeps it.
 * Lives in core so it is tested without the game.
 */
public final class SoundPickerPage extends Component implements CloseButton.Host {
    /**
     * @param label what the row says first, such as a file name or a sound id
     * @param detail the quiet words at the right, such as the game's subtitle; searched too
     */
    public record Entry(String label, String detail, SoundChoice choice) {
        boolean matches(String[] words) {
            String text = (label.replace('_', ' ') + " " + label + " " + detail).toLowerCase(Locale.ROOT);
            for (String word : words) {
                if (!text.contains(word)) return false;
            }
            return true;
        }

        boolean same(SoundChoice other) {
            return other != null && choice.kind() == other.kind() && choice.name().equals(other.name());
        }
    }

    /** One alert whose sound can be changed. {@code spec} is blank while it plays its own sound,
     * which the row calls {@code unset}. */
    public record Target(String name, Supplier<String> spec, Consumer<String> save, String unset) {
        public Target(String name, Supplier<String> spec, Consumer<String> save) {
            this(name, spec, save, "Default");
        }
    }

    static final float MAX_W = 520, MAX_H = 300, PAD = 8, LIST_W = 136, ROW_H = 18, TARGET_H = 24, FOOT_H = 24;

    private final List<Target> targets;
    private final Consumer<SoundChoice> player;
    private final Supplier<String> note;
    private final TextField search = adopt(new TextField("Search sounds", new TextEditState(), ignored -> filter())
            .searchGlass());
    private final ScrollList rows = adopt(new ScrollList(0, ROW_H, Row::new).gutter(8));
    private final Slider volume = adopt(new Slider("Volume", 0, 100, 5, 100, ignored -> { }).showValue());
    private final Slider pitch = adopt(new Slider("Pitch", 50, 200, 5, 100, ignored -> { }).showValue());
    private final Button play = adopt(new Button("Play", this::play));
    private final Button use = adopt(new Button("Use", this::use));
    private final Button reset = adopt(new Button("", this::reset));
    private final Button folder;
    private final List<TargetRow> targetRows = new ArrayList<>();
    private List<Entry> entries = List.of();
    private List<Entry> shown = List.of();
    private Entry picked;
    private int target;
    private Runnable used = () -> { };
    private final CloseButton close = adopt(new CloseButton());
    private Rect sheet = Rect.EMPTY;

    /**
     * @param player plays a sound as it would sound in an alert, stopping the one before
     * @param note a short warning when alerts would not play the choice, or blank
     */
    public SoundPickerPage(List<Target> targets, Consumer<SoundChoice> player, Supplier<String> note, Runnable openFolder) {
        this.targets = List.copyOf(targets);
        this.player = player;
        this.note = note;
        folder = adopt(new Button("My sounds", openFolder));
        reset.setText(targets.getFirst().unset());
        for (int i = 0; i < targets.size(); i++) targetRows.add(adopt(new TargetRow(i)));
        load();
    }

    /** All sounds in the order they are listed. Keeps the search and the picked sound. */
    public void setEntries(List<Entry> value) {
        entries = List.copyOf(value);
        SoundChoice before = picked == null ? current() : picked.choice();
        picked = find(before);
        filter();
    }

    /** What happens after Use has kept a sound, such as closing the page. Nothing by default. */
    public void onUse(Runnable value) {
        used = value;
    }

    @Override
    public CloseButton closeButton() {
        return close;
    }

    public TextField search() {
        return search;
    }

    public List<Entry> shown() {
        return shown;
    }

    public Entry picked() {
        return picked;
    }

    public Target target() {
        return targets.get(target);
    }

    private Entry find(SoundChoice choice) {
        return entries.stream().filter(entry -> entry.same(choice)).findFirst().orElse(null);
    }

    private SoundChoice current() {
        return SoundChoice.parse(target().spec().get()).orElse(null);
    }

    private void filter() {
        String[] words = search.state().text().toLowerCase(Locale.ROOT).strip().split("\\s+");
        shown = entries.stream().filter(entry -> entry.matches(words)).toList();
        rows.setCount(shown.size());
        rows.scrollTo(0);
        reveal();
        repaint();
    }

    private void reveal() {
        int at = place();
        if (at >= 0) rows.reveal(at);
    }

    /** Where the picked sound is in the list, or -1. */
    private int place() {
        return picked == null ? -1 : shown.indexOf(picked);
    }

    /** Shows what the chosen alert plays now. */
    private void load() {
        SoundChoice now = current();
        picked = find(now);
        volume.setValue(now == null ? 100 : now.volume() * 100);
        pitch.setValue(now == null ? 100 : now.pitch() * 100);
        reveal();
        repaint();
    }

    public void selectTarget(int index) {
        if (index < 0 || index >= targets.size()) return;
        target = index;
        load();
    }

    /** Picks a sound and plays it. */
    public void pick(int index) {
        if (index < 0 || index >= shown.size()) return;
        picked = shown.get(index);
        rows.reveal(index);
        play();
        repaint();
    }

    private SoundChoice choice() {
        return new SoundChoice(picked.choice().kind(), picked.choice().name(), Math.round(volume.value()) / 100.0,
                Math.round(pitch.value()) / 100.0);
    }

    private void play() {
        if (picked != null) player.accept(choice());
    }

    private void use() {
        if (picked == null) return;
        target().save().accept(choice().spec());
        used.run();
        repaint();
    }

    private void reset() {
        target().save().accept("");
        load();
    }

    @Override
    public Role role() {
        return Role.GROUP;
    }

    @Override
    public String label() {
        return "Sounds, " + target().name() + (picked == null ? "" : ", " + picked.label());
    }

    @Override
    public List<Component> children() {
        var all = new ArrayList<Component>(targetRows);
        all.addAll(List.of(search, rows, volume, pitch, play, use, reset, folder, close));
        return all;
    }

    @Override
    public Size measure(UiContext ctx, Constraints c) {
        return new Size(c.clampWidth(Float.MAX_VALUE), c.clampHeight(Float.MAX_VALUE));
    }

    @Override
    protected void arrange(UiContext ctx) {
        Rect b = bounds();
        float w = Math.round(Math.min(MAX_W, b.width() - 16)), h = Math.round(Math.min(MAX_H, b.height() - 12));
        sheet = rect(Math.round(b.x() + (b.width() - w) / 2), Math.round(b.y() + (b.height() - h) / 2), w, h);
        float top = sheet.y() + 30, bottom = sheet.bottom() - PAD;
        float listW = Math.min(LIST_W, Math.round(w * 0.32f));
        float x = sheet.x() + PAD, right = sheet.right() - PAD;
        float folderH = 18;
        float targetH = Math.min(TARGET_H, (bottom - folderH - 4 - top) / Math.max(1, targets.size()));
        for (int i = 0; i < targetRows.size(); i++) {
            targetRows.get(i).setBounds(rect(x, top + i * targetH, listW, targetH), ctx);
        }
        folder.setBounds(rect(x, bottom - folderH, listW, folderH), ctx);
        float cx = x + listW + PAD;
        search.setBounds(rect(cx, sheet.y() + 6, close.place(sheet, sheet.y() + 16, ctx) - 4 - cx, 20), ctx);
        // Two lines under the list: how it plays, then what to do with it.
        float actions = bottom - 18;
        float sliders = actions - FOOT_H;
        rows.setBounds(rect(cx, top, right - cx, Math.max(ROW_H, sliders - 4 - top)), ctx);
        float half = (right - cx - PAD) / 2;
        float labelW = Math.max(ctx.measurer().width("Volume", TextStyle.BODY), ctx.measurer().width("Pitch", TextStyle.BODY)) + 6;
        volume.setBounds(rect(cx + labelW, sliders + 4, half - labelW, 16), ctx);
        pitch.setBounds(rect(cx + half + PAD + labelW, sliders + 4, half - labelW, 16), ctx);
        float third = (right - cx - 2 * 4) / 3;
        play.setBounds(rect(cx, actions, third, 18), ctx);
        use.setBounds(rect(cx + third + 4, actions, third, 18), ctx);
        reset.setBounds(rect(cx + 2 * (third + 4), actions, third, 18), ctx);
    }

    private static Rect rect(float x, float y, float width, float height) {
        return new Rect(x, y, Math.max(0, width), Math.max(0, height));
    }

    @Override
    public boolean onKey(KeyEvent event) {
        int at = place();
        switch (event.key()) {
            case UP -> pick(at < 0 ? 0 : Math.max(0, at - 1));
            case DOWN -> pick(at < 0 ? 0 : Math.min(shown.size() - 1, at + 1));
            case ENTER -> use();
            case PAGE_UP, PAGE_DOWN -> rows.onKey(event);
            case ESCAPE -> {
                if (search.state().text().isEmpty()) return false;
                search.setText("");
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    /** Typing anywhere searches. */
    @Override
    public boolean onChar(int codePoint) {
        search.requestFocus();
        return search.onChar(codePoint);
    }

    @Override
    public boolean onPointerDown(PointerEvent event) {
        return sheet.contains(event.x(), event.y());
    }

    @Override
    public void paint(DrawList out, UiContext ctx) {
        Theme theme = ctx.theme();
        Surfaces.sheet(out, theme, sheet.x(), sheet.y(), sheet.width(), sheet.height(),
                Surfaces.round(theme, theme.number(ThemeTokens.RADIUS_LARGE, 5)), theme.color(ThemeTokens.SURFACE), true);
        out.text("Sounds", sheet.x() + PAD, sheet.y() + 9, TextStyle.TITLE, theme.color(ThemeTokens.ACCENT_TEXT), TextShadow.NONE);
        Rect list = rows.bounds();
        Surfaces.fill(out, theme, Surfaces.Kind.SUNKEN, list.x() - 1, list.y() - 1, list.width() + 2, list.height() + 2,
                Surfaces.round(theme, 2), theme.color(ThemeTokens.SURFACE_SUNKEN));
        for (Component child : children()) child.paint(out, ctx);
        if (shown.isEmpty()) {
            out.text(entries.isEmpty() ? "Loading" : "No match", list.x() + 6, list.y() + 6, TextStyle.BODY,
                    theme.color(ThemeTokens.TEXT_MUTED), TextShadow.NONE);
        }
        caption(out, theme, "Volume", rows.bounds().x(), volume.bounds().y());
        caption(out, theme, "Pitch", pitch.bounds().x() - (volume.bounds().x() - rows.bounds().x()), pitch.bounds().y());
        String warning = note.get();
        if (!warning.isBlank()) {
            float width = ctx.measurer().width(warning, TextStyle.CAPTION);
            float x = list.right() - width - 10, y = list.bottom() - 15;
            Surfaces.fill(out, theme, Surfaces.Kind.RAISED, x - 4, y - 2, width + 8, 13, Surfaces.round(theme, 2),
                    theme.color(ThemeTokens.SURFACE_RAISED));
            out.text(warning, x, y, TextStyle.CAPTION, theme.color(ThemeTokens.WARNING), TextShadow.NONE);
        }
    }

    private static void caption(DrawList out, Theme theme, String text, float x, float y) {
        out.text(text, x, y + 3, TextStyle.BODY, theme.color(ThemeTokens.TEXT_SECONDARY), TextShadow.NONE);
    }

    /** One alert, with what it plays now. */
    private final class TargetRow extends Component {
        private final int index;

        TargetRow(int index) {
            this.index = index;
        }

        @Override
        public Role role() {
            return Role.BUTTON;
        }

        @Override
        public String label() {
            return targets.get(index).name();
        }

        @Override
        public String valueText() {
            String spec = targets.get(index).spec().get();
            if (spec.isBlank()) return targets.get(index).unset();
            return SoundChoice.parse(spec).map(choice -> choice.kind() == SoundChoice.Kind.NONE ? "Silent"
                    : choice.name().replaceFirst("^minecraft:", "")).orElse("Not a sound");
        }

        @Override
        public Size measure(UiContext ctx, Constraints c) {
            return new Size(c.clampWidth(LIST_W), c.clampHeight(TARGET_H));
        }

        @Override
        public boolean onPointerDown(PointerEvent event) {
            selectTarget(index);
            return true;
        }

        @Override
        public boolean focusable() {
            return true;
        }

        @Override
        public boolean onKey(KeyEvent event) {
            // Enter on the chosen alert means Use, as everywhere else on the page.
            if (index == target || event.key() != Key.ENTER && event.key() != Key.SPACE) return false;
            selectTarget(index);
            return true;
        }

        @Override
        public void paint(DrawList out, UiContext ctx) {
            Rect b = bounds();
            Theme theme = ctx.theme();
            boolean selected = index == target;
            Marks.row(out, theme, b, selected, isHovered() || focusVisible());
            boolean two = b.height() >= 22;
            String value = valueText();
            float width = b.width() - 12;
            float vw = ctx.measurer().width(Marks.fit(ctx, value, width / 2, TextStyle.CAPTION), TextStyle.CAPTION);
            out.text(Marks.fit(ctx, label(), two ? width : width - vw - 4, TextStyle.BODY), b.x() + 7, b.y() + (two ? 3 : 4),
                    TextStyle.BODY, theme.color(selected ? ThemeTokens.TEXT : ThemeTokens.TEXT_SECONDARY), TextShadow.NONE);
            out.text(Marks.fit(ctx, value, two ? width : width / 2, TextStyle.CAPTION), two ? b.x() + 7 : b.right() - 5 - vw,
                    b.y() + (two ? 13 : 5), TextStyle.CAPTION,
                    theme.color(targets.get(index).spec().get().isBlank() ? ThemeTokens.TEXT_MUTED : ThemeTokens.ACCENT_TEXT), TextShadow.NONE);
        }
    }

    /** One sound. */
    private final class Row extends Component {
        private final Entry entry;
        private final int index;

        Row(int index) {
            this.index = index;
            entry = shown.get(index);
        }

        @Override
        public Role role() {
            return Role.BUTTON;
        }

        @Override
        public String label() {
            return entry.label();
        }

        @Override
        public String valueText() {
            return entry.detail();
        }

        @Override
        public Size measure(UiContext ctx, Constraints c) {
            return new Size(c.clampWidth(200), c.clampHeight(ROW_H));
        }

        @Override
        public boolean onPointerDown(PointerEvent event) {
            if (event.button() != PointerEvent.LEFT) return false;
            pick(index);
            return true;
        }

        @Override
        public void paint(DrawList out, UiContext ctx) {
            Rect b = bounds();
            Theme theme = ctx.theme();
            boolean selected = entry == picked;
            Marks.row(out, theme, b, selected, isHovered());
            float width = b.width() - 12;
            String detail = Marks.fit(ctx, entry.detail(), width * 0.45f, TextStyle.CAPTION);
            float dw = ctx.measurer().width(detail, TextStyle.CAPTION);
            out.text(Marks.fit(ctx, entry.label(), width - dw - 6, TextStyle.BODY), b.x() + 7, b.y() + 4, TextStyle.BODY,
                    theme.color(selected ? ThemeTokens.TEXT : ThemeTokens.TEXT_SECONDARY), TextShadow.NONE);
            out.text(detail, b.right() - 5 - dw, b.y() + 5, TextStyle.CAPTION, theme.color(ThemeTokens.TEXT_MUTED), TextShadow.NONE);
        }
    }
}
