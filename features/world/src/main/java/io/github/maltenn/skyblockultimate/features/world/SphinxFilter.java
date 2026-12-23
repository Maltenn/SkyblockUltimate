package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.SphinxPatterns.*;

import io.github.maltenn.skyblockultimate.api.text.ChatFilter;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.*;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.time.InstantSource;
import java.util.*;

/** Arrival-time view only. Several options can arrive before their facts are dispatched. */
final class SphinxFilter implements ChatFilter.Filter {
    private final SphinxRound round = new SphinxRound();
    private final InstantSource clock;
    private boolean active;

    SphinxFilter(InstantSource clock) {
        this.clock = clock;
    }

    void active(boolean enabled) {
        active = enabled;
        if (!enabled) round.reset();
    }

    private boolean matches(TextPattern key, String line) {
        return key.compiled().matcher(line).matches();
    }

    @Override
    public Decision decide(String line) {
        if (!active) return Decision.KEEP;
        if (matches(HEADER, line)) {
            round.header(clock.millis());
            return Decision.KEEP;
        }
        if (round.phase() == SphinxRound.Phase.IDLE || line.isBlank()) return Decision.KEEP;
        long now = clock.millis();
        if (round.expire(now)) return Decision.KEEP;
        if (matches(RESULT, line)) {
            round.reset();
        } else if (round.phase() == SphinxRound.Phase.HEADER) {
            for (var entry : ENTRIES) {
                if (matches(entry.question(), line)) {
                    round.open(line, entry, now);
                    return Decision.KEEP;
                }
            }
            round.open(line, null, now);
        } else if (round.entry() != null) {
            var option = OPTION.compiled().matcher(line);
            if (option.matches()) {
                boolean correct = matches(round.entry().answer(), line);
                boolean first = round.answer() == null;
                if (round.option(option.group("letter"), option.group("text"), correct, now) && first && correct) {
                    return Decision.insert(List.of(new Insert(line.length(),
                            List.of(new Span(" ✔", 0x55FF55, false)), Optional.empty())));
                }
            }
        }
        return Decision.KEEP;
    }
}
