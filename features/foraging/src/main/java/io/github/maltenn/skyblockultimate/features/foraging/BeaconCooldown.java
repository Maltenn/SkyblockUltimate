package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

record BeaconCooldown(boolean ready, long seconds) {
    /** Source: SkyHanni ForagingBeaconWarning.kt; OBSERVED */
    static final TextPattern LINE = TextPattern.of("tab.foraging.beacon_cooldown",
            "\\s*Cooldown: *(?:(?<ready>AVAILABLE)|(?=\\d)(?:(?<h>\\d{1,4})h *)?"
                    + "(?:(?<m>\\d{1,2})m *)?(?:(?<s>\\d{1,2})s)?)",
            " Cooldown: AVAILABLE", "Cooldown: AVAILABLE", "Cooldown: 12m 30s", "Cooldown: 1h 2m", "Cooldown: 45s");

    static Optional<BeaconCooldown> read(List<String> lines, Pattern pattern) {
        for (String line : lines) {
            var m = pattern.matcher(line.trim());
            if (!m.matches()) continue;
            long seconds = 0;
            for (String unit : List.of("h", "m", "s")) {
                String digits = m.group(unit);
                seconds = seconds * 60 + (digits == null ? 0 : Long.parseLong(digits));
            }
            return Optional.of(new BeaconCooldown(m.group("ready") != null, seconds));
        }
        return Optional.empty();
    }
}
