package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.DungeonClass.*;

import java.util.Map;

/**
 * The boss phases with something to say, except those that have a guide of their own (Livid, F7 up to the core, the dragons).
 * Sources, dates and what is unsure: docs/research/dungeon-boss-phases.md. Nothing here was checked in a live run.
 */
enum BossPhase {
    BONZO("Bonzo", 11_250, true),
    BONZO_AGAIN("Bonzo", 4_200, true),
    SCARF_UNDEAD("Undead", 3_500, false),
    SCARF("Scarf", 6_300, true),
    GUARDIANS("Guardians", 15_400, false),
    PROFESSOR("Professor", 10_300, true),
    PROFESSOR_LAST("Professor", 10_500, true),
    THORN("Animals", 15_000, false),
    TERRACOTTAS("", 0, false),
    GIANTS("Giants", 7_800, true),
    SADAN("Sadan", 11_500, true),
    GOLDOR("", 0, true),
    /** He talks and drags everybody first, for as long as nobody says. */
    NECRON_TALKS("", 0, false),
    /** From the line three seconds before he drops, which the tick timers count down. */
    NECRON("", 3_000, true);

    /** Who is awaited in the countdown, empty for none: then the step is there at once. */
    final String who;
    /** From the line that starts the phase until there is something to hit. */
    final long delay;
    /** Worth an ultimate. */
    final boolean burst;

    BossPhase(String who, long delay, boolean burst) {
        this.who = who;
        this.delay = delay;
        this.burst = burst;
    }

    /** What F3 and F4 know beyond the phase. Unknown readings are null. */
    record Facts(Guardians guardians, Bear bear) {}
    record Guardians(Long window, boolean ready, String low, String high, Long known, Long alive, boolean apart) {}
    record Bear(String state, Long rest, boolean bow) {}

    private static final Map<DungeonClass, String> THORN_JOBS = Map.of(HEALER, "You stun Thorn", BERSERK, "Place decoys, kill the bats",
            TANK, "You hold the middle", MAGE, "The bears are yours", ARCHER, "The animals are yours");

    /** @param cls the player's class for its own job, null for none; @param revive how long the first guardian stays down */
    BossStep step(boolean master, DungeonClass cls, long revive, Facts facts) {
        return switch (this) {
            case BONZO -> new BossStep("Kill Bonzo", "He comes back once");
            case BONZO_AGAIN -> new BossStep("Kill Bonzo again", "Pillars stop his balloons");
            case SCARF_UNDEAD -> master ? new BossStep("Kill both Priests first", "They heal the others")
                    : new BossStep("Kill the Priest first", "He heals the others");
            case SCARF -> master ? new BossStep("Kill 4 undead, then Scarf", "Nothing hurts him before that. Priests first")
                    : new BossStep("Priest first, then Scarf", "All four are back, and stronger");
            case GUARDIANS -> guardians(facts.guardians, revive);
            case PROFESSOR -> new BossStep("Kill the Professor", "");
            case PROFESSOR_LAST -> new BossStep("Kill the Professor", "Be quick: the room floods");
            case THORN -> thorn(facts.bear, master && cls != null ? THORN_JOBS.get(cls) : "", cls);
            case TERRACOTTAS -> new BossStep("Kill Terracottas", master && cls == MAGE ? "First Gyrokinetic Wand is yours"
                    : "Each kill ends this 1 s sooner");
            case GIANTS -> new BossStep("Kill the giants", !master ? "" : cls == TANK ? "Use Castle of Stone here"
                    : "They come back with Sadan");
            case SADAN -> new BossStep("Kill Sadan", !master ? "" : cls == MAGE ? "Hold him with the Gyrokinetic Wand"
                    : "The giants are back, too");
            case GOLDOR -> new BossStep("Kill Goldor in the core", "");
            case NECRON_TALKS, NECRON -> cls == MAGE ? new BossStep("Hit Necron first", "You draw him")
                    : new BossStep("Kill Necron", "Keep hitting when he charges in the middle");
        };
    }

    /** What to mind while the boss cannot be hit yet. The hole is only open until Sadan stands. */
    String waiting(DungeonClass cls) {
        return this != SADAN ? "" : cls == TANK ? "Whoever falls in the hole kills you too" : "Keep away from the hole";
    }

    private static BossStep guardians(Guardians g, long revive) {
        if (g.known != null && g.known == 4 && g.alive != null && g.alive == 0) return null;
        if (g.window != null) return new BossStep("Finish the others · " + (g.window + 9) / 10 + "s", "Then the first one is back");
        if (g.ready) return new BossStep("Kill all 4 now", "");
        if (g.apart && g.low != null && g.high != null) {
            return new BossStep("Hit " + GuardianKind.of(g.high).display, GuardianKind.of(g.low).display + " is low, leave it");
        }
        return new BossStep("Lower all 4 guardians", "They must fall within " + revive + " s");
    }

    private static BossStep thorn(Bear bear, String job, DungeonClass cls) {
        if (bear.bow) return new BossStep("Shoot Thorn", "One shot per bow");
        if (bear.state.equals("up")) return new BossStep("Kill the Spirit Bear", job.isEmpty() || cls == TANK || cls == ARCHER ? "Then take its bow" : job);
        if (bear.state.equals("spawning")) return new BossStep("Spirit Bear is coming", job);
        return new BossStep("Kill animals" + (bear.rest == null ? "" : " · " + bear.rest + " left"),
                job.isEmpty() ? "Then the Spirit Bear comes" : job);
    }
}
