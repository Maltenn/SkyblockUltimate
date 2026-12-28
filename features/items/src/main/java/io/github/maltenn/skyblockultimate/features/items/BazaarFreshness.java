package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.price.Prices.Refresh;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import java.time.Duration;
import java.time.Instant;

record BazaarFreshness(Long minutes, Long seconds, Display display) {
    record Display(String chip, Tone chipTone, String row, Tone rowTone) {}

    static BazaarFreshness at(Instant updated, Refresh refresh, Instant now) {
        Duration age = updated == null ? null : Duration.between(updated, now);
        Long minutes = age == null ? null : Math.max(0, age.toMinutes());
        String chip = minutes == null ? "" : minutes == 0 ? "Just now" : minutes < 60 ? minutes + "m ago"
                : minutes < 1440 ? minutes / 60 + "h ago" : "Over 1d ago";
        Tone chipTone = age != null && age.compareTo(Duration.ofMinutes(15)) > 0 ? Tone.WARNING : Tone.NEUTRAL;
        Long seconds = null;
        String row = "";
        Tone rowTone = Tone.NEUTRAL;
        if (refresh != null) {
            row = "now";
            if (!refresh.downloading()) {
                // Round up so a fraction of a second left is still waiting.
                seconds = Math.max(0, -Duration.between(refresh.next(), now).getSeconds());
                if (seconds > 0) {
                    row = SkyblockCalendar.countdown(seconds);
                    if (refresh.failed()) {
                        row = "retry in " + row;
                        rowTone = Tone.WARNING;
                    } else {
                        row = "in " + row;
                    }
                }
            }
        }
        return new BazaarFreshness(minutes, seconds, new Display(chip, chipTone, row, rowTone));
    }
}
