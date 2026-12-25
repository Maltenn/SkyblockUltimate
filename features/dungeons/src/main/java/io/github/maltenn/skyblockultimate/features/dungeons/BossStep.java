package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.value.ValueKey;

/** What to do now in a boss phase, in one short line and one that says how or why. */
record BossStep(String text, String detail) {
    static final ValueKey<BossStep> KEY = ValueKey.of("dungeons.boss_step", BossStep.class);
}
