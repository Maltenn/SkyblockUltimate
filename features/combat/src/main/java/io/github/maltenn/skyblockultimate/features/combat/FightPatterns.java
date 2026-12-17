package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import java.util.Optional;

final class FightPatterns {
    static final TextPattern TIMER = TextPattern.of("name.combat.slayer_fight_timer",
            "[0-9]{1,2}:[0-5][0-9]", "02:41", "0:09", "10:00");

    private FightPatterns() {}

    static Optional<String> timer(List<String> lines) {
        for (String line : lines) {
            String tag = line.strip();
            if (TIMER.compiled().matcher(tag).matches()) return Optional.of(tag);
        }
        return Optional.empty();
    }
}
