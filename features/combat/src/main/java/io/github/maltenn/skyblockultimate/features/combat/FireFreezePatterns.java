package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class FireFreezePatterns {
    /** Source: no reference; UNVERIFIED */
    static final TextPattern FREEZE = TextPattern.of("action.combat.fire_freeze",
            "(?i)\\bfreeze\\b", "Freeze");

    private FireFreezePatterns() {}

    /** Source: SkyHanni MobFinder.kt; OBSERVED */
    static final TextPattern PROFESSOR = TextPattern.anchored("chat.combat.fire_freeze_professor",
            "[BOSS] The Professor:",
            "^\\[BOSS\\] The Professor: Oh\\? You found my Guardians' one weakness\\?$",
            "[BOSS] The Professor: Oh? You found my Guardians' one weakness?");
}
