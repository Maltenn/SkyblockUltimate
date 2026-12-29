package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.skyblock.InFight;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Who in the party needs help now (Marc, 2026-12-28: the card shows only then, not the whole time in a party):
 * <ul>
 * <li>{@link Need#OFFLINE}: lost the connection, so the party loses them in five minutes;</li>
 * <li>{@link Need#MISSING}: not on the server of the run you are in;</li>
 * <li>{@link Need#FAR}: was close enough for the loot of this slayer boss and no longer is.</li>
 * </ul>
 * Dead, low on health or a class missing in a dungeon is what {@code dungeons.teammates} shows.
 */
final class PartyNeeds {
    enum Need { OFFLINE, MISSING, FAR, NONE }

    /** Everyone loads into a run at their own pace. */
    static final long LOADING_MILLIS = 10_000;

    private final Map<String, Long> missingSince = new HashMap<>();
    private final Set<String> wasClose = new HashSet<>();
    private String fight = "";

    /** Before each look at the members. */
    void begin(String nowFighting, Set<String> members) {
        if (!nowFighting.equals(fight)) reset();
        fight = nowFighting;
        missingSince.keySet().retainAll(members);
        wasClose.retainAll(members);
    }

    /** Another server or island: nothing seen there counts here. */
    void reset() {
        missingSince.clear();
        wasClose.clear();
    }

    /**
     * @param here on the same server as the player
     * @param mark how close, or {@code null} while distances are not checked
     */
    Need of(String member, boolean offline, boolean here, PartyRange.Mark mark, long now) {
        if (offline) return Need.OFFLINE;
        if (fight.equals(InFight.KUUDRA) || fight.equals(InFight.DUNGEON)) {
            if (here) missingSince.remove(member);
            else if (now - missingSince.computeIfAbsent(member, ignored -> now) >= LOADING_MILLIS) return Need.MISSING;
        } else if (fight.equals(InFight.SLAYER) && mark != null) {
            if (mark == PartyRange.Mark.IN || mark == PartyRange.Mark.EDGE) wasClose.add(member);
            else if (wasClose.contains(member)) return Need.FAR;
        }
        return Need.NONE;
    }
}
