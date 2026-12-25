package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.HashSet;
import java.util.Locale;
import java.util.OptionalLong;
import java.util.Set;

/** Who carries one of Maxor's crystals, and how often he was in the laser. Once unsure whether yours is placed, it is silent. */
final class CrystalCarry {
    /** Whoever runs straight to the pad needs no reminder. After the second time it is not placed any more, but missed. */
    static final long REMIND = 4_000, GIVE_UP = 25_000, AGAIN = 12_000;

    private final Set<String> carriers = new HashSet<>();
    private long since = -1, stunned = -1;
    private int stuns;
    private boolean slot;

    void picked(String player, boolean self, long now) {
        carriers.add(player.toLowerCase(Locale.ROOT));
        if (!self) return;
        since = now;
        slot = false;
    }

    /** @return how long you carried yours, when this line proves that it is placed */
    OptionalLong active(int done, int total, long now) {
        // With two on the way, the first line does not say whose it was.
        var placed = carriers.size() == 1 || done >= total ? placed(now) : OptionalLong.empty();
        if (done >= total) carriers.clear();
        since = -1;
        return placed;
    }

    boolean carrying() { return since >= 0; }

    /** @param carried whether the crystal lies in your hotbar */
    OptionalLong hotbar(boolean carried, long now) {
        if (since < 0) return OptionalLong.empty();
        if (carried) slot = true;
        return slot && !carried ? placed(now) : OptionalLong.empty();
    }

    private OptionalLong placed(long now) {
        long from = since;
        since = -1;
        return from < 0 ? OptionalLong.empty() : OptionalLong.of(now - from);
    }

    void stunned(long now) {
        carriers.clear();
        since = -1;
        stunned = now;
        stuns++;
    }

    void reset() {
        carriers.clear();
        since = stunned = -1;
        stuns = 0;
    }

    /** @param job what the class does in this phase; the crystals come twice */
    String line(DungeonClass cls, String job, long now) {
        if (since >= 0 && now - since >= REMIND && now - since < GIVE_UP) return "Place your crystal";
        if (cls != DungeonClass.ARCHER && cls != DungeonClass.BERSERK || stuns == 0) return job;
        if (stuns > 1) return "";
        return since < 0 && now - stunned < AGAIN ? (cls == DungeonClass.ARCHER ? "Left" : "Right") + " crystal again" : job;
    }
}
