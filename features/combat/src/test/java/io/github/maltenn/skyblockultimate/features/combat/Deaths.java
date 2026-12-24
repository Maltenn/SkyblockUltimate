package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.KillCredited;
import io.github.maltenn.skyblockultimate.api.world.MobDied;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;

/** Tells a death as the game does: a mob you hit is credited right after its death. */
final class Deaths {
    private Deaths() {}

    static void post(ReplayHarness game, MobDied death) {
        game.kernel().events().post(death);
        if (death.hitByPlayerRecently()) {
            game.kernel().events().post(new KillCredited(death, KillCredited.Proof.HIT));
        }
    }

    /** A bow or ability kill whose Combat XP shows after the death. */
    static void creditLate(ReplayHarness game, MobDied death) {
        game.kernel().events().post(new KillCredited(death, KillCredited.Proof.COMBAT_XP));
    }
}
