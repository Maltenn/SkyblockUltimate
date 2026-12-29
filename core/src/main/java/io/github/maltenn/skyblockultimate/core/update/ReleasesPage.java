package io.github.maltenn.skyblockultimate.core.update;

import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.data.ModRelease;
import io.github.maltenn.skyblockultimate.core.dialogue.DialogueView;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.core.ui.input.Key;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import io.github.maltenn.skyblockultimate.core.ui.widget.CloseButton;
import io.github.maltenn.skyblockultimate.core.ui.widget.Component;
import io.github.maltenn.skyblockultimate.core.ui.widget.Marks;
import io.github.maltenn.skyblockultimate.core.ui.widget.Role;
import io.github.maltenn.skyblockultimate.core.ui.widget.ScrollList;
import io.github.maltenn.skyblockultimate.core.ui.widget.SheetFrame;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiContext;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** The changelog ({@code /sbu update notes}): versions left, what one of them changed right. Only reads. */
@SuppressWarnings("this-escape")
public final class ReleasesPage extends Component implements CloseButton.Host {
    private static final float MAX_W = 460, MAX_H = 250, PAD = 8, LIST_W = 120, ROW_H = 18, LINE_H = 11;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);

    /** One row of wrapped text, with a mark where a change begins. */
    private record Line(String text, boolean begins) {}

    private final List<ModRelease> releases;
    private final Optional<SemVer> running;
    private final ScrollList versions = adopt(new ScrollList(0, ROW_H, Version::new).gutter(8));
    private final ScrollList notes = adopt(new ScrollList(0, LINE_H, Note::new).gutter(8));
    private List<Line> lines = List.of();
    private int chosen;
    private final CloseButton close = adopt(new CloseButton());
    private final SheetFrame frame = new SheetFrame(close);
    private Rect sheet = Rect.EMPTY;

    /** @param releases newest first; it opens on the version that runs, when it is listed */
    public ReleasesPage(List<ModRelease> releases, Optional<SemVer> running) {
        this.releases = List.copyOf(releases);
        this.running = running;
        versions.setCount(releases.size());
        for (int i = 0; i < releases.size(); i++) if (mine(releases.get(i))) chosen = i;
    }

    private boolean mine(ModRelease release) {
        return running.filter(release.version()::equals).isPresent();
    }

    public void select(int index) {
        chosen = Math.clamp(index, 0, Math.max(0, releases.size() - 1));
        versions.reveal(chosen);
        notes.scrollTo(0);
        relayout();
    }

    public int chosen() {
        return chosen;
    }

    @Override
    public CloseButton closeButton() {
        return close;
    }

    @Override
    public Rect sheetBounds() {
        return sheet;
    }

    @Override
    public Role role() {
        return Role.GROUP;
    }

    @Override
    public String label() {
        return releases.isEmpty() ? "No release notes yet"
                : releases.get(chosen).version() + ", " + String.join(", ", releases.get(chosen).lines());
    }

    @Override
    public List<Component> children() {
        return List.of(versions, notes, close);
    }

    @Override
    public Size measure(UiContext ctx, Constraints c) {
        return new Size(c.clampWidth(Float.MAX_VALUE), c.clampHeight(Float.MAX_VALUE));
    }

    @Override
    protected void arrange(UiContext ctx) {
        Rect b = bounds();
        sheet = SheetFrame.centred(b, MAX_W, MAX_H);
        frame.place(sheet, null, false, ctx);
        frame.bar("What's new", releases.isEmpty() ? "" : Integer.toString(releases.size()), null, List.of(), ctx);
        float top = frame.body().y(), bottom = frame.body().bottom();
        float listW = Math.min(LIST_W, Math.round(sheet.width() * 0.3f));
        versions.setBounds(new Rect(sheet.x() + PAD, top, listW, bottom - top), ctx);
        float x = versions.bounds().right() + PAD + 2, width = sheet.right() - PAD - x;
        var next = new ArrayList<Line>();
        if (!releases.isEmpty()) {
            for (String change : releases.get(chosen).lines()) {
                boolean begins = true;
                for (String row : DialogueView.wrap(change, width - 20, ctx.measurer())) {
                    next.add(new Line(row, begins));
                    begins = false;
                }
            }
        }
        lines = List.copyOf(next);
        notes.setCount(lines.size());
        notes.setBounds(new Rect(x, top + 26, width, bottom - top - 26), ctx);
    }

    @Override
    public boolean onKey(KeyEvent event) {
        if (event.key() != Key.UP && event.key() != Key.DOWN) return false;
        select(chosen + (event.key() == Key.UP ? -1 : 1));
        return true;
    }

    @Override
    public boolean onPointerDown(PointerEvent event) {
        return sheet.contains(event.x(), event.y());
    }

    @Override
    public void paint(DrawList out, UiContext ctx) {
        Theme theme = ctx.theme();
        frame.paint(out, ctx);
        close.paint(out, ctx);
        Rect box = versions.bounds();
        Surfaces.fill(out, theme, Surfaces.Kind.SUNKEN, box.x() - 1, box.y() - 1, box.width() + 2, box.height() + 2,
                Surfaces.round(theme, 2), theme.color(ThemeTokens.SURFACE_SUNKEN));
        float x = notes.bounds().x(), width = notes.bounds().width();
        if (releases.isEmpty()) {
            text(out, ctx, "No release notes yet", x, box.y() + 6, width, TextStyle.BODY, ThemeTokens.TEXT_MUTED);
            return;
        }
        var release = releases.get(chosen);
        text(out, ctx, release.version().toString(), x, box.y(), width, TextStyle.MEDIUM, ThemeTokens.TEXT);
        String about = DATE.format(release.date()) + " · Minecraft " + String.join(", ", release.minecraft())
                + (release.channel() == ModRelease.Channel.BETA ? " · Beta" : "") + (mine(release) ? " · You have it" : "");
        text(out, ctx, about, x, box.y() + 12, width, TextStyle.CAPTION, ThemeTokens.TEXT_MUTED);
        versions.paint(out, ctx);
        notes.paint(out, ctx);
    }

    private static void text(DrawList out, UiContext ctx, String text, float x, float y, float width, TextStyle style, ColorRef color) {
        out.text(Marks.fit(ctx, text, width, style), x, y, style, ctx.theme().color(color), TextShadow.NONE);
    }

    private final class Version extends Component {
        private final int index;

        Version(int index) {
            this.index = index;
        }

        @Override
        public Role role() {
            return Role.BUTTON;
        }

        @Override
        public String label() {
            return releases.get(index).version().toString();
        }

        @Override
        public Size measure(UiContext ctx, Constraints c) {
            return new Size(c.clampWidth(LIST_W), c.clampHeight(ROW_H));
        }

        @Override
        public boolean onPointerDown(PointerEvent event) {
            select(index);
            return true;
        }

        @Override
        public void paint(DrawList out, UiContext ctx) {
            Rect b = bounds();
            Marks.row(out, ctx.theme(), b, index == chosen, isHovered());
            boolean mine = mine(releases.get(index));
            text(out, ctx, label(), b.x() + 6, b.y() + 4, b.width() - 10, mine ? TextStyle.MEDIUM : TextStyle.BODY,
                    mine ? ThemeTokens.ACCENT_TEXT : index == chosen ? ThemeTokens.TEXT : ThemeTokens.TEXT_SECONDARY);
        }
    }

    private final class Note extends Component {
        private final int index;

        Note(int index) {
            this.index = index;
        }

        @Override
        public String label() {
            return lines.get(index).text();
        }

        @Override
        public Size measure(UiContext ctx, Constraints c) {
            return new Size(c.clampWidth(LIST_W), c.clampHeight(LINE_H));
        }

        @Override
        public void paint(DrawList out, UiContext ctx) {
            if (index >= lines.size()) return;
            Rect b = bounds();
            var line = lines.get(index);
            if (line.begins()) out.fillRect(b.x() + 1, b.y() + 4, 2, 2, 0, ctx.theme().color(ThemeTokens.ACCENT));
            out.text(line.text(), b.x() + 8, b.y() + 1, TextStyle.BODY, ctx.theme().color(ThemeTokens.TEXT_SECONDARY), TextShadow.NONE);
        }
    }
}
