package io.github.maltenn.skyblockultimate.core.setting;

import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import java.util.Locale;

/** What the settings screen says about a setting's value. */
final class SettingText {
    /** A whole number with more steps than this is typed, not dragged. */
    private static final double MOST_STEPS = 1000;
    /** From here on a largest value only means "as much as you like". */
    private static final double ENDLESS = 1e12;

    private SettingText() {
    }

    /** Whether the number has a text field: its range is too long for a slider. */
    static boolean typed(Setting<?> setting) {
        return setting.kind() == Setting.Kind.WHOLE_NUMBER && setting.max() - setting.min() > MOST_STEPS;
    }

    /** "0 to 5,000". */
    static String range(Setting<?> setting) {
        String least = String.format(Locale.ROOT, "%,d", (long) setting.min());
        return setting.max() >= ENDLESS ? least + " or more"
                : least + " to " + String.format(Locale.ROOT, "%,d", (long) setting.max());
    }

    /** What Reset puts a setting back to, as the screen shows it, empty for a text that starts empty. */
    static String standard(Setting<?> setting, Settings settings, SettingsCatalog catalog) {
        Object value = settings.presetValue(setting);
        return switch (setting.kind()) {
            case TOGGLE -> (Boolean) value ? "on" : "off";
            case WHOLE_NUMBER -> String.format(Locale.ROOT, "%,d", (Long) value);
            case NUMBER -> String.format(Locale.ROOT, "%.2f", (Double) value);
            case CHOICE -> catalog.choiceName(setting, (String) value);
            case TEXT -> (String) value;
            case COLOR -> ColorCode.parse((String) value).stream().mapToObj(ColorCode::nameOf).findFirst()
                    .flatMap(name -> name).orElse((String) value);
        };
    }

    /** Whether the setting holds the player's own words or something the mod learned, which a click must not throw away. */
    static boolean ownWords(Setting<?> setting) {
        return setting.kind() == Setting.Kind.TEXT;
    }

    /** Whether the mod keeps this text itself: it is no change the player made. */
    static boolean kept(Setting<?> setting) {
        String id = setting.id().value();
        String leaf = id.substring(id.lastIndexOf('.') + 1);
        return setting.kind() == Setting.Kind.TEXT && (leaf.equals("learned") || leaf.startsWith("recent"));
    }
}
