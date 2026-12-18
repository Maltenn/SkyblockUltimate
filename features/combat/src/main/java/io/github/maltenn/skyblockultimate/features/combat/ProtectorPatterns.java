package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class ProtectorPatterns {
    private ProtectorPatterns() {}

    /** Source: Skyblocker TheEnd.java; OBSERVED */
    static final TextPattern TREMOR = TextPattern.anchored("chat.combat.protector_tremor", "tremor",
            "\\s*You feel a tremor from beneath the earth!\\s*",
            "You feel a tremor from beneath the earth!");

    /** Source: Skyblocker TheEnd.java; OBSERVED */
    static final TextPattern RISING = TextPattern.anchored("chat.combat.protector_rising", "ground begins",
            "\\s*The ground begins to shake as an End Stone Protector rises from below!\\s*",
            "The ground begins to shake as an End Stone Protector rises from below!");

    /** Source: Skyblocker TheEnd.java; OBSERVED */
    static final TextPattern RISEN = TextPattern.anchored("chat.combat.protector_risen", "BEWARE",
            "\\s*BEWARE - An (?:Endstone|End Stone) Protector has risen!\\s*",
            "BEWARE - An Endstone Protector has risen!",
            "BEWARE - An End Stone Protector has risen!");

    /** Source: SkyHanni DragonFeatures.kt (protector chat.end.boss); OBSERVED */
    static final TextPattern DOWN = TextPattern.anchored("chat.combat.protector_down", "ENDSTONE PROTECTOR DOWN!",
            "\\s*ENDSTONE PROTECTOR DOWN!\\s*",
            "ENDSTONE PROTECTOR DOWN!",
            "                    ENDSTONE PROTECTOR DOWN!");

    /** Source: SkyHanni DragonFeatures.kt (chat.end.zealot); OBSERVED */
    static final TextPattern ZEALOTS = TextPattern.anchored("chat.combat.protector_zealots", "Zealots Contributed",
            "\\s*Zealots Contributed: (?<zealots>\\d{1,5})/100\\s*",
            "                       Zealots Contributed: 27/100");

    /** Source: wiki phase words (docs/game/combat-slayers.md); SkyHanni TabWidget.kt reads the widget as any text; UNVERIFIED */
    static final TextPattern PHASE = TextPattern.of("tab.combat.protector_phase",
            "(?:Protector: *)?(?<phase>Resting|Dormant|Agitated|Disturbed)!?",
            "Protector: Resting",
            "Dormant",
            "Protector: Disturbed");

    static final List<TextPattern> ALL = List.of(TREMOR, RISING, RISEN, DOWN, ZEALOTS, PHASE);
}
