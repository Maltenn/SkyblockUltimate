package io.github.maltenn.skyblockultimate.core.ui.board;

import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.EditList;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** The scoreboard's lines in the list editor: a switch for each, and the order. */
public final class BoardLinesList implements EditList {
    private final Settings settings;
    private final Setting<String> setting;
    private final Supplier<Map<String, String>> seen;

    /** @param seen the words seen this session with what each said last */
    public BoardLinesList(Settings settings, Setting<String> setting, Supplier<Map<String, String>> seen) {
        this.settings = settings;
        this.setting = setting;
        this.seen = seen;
    }

    @Override
    public String title() {
        return "Scoreboard lines";
    }

    @Override
    public String hint() {
        return "Lines appear here once the scoreboard has shown them.";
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
        words.forEach(word -> all.put(word, saved.getOrDefault(word, true)));
        return all;
    }

    @Override
    public List<Entry> entries() {
        var entries = new ArrayList<Entry>();
        all().forEach((word, on) -> entries.add(new Entry(word, word, seen.get().getOrDefault(word, ""), on,
                List.of(Field.onOff("show", "Show", on)))));
        return entries;
    }

    @Override
    public void set(String id, String field, String value) {
        var all = all();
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
        return false;
    }

    @Override
    public void remove(String id) {}
}
