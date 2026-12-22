package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Event;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** Every Time Chamber reading, including repeats. Green is -1 when colours are unavailable. */
@Experimental
public record ComboBar(int multiplier, int filled, int green, int squares) implements Event {
    /** Shared declarations for the domain catalogue and the Time Chamber reader. */
    @Experimental
    public static final class GeckoPatterns {
        private GeckoPatterns() {}

        public static final TextPattern HEADER = TextPattern.of("chat.rift.gecko_modifiers",
                "^ *ACTIVE MODIFIERS!$", " ".repeat(27) + "ACTIVE MODIFIERS!", "ACTIVE MODIFIERS!");
        public static final TextPattern DIVIDER = TextPattern.of("chat.rift.gecko_divider",
                "^▬{30,}$", "▬".repeat(64));
        // UNVERIFIED envelope. Only the modifier names are known.
        public static final TextPattern MODIFIER = TextPattern.of("chat.rift.gecko_modifier",
                ".*?\\b(?<name>Revival|Combo Mani(?:ac|c)|Time Sliced|Buffantics|Collective|Brand New Dance|Culmination)\\b.*",
                "Revival", "Combo Manic", "Combo Maniac", "Time Sliced", "Buffantics", "Collective",
                "Brand New Dance", "Culmination");
        public static final TextPattern MENU = TextPattern.of("menu.rift.gecko_modifiers", "^Modifiers$", "Modifiers");
        public static final TextPattern MOB = TextPattern.of("mob.rift.gecko", ".*Sun Gecko.*",
                "Sun Gecko", "? Sun Gecko", "Sun Gecko?");
        public static final TextPattern DAMAGE = TextPattern.of("sidebar.rift.big_damage",
                "^ *Big damage in: (?=\\d)(?:(?<minutes>\\d{1,2})m ?)?(?:(?<seconds>\\d{1,2})s)?$",
                "Big damage in: 2m 59s", "Big damage in: 59s", "Big damage in: 3m");
    }
}
