package io.github.maltenn.skyblockultimate.core.ui.board;

import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.EditList;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** The scoreboard's lines in the list editor: a switch for each, the order, and lines of the player's own. */
public final class BoardLinesList implements EditList {
    private final Settings settings;
    private final Setting<String> setting;
    private final Setting<String> added;
    private final Supplier<Map<String, String>> seen;

    /**
     * @param added where the player's own lines are saved ({@link BoardExtras})
     * @param seen the words seen this session with what each said last
     */
    public BoardLinesList(Settings settings, Setting<String> setting, Setting<String> added,
            Supplier<Map<String, String>> seen) {
        this.settings = settings;
        this.setting = setting;
        this.added = added;
        this.seen = seen;
    }

    @Override
    public String title() {
        return "Scoreboard lines";
    }

    @Override
    public String hint() {
        return "Lines appear here once the scoreboard has shown them. Add more of your own.";
    }

    /** As the board has them: the location and date lead, and a line without a place of the player's own follows its neighbour. */
    private LinkedHashMap<String, Boolean> all() {
        var parsed = BoardLines.parse(settings.get(setting));
        var saved = parsed.shown();
        var all = new LinkedHashMap<String, Boolean>();
        for (String top : List.of(BoardLines.PLACE, BoardLines.WHEN)) {
            if (saved.containsKey(top) || seen.get().containsKey(top)) all.put(top, saved.getOrDefault(top, true));
        }
        var words = new ArrayList<>(parsed.ordered() ? saved.keySet() : seen.get().keySet());
        words.removeIf(BoardLinesList::fixed);
        int at = 0;
        for (String word : parsed.ordered() ? seen.get().keySet() : saved.keySet()) {
            if (fixed(word)) continue;
            int known = words.indexOf(word);
            if (known < 0) words.add(at++, word);
            else at = known + 1;
        }
        extras().lines().keySet().stream().filter(word -> !words.contains(word)).forEach(words::add);
        words.forEach(word -> all.put(word, saved.getOrDefault(word, true)));
        return all;
    }

    @Override
    public List<Entry> entries() {
        var entries = new ArrayList<Entry>();
        var own = extras().lines();
        all().forEach((word, on) -> {
            var fields = new ArrayList<>(List.of(Field.onOff("show", "Show", on)));
            var text = own.get(word);
            if (text != null) fields.add(new Field("text", "Text", Type.LINE, text.source(), "{skyblock.bank:short}"));
            entries.add(new Entry(word, word, seen.get().getOrDefault(word, text == null ? "" : text.source()), on, fields));
        });
        return entries;
    }

    private BoardExtras extras() {
        return BoardExtras.parse(settings.get(added));
    }

    @Override
    public List<Field> blank() {
        return List.of(new Field("pick", "Line", Type.CHOICE, "Bank", BoardExtras.options()),
                new Field("name", "Name", Type.LINE, "", "Its own name"),
                new Field("text", "Text", Type.LINE, "", "{skyblock.bank:short}"));
    }

    @Override
    public String add(Map<String, String> values) {
        String pick = values.getOrDefault("pick", "");
        String name = values.getOrDefault("name", "").strip();
        String text = values.getOrDefault("text", "");
        var before = extras();
        var next = before.with(name.isEmpty() ? pick : name, text.isBlank() ? BoardExtras.READY.getOrDefault(pick, "") : text);
        if (next.lines().size() == before.lines().size()) throw new IllegalArgumentException("There is a line of that name already");
        settings.set(added, next.save());
        return next.lines().keySet().stream().reduce((first, last) -> last).orElseThrow();
    }

    @Override
    public void set(String id, String field, String value) {
        var all = all();
        if (field.equals("text") && extras().lines().containsKey(id)) {
            settings.set(added, extras().with(id, value).save());
            return;
        }
        if (!all.containsKey(id) || !field.equals("show")) return;
        all.put(id, Boolean.parseBoolean(value));
        var now = BoardLines.parse(settings.get(setting));
        boolean ordered = now.ordered();
        // Without an order of the player's own only what is hidden needs keeping.
        if (!ordered) all.values().removeIf(on -> on);
        settings.set(setting, new BoardLines(all, ordered, now.moved()).save());
    }

    @Override
    public boolean ordered() {
        return true;
    }

    @Override
    public String move(String id, int by) {
        var words = new ArrayList<>(all().keySet());
        int from = words.indexOf(id);
        int to = from + by;
        int top = (int) words.stream().filter(BoardLinesList::fixed).count();
        if (from < top || to < top || to >= words.size()) return id;
        words.add(to, words.remove(from));
        var before = all();
        var after = new LinkedHashMap<String, Boolean>();
        words.forEach(word -> after.put(word, before.get(word)));
        var now = BoardLines.parse(settings.get(setting));
        // An order from before moves were kept has every line in the player's own place.
        var moved = new java.util.HashSet<>(now.ordered() && now.moved().isEmpty() ? now.shown().keySet() : now.moved());
        moved.add(id);
        settings.set(setting, new BoardLines(after, true, moved).save());
        return id;
    }

    private static boolean fixed(String word) {
        return word.equals(BoardLines.PLACE) || word.equals(BoardLines.WHEN);
    }

    @Override
    public boolean removable(String id) {
        return extras().lines().containsKey(id);
    }

    @Override
    public void remove(String id) {
        settings.set(added, extras().without(id).save());
        var now = BoardLines.parse(settings.get(setting));
        if (!now.shown().containsKey(id)) return;
        var shown = new LinkedHashMap<>(now.shown());
        shown.remove(id);
        var moved = new java.util.HashSet<>(now.moved());
        moved.remove(id);
        // Without a line the player moved the server's order counts again, and only what is hidden needs keeping.
        boolean ordered = now.ordered() && (now.moved().isEmpty() || !moved.isEmpty());
        if (!ordered) shown.values().removeIf(on -> on);
        settings.set(setting, new BoardLines(shown, ordered, moved).save());
    }
}
