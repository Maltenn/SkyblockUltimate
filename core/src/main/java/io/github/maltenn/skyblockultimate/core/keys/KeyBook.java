package io.github.maltenn.skyblockultimate.core.keys;

import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/** Settings-backed plans. Listeners live for the same client lifetime as the book. */
public final class KeyBook {
    public static final int COUNT = 10;
    public static final Setting<Long> MIN_GAP = Setting.wholeNumber("keybinds.min_gap_ms", 300, 0, 2000);
    public static final Setting<Boolean> FEEDBACK = Setting.toggle("keybinds.feedback", true);
    /** The longest pause between two keys pressed in order. */
    public static final Setting<Long> SEQUENCE_MS = Setting.wholeNumber("keybinds.sequence_ms", 800, 200, 3000);

    private record Entry(KeyPlan plan, List<String> problems) {}

    private final Settings settings;
    private final Map<Integer, Entry> cache = new HashMap<>();
    private Runnable changed = () -> { };

    public KeyBook(Settings settings) {
        this.settings = settings;
        for (int n = 1; n <= COUNT; n++) {
            int key = n;
            settings.onChange(commandSetting(n), ignored -> drop(key));
            settings.onChange(whenSetting(n), ignored -> drop(key));
            settings.onChange(comboSetting(n), ignored -> drop(key));
        }
    }

    private void drop(int n) {
        cache.remove(n);
        changed.run();
    }

    /** Called after a change to any key. */
    public void onChange(Runnable listener) {
        changed = listener;
    }

    /** Key numbers as typed, separated by spaces. */
    public static List<Integer> numbers(String text) {
        List<Integer> numbers = new ArrayList<>();
        for (String word : text.strip().split("\\s+")) {
            // Text and numbers beyond an int get the same answer as a key that does not exist.
            numbers.add(check(word.matches("[0-9]{1,4}") ? Integer.parseInt(word) : 0));
        }
        return numbers;
    }

    static int check(int n) {
        if (n < 1 || n > COUNT) {
            throw new IllegalArgumentException("choose a key from 1 to " + COUNT);
        }
        return n;
    }

    public static Setting<String> commandSetting(int n) {
        return Setting.text("keybinds.key_" + check(n) + ".command", "");
    }

    public static Setting<String> whenSetting(int n) {
        return Setting.text("keybinds.key_" + check(n) + ".when", "");
    }

    /** Extra to the binding in Controls. Never shared, because it belongs to the keyboard. */
    public static Setting<String> comboSetting(int n) {
        return Setting.text("keybinds.key_" + check(n) + ".combo", "");
    }

    public Optional<KeyCombo> combo(int n) {
        String text = settings.get(comboSetting(n));
        try {
            return text.isBlank() ? Optional.empty() : Optional.of(KeyCombo.parse(text));
        } catch (IllegalArgumentException damaged) {
            return Optional.empty();
        }
    }

    /** Null removes it. */
    public void combo(int n, KeyCombo combo) {
        settings.set(comboSetting(n), combo == null ? "" : combo.text());
    }

    /** The combinations that can do something, by key number. */
    public Map<Integer, KeyCombo> combos() {
        Map<Integer, KeyCombo> all = new TreeMap<>();
        for (int n = 1; n <= COUNT; n++) {
            int key = n;
            if (!plan(n).isEmpty()) combo(n).ifPresent(combo -> all.put(key, combo));
        }
        return all;
    }

    /** The key whose combination always comes before this one's, or 0. */
    public int blocker(int n) {
        var mine = combo(n);
        var all = combos();
        if (mine.isEmpty()) return 0;
        for (var other : all.entrySet()) {
            int number = other.getKey();
            boolean same = other.getValue().equals(mine.get());
            if (number != n && other.getValue().blocks(mine.get()) && (!same || number < n)) return number;
        }
        return 0;
    }

    public KeyPlan plan(int n) {
        return cache.computeIfAbsent(check(n), this::load).plan();
    }

    private Entry load(int n) {
        List<String> problems = new ArrayList<>();
        String text = settings.get(whenSetting(n));
        JsonElement when = null;
        if (!text.isEmpty()) {
            try {
                when = JsonParser.parseString(text);
            } catch (JsonParseException e) {
                problems.add("Key " + n + ": damaged conditions");
            }
        }
        return new Entry(KeyShare.decode(n, settings.get(commandSetting(n)), when, problems, null), problems);
    }

    public List<String> problems() {
        List<String> result = new ArrayList<>();
        for (int n = 1; n <= COUNT; n++) {
            result.addAll(cache.computeIfAbsent(n, this::load).problems());
        }
        return result;
    }

    public void put(int n, KeyPlan plan) {
        settings.set(commandSetting(n), plan.otherwise());
        settings.set(whenSetting(n), plan.variants().isEmpty() ? "" : KeyShare.encode(plan).toString());
        drop(n);
    }
}
