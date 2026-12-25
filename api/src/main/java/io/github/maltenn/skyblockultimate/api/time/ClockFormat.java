package io.github.maltenn.skyblockultimate.api.time;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** One choice between 14:05 and 2:05 PM for every time of day the mod writes. */
@Experimental
public final class ClockFormat {
    /** Kept under the name of the local clock, where players chose it before the rest of the mod followed. */
    public static final Setting<String> STYLE = Setting.choice("everyday.local_time.format", "24h", "24h", "12h");

    /** The mod has a handful of patterns, and cards ask again and again. */
    private static final Map<String, DateTimeFormatter> MADE = new ConcurrentHashMap<>();

    private ClockFormat() {}

    /**
     * @param pattern a {@link DateTimeFormatter} pattern whose time of day is written the 24 hour way: {@code HH:mm},
     *     {@code H:mm} or either with {@code :ss}
     * @param style the value of {@link #STYLE}
     */
    public static DateTimeFormatter of(String pattern, String style) {
        return MADE.computeIfAbsent(style.equals("12h") ? "12 " + pattern : pattern, _ -> DateTimeFormatter.ofPattern(
                style.equals("12h") ? pattern.replaceFirst("HH?:mm(:ss)?", "h:mm$1 a") : pattern, Locale.ENGLISH));
    }

    /** A whole hour from 0 to 23: {@code 17:00} or {@code 5 PM}. */
    public static String hour(int hour, String style) {
        if (!style.equals("12h")) return hour + ":00";
        return (hour % 12 == 0 ? 12 : hour % 12) + (hour < 12 ? " AM" : " PM");
    }
}
