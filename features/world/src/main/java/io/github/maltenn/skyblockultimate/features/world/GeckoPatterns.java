package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.api.skyblock.ComboBar.GeckoPatterns.*;

import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class GeckoPatterns {
    private GeckoPatterns() {}

    static final List<TextPattern> ALL = List.of(HEADER, DIVIDER, MODIFIER, MENU, MOB, DAMAGE);

    static int deadline(SkyblockState state, List<String> lines) {
        var pattern = state.compiled(DAMAGE);
        for (String line : lines) {
            var match = pattern.matcher(line);
            if (match.matches()) {
                String minutes = match.group("minutes"), seconds = match.group("seconds");
                return (minutes == null ? 0 : Integer.parseInt(minutes) * 60)
                        + (seconds == null ? 0 : Integer.parseInt(seconds));
            }
        }
        return -1;
    }
}
