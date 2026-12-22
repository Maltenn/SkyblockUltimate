package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.SoundHeard;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Optional;

final class SpringCharge {
    static final String PLING = "minecraft:block.note_block.pling";
    static final String LAUNCH = "minecraft:entity.firework_rocket.launch";
    static final String EAT = "minecraft:entity.generic.eat";

    enum Edge { NONE, STEP, LAUNCHED, ABORTED }

    private int steps;
    private long last;

    int steps() { return steps; }
    long deadline(long gap) { return last + gap; }

    Edge expire(long now, long gap) {
        return steps > 0 && now >= deadline(gap) ? abort() : Edge.NONE;
    }

    Edge abort() {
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
                yield Edge.STEP;
            }
            case EAT -> abort();
            case LAUNCH -> {
                if (steps == 0) yield Edge.NONE;
                steps = 0;
                yield Edge.LAUNCHED;
            }
            default -> Edge.NONE;
        };
    }
}
