package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import java.util.OptionalLong;

final class PackmasterPatterns {
    private static final String ICONS = "[^\\p{L}\\p{N}(]*";

    /**
     * The tag with the countdown under a wolf boss: how long it takes damage, how much it shrugs off and its
     * Bloodfrenzy, each left out while it does not apply. Source: SkyHanni WolfSlayerFeatures.kt; OBSERVED
     */
    static final TextPattern STATE = TextPattern.of("mob.combat.packmaster_state",
            "(?:Vulnerable \\((?<vulnerable>\\d{1,3})s\\) )?(?:Protected \\((?<shield>\\d{1,3})%\\) )?"
                    + "(?:" + ICONS + "(?<frenzy>\\d{1,3})" + ICONS + " )?(?<timer>\\d{1,2}:[0-5]\\d)",
            "Vulnerable (2s) 1 03:18", "Vulnerable (5s) Protected (80%) 03:49", "03:58");
    static final List<TextPattern> ALL = List.of(STATE);

    /** What the tag says now. */
    record State(OptionalLong vulnerable, long shield, long frenzy) {
        static final State NONE = new State(OptionalLong.empty(), 0, 0);
    }

    private PackmasterPatterns() {}

    static State state(List<String> lines) {
        for (String line : lines) {
            var match = STATE.compiled().matcher(line.strip());
            if (!match.matches()) continue;
            String open = match.group("vulnerable");
            return new State(open == null ? OptionalLong.empty() : OptionalLong.of(Long.parseLong(open)),
                    number(match.group("shield")), number(match.group("frenzy")));
        }
        return State.NONE;
    }

    private static long number(String text) {
        return text == null ? 0 : Long.parseLong(text);
    }
}
