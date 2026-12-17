package io.github.maltenn.skyblockultimate.features.world;

import java.util.OptionalLong;
import java.util.regex.Pattern;

final class EffigyTime {
    static final String FORMAT = "(?:(\\d{1,4})m\\s*)?([0-5]?\\d)s";
    private static final Pattern TIME = Pattern.compile(FORMAT, Pattern.CASE_INSENSITIVE);

    private EffigyTime() {}

    static OptionalLong parse(String text) {
        if (text == null) return OptionalLong.empty();
        var match = TIME.matcher(text);
        if (!match.matches()) return OptionalLong.empty();
        long minutes = match.group(1) == null ? 0 : Long.parseLong(match.group(1));
        return OptionalLong.of(minutes * 60_000 + Long.parseLong(match.group(2)) * 1000);
    }
}
