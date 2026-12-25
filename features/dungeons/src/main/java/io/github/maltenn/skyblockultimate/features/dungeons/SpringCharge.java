package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.SoundHeard;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Optional;

final class SpringCharge {
    static final String PLING = "minecraft:block.note_block.pling";
    static final String LAUNCH = "minecraft:entity.firework_rocket.launch";
    static final String EAT = "minecraft:entity.generic.eat";

    enum Edge { NONE, STEP, LAUNCHED, ABORTED }

    /** Pitch of the first plings, of which only two raise the jump, and of those after them (Odin SpringBoots.kt). */
    private static final float LOW = 0.6984127f;
    private static final float[] HIGHER = {0.82539684f, 0.8888889f, 0.93650794f, 1.0476191f, 1.1746032f, 1.3174603f, 1.7777778f};

    private int steps, low, high;
    private long last;

    int steps() { return steps; }
    /** Steps that raise the jump, or -1 when the plings were not the ones we know. */
    int level() { return low + high == 0 ? -1 : Math.min(low, 2) + high; }

    long deadline(long gap) { return last + gap; }

    Edge expire(long now, long gap) {
        return steps > 0 && now >= deadline(gap) ? abort() : Edge.NONE;
    }

    Edge abort() {
        low = high = 0;
        if (steps == 0) return Edge.NONE;
        steps = 0;
        return Edge.ABORTED;
    }

    // Check expiry before dispatch so a late pling can start a fresh charge.
    Edge hear(SoundHeard sound, Optional<Vec3> feet, boolean worn) {
        if (!worn) return abort();
        if (!sound.relative() && (feet.isEmpty()
                || feet.get().add(0, 1, 0).distanceTo(sound.position()) > 2)) return Edge.NONE;
        return switch (sound.id()) {
            case PLING -> {
                last = sound.atMillis();
                steps++;
                pitch(sound.pitch());
                yield Edge.STEP;
            }
            case EAT -> abort();
            case LAUNCH -> {
                if (steps == 0) yield Edge.NONE;
                steps = low = high = 0;
                yield Edge.LAUNCHED;
            }
            default -> Edge.NONE;
        };
    }

    private void pitch(float pitch) {
        if (Math.abs(pitch - LOW) < .001f) low++;
        for (float known : HIGHER) if (Math.abs(pitch - known) < .001f) high++;
    }
}
