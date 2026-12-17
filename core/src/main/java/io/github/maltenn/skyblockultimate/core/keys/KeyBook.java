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

/** Settings-backed plans. Listeners live for the same client lifetime as the book. */
public final class KeyBook {
    public static final int COUNT = 10;
    public static final Setting<Long> MIN_GAP = Setting.wholeNumber("keybinds.min_gap_ms", 300, 0, 2000);
    public static final Setting<Boolean> FEEDBACK = Setting.toggle("keybinds.feedback", true);

    private record Entry(KeyPlan plan, List<String> problems) {}

    private final Settings settings;
    private final Map<Integer, Entry> cache = new HashMap<>();

    public KeyBook(Settings settings) {
        this.settings = settings;
        for (int n = 1; n <= COUNT; n++) {
            int key = n;
            settings.onChange(commandSetting(n), ignored -> cache.remove(key));
            settings.onChange(whenSetting(n), ignored -> cache.remove(key));
        }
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
        cache.remove(n);
    }
}
