package io.github.maltenn.skyblockultimate.features.garden;

import java.util.Optional;

record PestBonus(State state, long fortune, long seconds, String time) {
    enum State { UNKNOWN, INACTIVE, ACTIVE }

    static final PestBonus UNKNOWN = new PestBonus(State.UNKNOWN, 0, 0, "");
    static final PestBonus INACTIVE = new PestBonus(State.INACTIVE, 0, 0, "");

    static PestBonus read(Optional<String> value) {
        var match = VacuumPatterns.BONUS.compiled().matcher(value.orElse(""));
        if (!match.matches()) return UNKNOWN;
        if (match.group("inactive") != null) return INACTIVE;
        String time = match.group("time");
        var seconds = GardenTab.seconds(time);
        if (seconds.isEmpty()) return UNKNOWN;
        try {
            return new PestBonus(State.ACTIVE, Long.parseLong(match.group("fortune")), seconds.getAsLong(), time);
        } catch (NumberFormatException overflow) {
            return UNKNOWN;
        }
    }
}
