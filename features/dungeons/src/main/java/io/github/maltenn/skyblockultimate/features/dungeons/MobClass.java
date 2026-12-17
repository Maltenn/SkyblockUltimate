package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.Mob;
import java.util.Arrays;
import java.util.List;

final class MobClass {
    enum Kind { MINIBOSS, STARRED, FEL, DANGER, NONE }

    record Rules(List<String> names, long threshold) {
        Rules(String names, long threshold) {
            this(Arrays.stream(names.split(",")).map(String::strip).filter(s -> !s.isEmpty()).toList(), threshold);
        }
    }

    record Classified(Mob mob, Kind kind) {}

    static Kind classify(Mob mob, Rules rules) {
        if (MobKinds.MINIBOSS.compiled().matcher(mob.name()).matches()) return Kind.MINIBOSS;
        if (MobKinds.FEL.compiled().matcher(mob.name()).matches()) return Kind.FEL;
        for (String line : mob.lines()) {
            if (MobKinds.STARRED.compiled().matcher(line).matches()) return Kind.STARRED;
        }
        if (rules.threshold() > 0 && mob.maxHealth().orElse(0) >= rules.threshold()) return Kind.DANGER;
        return rules.names().stream().anyMatch(mob.name()::equalsIgnoreCase) ? Kind.DANGER : Kind.NONE;
    }

    private MobClass() {}
}
