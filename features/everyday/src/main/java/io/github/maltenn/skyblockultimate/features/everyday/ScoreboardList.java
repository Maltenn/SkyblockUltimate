package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.hud.SidebarLines;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Sidebar;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.text.DisplayMasks;
import io.github.maltenn.skyblockultimate.api.ui.EditList;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** The scoreboard's lines as they are now, and the player's own, for the editor ({@code /sbu scoreboard edit}). */
public final class ScoreboardList implements EditList {
    private static final Map<String, String> NAMES = Map.of("date", "SkyBlock date", "time", "SkyBlock time", "area", "Place",
            "area_detail", "Under the place", "server", "Real date and server", "profile_mode", "Profile type",
            "footer", "Website");
    private final Settings settings;
    private final SkyblockState state;
    private final SidebarLines lines;
    private final DisplayMasks masks;

    public ScoreboardList(Settings settings, SkyblockState state, SidebarLines lines, DisplayMasks masks) {
        this.settings = settings;
        this.state = state;
        this.lines = lines;
        this.masks = masks;
    }

    @Override public String title() { return "Scoreboard lines"; }
    @Override public String hint() { return "Add a line such as Bank: {skyblock.bank:short}"; }
    @Override public boolean ordered() { return true; }
    @Override public boolean removable(String id) { return id.startsWith("#"); }

    private ScoreboardBook book() { return new ScoreboardBook(settings.get(ScoreboardLines.LINES)); }
    private void save(ScoreboardBook book) { settings.set(ScoreboardLines.LINES, book.save()); }

    static String name(String kind) {
        return NAMES.getOrDefault(kind, Character.toUpperCase(kind.charAt(0)) + kind.substring(1).replace('_', ' '));
    }

    @Override public List<Entry> entries() {
        var book = book();
        Sidebar board = state.sidebar();
        var entries = new LinkedHashMap<String, Entry>();
        for (var part : ScoreboardPlan.parts(board, book)) {
            String id = part.id();
            entries.computeIfAbsent(id, _ -> part.lines().isEmpty() ? own(id, book.own.get(id))
                    : line(id, part.lines().stream().map(i -> masked(board.lines().get(i))).collect(Collectors.joining(" / ")),
                            !book.hidden.contains(id)));
        }
        for (String id : book.hidden) entries.computeIfAbsent(id, _ -> line(id, "Not on the scoreboard now", false));
        return List.copyOf(entries.values());
    }

    private static Entry line(String id, String now, boolean shown) {
        return new Entry(id, name(id), now, shown, List.of(Field.onOff("on", "Show", shown)));
    }

    private Entry own(String id, ScoreboardBook.Own own) {
        var filled = ScoreboardPlan.filled(own.text(), lines::fill);
        return new Entry(id, filled.map(text -> text.replaceAll("§.", "")).orElse(own.text()),
                filled.isPresent() ? "Yours" : "Yours, waits for its value", own.on(),
                List.of(new Field("text", "Text", Type.LINE, own.text()), Field.onOff("on", "Show", own.on())));
    }

    private String masked(String line) {
        var out = new StringBuilder(line);
        for (var mask : masks.masks(DisplayMasks.Surface.SIDEBAR, line)) out.replace(mask.start(), mask.end(), mask.with());
        return out.toString();
    }

    @Override public void set(String id, String field, String value) {
        var book = book();
        var own = book.own.get(id);
        if (own != null) {
            book.own.put(id, field.equals("text") ? new ScoreboardBook.Own(text(value), own.on())
                    : new ScoreboardBook.Own(own.text(), value.equals("true")));
        } else if (!id.startsWith("#") && field.equals("on")) {
            if (value.equals("true")) book.hidden.remove(id);
            else book.hidden.add(id);
        }
        save(book);
    }

    /** A line that can be shown, or a reason for the player. */
    private String text(String typed) {
        String text = typed.strip();
        if (text.isEmpty()) throw new IllegalArgumentException("Type the text of the line");
        if (text.length() > ScoreboardBook.TEXT_LIMIT) {
            throw new IllegalArgumentException("At most " + ScoreboardBook.TEXT_LIMIT + " characters");
        }
        if (text.chars().anyMatch(c -> Character.isISOControl(c) || c == '§')) {
            throw new IllegalArgumentException("Use plain text, with &a for a color");
        }
        lines.fill(text);
        return text;
    }

    @Override public void remove(String id) {
        var book = book();
        if (book.own.remove(id) == null) return;
        book.order.remove(id);
        save(book);
    }

    @Override public List<Field> blank() {
        return List.of(new Field("text", "Text", Type.LINE, "", "Bank: {skyblock.bank:short}"));
    }

    @Override public String add(Map<String, String> values) {
        var book = book();
        String id = book.add(text(values.get("text")));
        save(book);
        return id;
    }

    @Override public String move(String id, int by) {
        var shown = entries().stream().map(Entry::id).toList();
        int at = shown.indexOf(id);
        if (at < 0 || at + by < 0 || at + by >= shown.size()) return id;
        String other = shown.get(at + by);
        if (ScoreboardPlan.fixed(id) || ScoreboardPlan.fixed(other)) {
            throw new IllegalArgumentException("Date, place, coins and the website keep their place");
        }
        var book = book();
        var now = new ArrayList<>(ScoreboardPlan.parts(state.sidebar(), book).stream().map(ScoreboardPlan.Part::id)
                .filter(part -> !ScoreboardPlan.fixed(part)).distinct().toList());
        int from = now.indexOf(id);
        int to = now.indexOf(other);
        if (from < 0 || to < 0) throw new IllegalArgumentException("That line is not on the scoreboard now");
        now.set(from, other);
        now.set(to, id);
        book.order(now);
        save(book);
        return id;
    }
}
