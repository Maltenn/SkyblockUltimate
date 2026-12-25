package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import java.util.List;
import java.util.regex.Matcher;

/** What the Tier V Wolf boss, Packmaster Soul, shows above itself: its Bloodfrenzy and its state. */
final class WolfFight {
    /**
     * The line with the boss's time: its state, then the Bloodfrenzy stacks, then the time.
     * Source: SkyHanni WolfSlayerFeatures.kt (timerStandPattern); OBSERVED
     */
    static final TextPattern STAND = TextPattern.of("mob.combat.packmaster_stand",
            "(?:Vulnerable \\((?<vulnerable>[0-9]{1,2})s\\) )?(?:Protected \\((?<protected>[0-9]{1,3})%\\) )?"
                    + "(?:(?<stacks>[0-9]{1,3}) )?[0-9]{1,2}:[0-5][0-9]",
            "Vulnerable (2s) 1 03:18", "Vulnerable (5s) Protected (80%) 03:49", "03:58");
    /** The four wolves it can hide in. Source: SkyHanni WolfSlayerFeatures.kt (minionNamePattern); OBSERVED */
    static final TextPattern CHIEF = TextPattern.of("mob.combat.packmaster_chief",
            ".*\\b(?:Warrior|Ranger|Howling|Explosive) Wolf\\b.*", "☠ Warrior Wolf", "☠ Ranger Wolf",
            "☠ Howling Wolf", "☠ Explosive Wolf");
    static final String NAME = "Packmaster Soul";

    /** @param state what it is now, such as {@code Vulnerable 2s}, empty for nothing special */
    record State(long stacks, String state) {
        static final State NONE = new State(0, "");
    }

    private WolfFight() {}

    static State read(List<String> lines) {
        for (String line : lines) {
            Matcher match = STAND.compiled().matcher(line.strip());
            if (!match.matches()) continue;
            String open = match.group("vulnerable");
            String shield = match.group("protected");
            String stacks = match.group("stacks");
            String state = open != null ? "Vulnerable " + open + "s" : "";
            if (shield != null) state += (state.isEmpty() ? "" : " · ") + "Protected " + shield + "%";
            return new State(stacks == null ? 0 : Long.parseLong(stacks), state);
        }
        return State.NONE;
    }

    /** The boss's own tags float over one of its wolves, so it hides in that one. */
    static boolean possessing(Mob boss) {
        if (boss.box().isEmpty()) return false;
        boolean soul = false;
        boolean chief = false;
        for (String line : boss.lines()) {
            soul |= line.contains(NAME);
            chief |= CHIEF.compiled().matcher(line).matches();
        }
        return soul && chief;
    }
}
