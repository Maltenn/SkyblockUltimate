package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import java.util.Locale;

/** Immutable schema shared by the settings screen, HUD and rules. */
final class TimerSlot {
    final String letter;
    final String fallback;
    final Setting<String> name;
    final Setting<String> mode;
    final Setting<Long> seconds;
    final Setting<Long> warnSeconds;
    final Setting<Boolean> repeat;
    final Setting<String> best;
    final Setting<String> startOn;
    final Setting<String> stopOn;
    final Setting<String> lapOn;
    final Setting<String> startChat;
    final Setting<String> stopChat;
    final Setting<Boolean> restart;
    final Setting<Boolean> toggle;
    final Setting<Boolean> finish;
    final Setting<Boolean> reset;
    final ValueKey<String> state, display;
    final ValueKey<Long> time, last, recordTime, runs;

    static TimerSlot of(String letter, String defaultMode) {
        return new TimerSlot(letter, defaultMode);
    }

    private TimerSlot(String letter, String defaultMode) {
        this.letter = letter;
        fallback = "Timer " + letter.toUpperCase(Locale.ROOT);
        String prefix = "everyday.timers." + letter + ".";
        // The first timer shows what everyone sets. The card's own clicks and /sbu timer do the rest.
        boolean first = letter.equals("a");
        name = Setting.text(prefix + "name", "").more();
        Setting<String> modes = Setting.choice(prefix + "mode", defaultMode, "stopwatch", "countdown");
        mode = first ? modes.main() : modes.more();
        Setting<Long> length = Setting.wholeNumber(prefix + "seconds", 60, 1, 86400).onlyIf(mode, "countdown");
        seconds = first ? length.main() : length.more();
        warnSeconds = Setting.wholeNumber(prefix + "warn_seconds", 0, 0, 3600).onlyIf(mode, "countdown");
        repeat = Setting.toggle(prefix + "repeat", false).more().onlyIf(mode, "countdown");
        best = Setting.choice(prefix + "best", "fastest", "fastest", "longest", "off").more().onlyIf(mode, "stopwatch");
        startOn = Setting.text(prefix + "start_on", "");
        stopOn = Setting.text(prefix + "stop_on", "");
        lapOn = Setting.text(prefix + "lap_on", "").more();
        startChat = Setting.text(prefix + "start_chat", "");
        stopChat = Setting.text(prefix + "stop_chat", "");
        restart = Setting.toggle(prefix + "restart", false).more();
        toggle = Setting.toggle(prefix + "toggle", false).more();
        finish = Setting.toggle(prefix + "finish", false).more();
        reset = Setting.toggle(prefix + "reset", false).more();
        String key = "timers." + letter + "_";
        state = ValueKey.of(key + "state", String.class);
        display = ValueKey.of(key + "name", String.class);
        time = ValueKey.of(key + "seconds", Long.class);
        last = ValueKey.of(key + "last_tenths", Long.class);
        recordTime = ValueKey.of(key + "best_tenths", Long.class);
        runs = ValueKey.of(key + "runs", Long.class);
    }

    String displayName(Settings settings) {
        String text = settings.get(name).strip();
        return text.isEmpty() ? fallback : text;
    }
}
