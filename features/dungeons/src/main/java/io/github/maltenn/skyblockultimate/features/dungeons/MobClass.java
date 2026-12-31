package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextMemo;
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

    private final TextMemo<Kind> names = new TextMemo<>(name -> {
        if (MobKinds.MINIBOSS.compiled().matcher(name).matches()) return Kind.MINIBOSS;
        if (MobKinds.FEL.compiled().matcher(name).matches()) return Kind.FEL;
        return Kind.NONE;
    });
    /** Made for the first line with a star in a read: most rooms have none. */
    private LineMatcher starred;
    private boolean corrected;
    private final TextMemo<Boolean> stars = new TextMemo<>(line -> {
        if (!corrected && line.indexOf('✯') < 0 && line.indexOf('\uE01A') < 0) return false;
        if (starred == null) starred = new LineMatcher(MobKinds.STARRED);
        return starred.matches(line);
    });

    void begin() {
        names.begin(MobKinds.MINIBOSS.compiled(), MobKinds.FEL.compiled());
        stars.begin(MobKinds.STARRED.compiled());
        starred = null;
        corrected = !MobKinds.STARRED.compiled().pattern().equals(MobKinds.STARRED.regex());
    }

    Kind read(Mob mob, Rules rules) {
        Kind kind = names.get(mob.name());
        if (kind != Kind.NONE) return kind;
        for (String line : mob.lines()) {
            if (stars.get(line)) return Kind.STARRED;
        }
        if (rules.threshold() > 0 && mob.maxHealth().orElse(0) >= rules.threshold()) return Kind.DANGER;
        for (String name : rules.names()) {
            if (mob.name().equalsIgnoreCase(name)) return Kind.DANGER;
        }
        return Kind.NONE;
    }

    static Kind classify(Mob mob, Rules rules) {
        return new MobClass().read(mob, rules);
    }
}
