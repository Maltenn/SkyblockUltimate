package io.github.maltenn.skyblockultimate.core.pictures;

import io.github.maltenn.skyblockultimate.api.time.ClockFormat;
import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.pictures.PictureEdit.Area;
import io.github.maltenn.skyblockultimate.core.pictures.PictureEdit.Tool;
import io.github.maltenn.skyblockultimate.core.pictures.PictureFolder.Picture;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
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
import io.github.maltenn.skyblockultimate.core.ui.widget.Segmented;
import io.github.maltenn.skyblockultimate.core.ui.widget.SheetFrame;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiContext;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * The player's screenshots ({@code /sbu screenshots}): all of them small, one of them large, and a copy of it
 * cropped or with parts hidden. This page places them and takes the input. The platform draws the pictures into
 * {@link #tiles()} and {@link #large()} and does the file work of {@link Host}.
 */
@SuppressWarnings("this-escape")
public final class PicturesPage extends Component implements CloseButton.Host {
    /** What happens to a file. Each answer comes back through {@link #say}. */
    public interface Host {
        void copy(Picture picture);

        void save(Picture picture, PictureEdit edit);

        void delete(Picture picture);

        void folder();
    }

    /** One picture of the grid and where it goes, frame excluded. */
    public record Tile(Picture picture, Rect rect) {}

    static final float PAD = 8, GAP = 6, TILE_W = 104, CAPTION = 12;

    private final Host host;
    private final DateTimeFormatter date, shortDate;
    private final Button folder = adopt(new Button("Folder", this::folder));
    private final Button all = adopt(new Button("All", this::closePicture));
    private final Button newer = adopt(new Button("Newer", () -> step(-1)));
    private final Button older = adopt(new Button("Older", () -> step(1)));
    private final Button copy = adopt(new Button("Copy", this::copy));
    private final Button edit = adopt(new Button("Edit", this::edit));
    private final Button delete = adopt(new Button("Delete", this::delete));
    private final Segmented tool = adopt(new Segmented("Tool", List.of("CROP", "HIDE"),
            v -> v.equals("CROP") ? "Crop" : "Hide", "CROP", v -> repaint()));
    private final Button undo = adopt(new Button("Undo", this::undo));
    private final Button save = adopt(new Button("Save copy", this::save).primary());
    private final Button cancel = adopt(new Button("Cancel", this::stopEditing));

    private final CloseButton close = adopt(new CloseButton());
    private final SheetFrame frame = new SheetFrame(close);

    private List<Picture> pictures = List.of();
    private boolean loading = true;
    private int chosen;
    private boolean open;
    private PictureEdit editing;
    private double[] dragFrom;
    private Area drag;
    private boolean sure;
    private String message = "";
    private int scroll;
    private int columns = 1;
    private int rowsShown = 1;
    private float tileW, tileH;
    /** Size of the large picture, 0 until it is loaded. */
    private int pictureW, pictureH;
    private Rect sheet = Rect.EMPTY;
    private Rect room = Rect.EMPTY;

    /** @param clock the {@link ClockFormat#STYLE} of the player */
    public PicturesPage(Host host, String clock) {
        this.host = host;
        date = ClockFormat.of("d MMM yyyy, HH:mm", clock).withZone(ZoneId.systemDefault());
        shortDate = ClockFormat.of("d MMM, HH:mm", clock).withZone(ZoneId.systemDefault());
    }

    // ---- what the platform tells ----------------------------------------------------------------

    /** The folder as it is now. The same picture stays chosen while it is still there. */
    public void show(List<Picture> now) {
        Picture before = picture();
        pictures = List.copyOf(now);
        loading = false;
        int at = before == null ? -1 : indexOf(before);
        if (at >= 0) chosen = at;
        else {
            chosen = Math.clamp(chosen, 0, Math.max(0, pictures.size() - 1));
            size(0, 0);
            if (pictures.isEmpty()) open = false;
            editing = null;
            // A press of Delete was about the picture that is gone, never about the one in its place.
            sure = false;
            delete.setText("Delete");
        }
        relayout();
    }

    private int indexOf(Picture picture) {
        for (int i = 0; i < pictures.size(); i++) if (pictures.get(i).file().equals(picture.file())) return i;
        return -1;
    }

    /** Opens this file large, when it is in the list and no other picture is being edited. */
    public boolean open(Path file) {
        if (editing != null) return false;
        for (int i = 0; i < pictures.size(); i++) {
            if (!pictures.get(i).file().equals(file)) continue;
            choose(i);
            open = true;
            relayout();
            return true;
        }
        return false;
    }

    /** How large the picture of {@link #large()} is, or 0, 0 while it is not there. */
    public void size(int width, int height) {
        if (width == pictureW && height == pictureH) return;
        pictureW = width;
        pictureH = height;
        repaint();
    }

    public void say(String text) {
        message = text;
        repaint();
    }

    public String message() {
        return message;
    }

    // ---- what the platform draws ----------------------------------------------------------------

    /** The small pictures in sight; empty while one is large. */
    public List<Tile> tiles() {
        if (open || pictures.isEmpty()) return List.of();
        var tiles = new ArrayList<Tile>();
        for (int i = scroll * columns; i < Math.min(pictures.size(), (scroll + rowsShown) * columns); i++) {
            Rect r = tile(i);
            tiles.add(new Tile(pictures.get(i), new Rect(r.x() + 1, r.y() + 1, r.width() - 2, r.height() - CAPTION - 2)));
        }
        return tiles;
    }

    /** The picture shown large, or null. */
    public Picture large() {
        return open ? picture() : null;
    }

    /** Where the large picture goes at its own shape; empty until its size is known. */
    public Rect largeRect() {
        return pictureW <= 0 || pictureH <= 0 ? Rect.EMPTY : fit(room, pictureW, pictureH);
    }

    static Rect fit(Rect room, double width, double height) {
        double scale = Math.min(room.width() / width, room.height() / height);
        float w = Math.max(1, (float) Math.floor(width * scale)), h = Math.max(1, (float) Math.floor(height * scale));
        return new Rect(Math.round(room.x() + (room.width() - w) / 2), Math.round(room.y() + (room.height() - h) / 2), w, h);
    }

    /** The changes so far while editing, else null. */
    public PictureEdit editing() {
        return editing;
    }

    /** The area under the pointer while it is dragged, else null. */
    public Area drag() {
        return drag;
    }

    public Tool tool() {
        return Tool.valueOf(tool.value());
    }

    // ---- the player -----------------------------------------------------------------------------

    private Picture picture() {
        return pictures.isEmpty() ? null : pictures.get(chosen);
    }

    private void choose(int index) {
        int next = Math.clamp(index, 0, Math.max(0, pictures.size() - 1));
        if (next != chosen) size(0, 0);
        chosen = next;
        sure = false;
        delete.setText("Delete");
        message = "";
        int row = chosen / columns;
        if (row < scroll) scroll = row;
        else if (row >= scroll + rowsShown) scroll = row - rowsShown + 1;
        relayout();
    }

    private void step(int by) {
        choose(chosen + by);
    }

    private void closePicture() {
        open = false;
        editing = null;
        choose(chosen);
    }

    private void folder() {
        host.folder();
    }

    private void copy() {
        say("");
        host.copy(picture());
    }

    private void edit() {
        editing = new PictureEdit();
        choose(chosen);
        say(hint());
    }

    private String hint() {
        return "Drag over the picture. The original stays as it is";
    }

    private void undo() {
        editing.undo();
        relayout();
    }

    private void save() {
        var made = editing;
        stopEditing();
        host.save(picture(), made);
    }

    private void stopEditing() {
        editing = null;
        drag = null;
        choose(chosen);
    }

    private void delete() {
        if (!sure) {
            sure = true;
            delete.setText("Sure?");
            repaint();
            return;
        }
        sure = false;
        delete.setText("Delete");
        host.delete(picture());
    }

    @Override
    public Role role() {
        return Role.GROUP;
    }

    @Override
    public String label() {
        return "Screenshots, " + (loading ? "loading" : pictures.isEmpty() ? "none yet" : name(picture()))
                + (message.isEmpty() ? "" : ", " + message);
    }

    private String name(Picture picture) {
        return date.format(Instant.ofEpochMilli(picture.time()));
    }

    private List<Component> buttons() {
        if (!open) return List.of(folder);
        return editing == null ? List.of(all, newer, older, copy, edit, folder, delete) : List.of(tool, undo, save, cancel);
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
    public List<Component> children() {
        var children = new ArrayList<>(buttons());
        children.add(close);
        return children;
    }

    @Override
    public Size measure(UiContext ctx, Constraints c) {
        return new Size(c.clampWidth(Float.MAX_VALUE), c.clampHeight(Float.MAX_VALUE));
    }

    @Override
    protected void arrange(UiContext ctx) {
        Rect b = bounds();
        sheet = new Rect(b.x() + 8, b.y() + 6, b.width() - 16, b.height() - 12);
        frame.place(sheet, null, true, ctx);
        frame.bar("Screenshots", "", null, List.of(), ctx);
        room = frame.body();
        float width = room.width();
        columns = Math.max(1, (int) ((width + GAP) / (TILE_W + GAP)));
        tileW = (float) Math.floor((width - (columns - 1) * GAP) / columns);
        tileH = Math.round(tileW * 9 / 16) + CAPTION;
        rowsShown = Math.max(1, (int) ((room.height() + GAP) / (tileH + GAP)));
        scroll = Math.clamp(scroll, 0, lastScroll());
        newer.setEnabled(chosen > 0);
        older.setEnabled(chosen < pictures.size() - 1);
        undo.setEnabled(editing != null && editing.changed());
        save.setEnabled(editing != null && editing.changed());
        // What cannot be taken back stands apart on the right.
        if (!open) frame.foot(List.of(folder), null, null, ctx);
        else if (editing == null) frame.foot(List.of(all, newer, older, copy, edit, folder), delete, null, ctx);
        else frame.foot(List.of(tool, undo), cancel, save, ctx);
    }

    private int lastScroll() {
        return Math.max(0, Math.ceilDiv(pictures.size(), columns) - rowsShown);
    }

    private Rect tile(int index) {
        int row = index / columns - scroll, column = index % columns;
        return new Rect(room.x() + column * (tileW + GAP), room.y() + row * (tileH + GAP), tileW, tileH);
    }

    private boolean scrollTo(int row) {
        int next = Math.clamp(row, 0, lastScroll());
        if (next == scroll) return false;
        scroll = next;
        repaint();
        return true;
    }

    @Override
    public boolean onScroll(float x, float y, float amount) {
        if (amount == 0 || editing != null) return false;
        int by = amount > 0 ? -1 : 1;
        if (!open) return scrollTo(scroll + by);
        step(by);
        return true;
    }

    @Override
    public boolean onKey(KeyEvent event) {
        if (pictures.isEmpty()) return false;
        if (editing != null) {
            switch (event.key()) {
                case ESCAPE -> stopEditing();
                case Z -> {
                    if (!event.ctrl()) return false;
                    undo();
                }
                default -> {
                    return false;
                }
            }
            return true;
        }
        switch (event.key()) {
            case LEFT -> step(-1);
            case RIGHT -> step(1);
            case UP, DOWN -> {
                if (open) return false;
                int by = event.key() == Key.UP ? -columns : columns;
                if (chosen + by >= 0 && chosen + by < pictures.size()) step(by);
            }
            case ENTER -> {
                if (open) return false;
                open = true;
                choose(chosen);
            }
            case C -> {
                if (!event.ctrl()) return false;
                copy();
            }
            case ESCAPE -> {
                if (!open) return false;
                closePicture();
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    private double[] at(PointerEvent event) {
        Rect r = largeRect();
        return new double[] {(event.x() - r.x()) / r.width(), (event.y() - r.y()) / r.height()};
    }

    @Override
    public boolean onPointerDown(PointerEvent event) {
        if (open) {
            if (editing != null && event.button() == PointerEvent.LEFT && largeRect().contains(event.x(), event.y())) dragFrom = at(event);
            return sheet.contains(event.x(), event.y());
        }
        for (int i = scroll * columns; i < Math.min(pictures.size(), (scroll + rowsShown) * columns); i++) {
            if (!tile(i).contains(event.x(), event.y())) continue;
            open = true;
            choose(i);
            return true;
        }
        return sheet.contains(event.x(), event.y());
    }

    @Override
    public void onPointerDrag(PointerEvent event) {
        if (dragFrom == null || editing == null) return;
        double[] to = at(event);
        drag = Area.between(dragFrom[0], dragFrom[1], to[0], to[1]);
        repaint();
    }

    @Override
    public void onPointerUp(PointerEvent event) {
        if (drag != null && editing != null && editing.add(tool(), drag)) relayout();
        dragFrom = null;
        drag = null;
        repaint();
    }

    @Override
    public void paint(DrawList out, UiContext ctx) {
        Theme theme = ctx.theme();
        frame.paint(out, ctx);
        String line = !message.isEmpty() ? message : pictures.isEmpty() ? "" : open ? name(picture())
                : pictures.size() + (pictures.size() == 1 ? " picture" : " pictures");
        float x = sheet.x() + 2 * PAD + ctx.measurer().width("Screenshots", TextStyle.TITLE);
        float w = Math.max(0, Math.min(ctx.measurer().width(line, TextStyle.BODY), close.bounds().x() - 4 - x));
        text(out, ctx, line, x, sheet.y() + 9, w + 1, message.isEmpty() ? ThemeTokens.TEXT_MUTED : ThemeTokens.TEXT);
        for (Component button : children()) button.paint(out, ctx);
        if (pictures.isEmpty()) {
            text(out, ctx, loading ? "Loading" : "None yet. Your screenshot key makes one", room.x(), room.y() + 4, room.width(), ThemeTokens.TEXT_MUTED);
            return;
        }
        if (open) {
            if (pictureW == 0) text(out, ctx, "Loading", room.x(), room.y() + 4, room.width(), ThemeTokens.TEXT_MUTED);
            return;
        }
        for (int i = scroll * columns; i < Math.min(pictures.size(), (scroll + rowsShown) * columns); i++) {
            Rect r = tile(i);
            out.fillRect(r.x(), r.y(), r.width(), r.height() - CAPTION, 0, theme.color(ThemeTokens.SURFACE_SUNKEN));
            if (i == chosen) out.strokeRect(r.x(), r.y(), r.width(), r.height() - CAPTION, 1, 0, theme.color(ThemeTokens.FOCUS_RING));
            text(out, ctx, shortDate.format(Instant.ofEpochMilli(pictures.get(i).time())), r.x() + 1, r.bottom() - CAPTION + 2, r.width() - 2,
                    i == chosen ? ThemeTokens.TEXT : ThemeTokens.TEXT_MUTED);
        }
        int rows = Math.ceilDiv(pictures.size(), columns);
        if (rows > rowsShown) {
            float track = room.height(), size = Math.max(12, track * rowsShown / rows);
            out.fillRect(sheet.right() - 5, room.y() + (track - size) * scroll / Math.max(1, lastScroll()), 2, size, 0,
                    theme.color(ThemeTokens.BAR_TRACK) | 0xFF000000);
        }
    }

    private static void text(DrawList out, UiContext ctx, String text, float x, float y, float width, ColorRef color) {
        out.text(Marks.fit(ctx, text, width, TextStyle.BODY), x, y, TextStyle.BODY, ctx.theme().color(color), TextShadow.NONE);
    }
}
