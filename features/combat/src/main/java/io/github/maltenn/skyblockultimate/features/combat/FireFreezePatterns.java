package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class FireFreezePatterns {
    private FireFreezePatterns() {}

    // Unverified until recorded on F3/M3.
    static final TextPattern PROFESSOR = TextPattern.anchored("chat.combat.fire_freeze_professor",
            "[BOSS] The Professor:",
            "^\\[BOSS\\] The Professor: Oh\\? You found my Guardians' one weakness\\?$",
            "[BOSS] The Professor: Oh? You found my Guardians' one weakness?");
}
