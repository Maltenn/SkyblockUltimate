package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class SlayerCleanupPatterns {
    /** Source: Skyblocker EntityRenderDispatcherMixin.java (hideSvenPupNametag); OBSERVED */
    static final TextPattern PUP = TextPattern.of("mob.combat.sven_pup", "Sven Pup", "Sven Pup");
    /** The four that fight beside Packmaster Soul. Source: SkyHanni WolfSlayerFeatures.kt; OBSERVED */
    static final TextPattern CHIEF = TextPattern.of("mob.combat.sven_chief",
            "(?:Warrior|Ranger|Howling|Explosive) Wolf", "Warrior Wolf", "Ranger Wolf", "Howling Wolf", "Explosive Wolf");
    /** The Demonlord's demons, in circled letters. Source: SkyHanni MobFinder.kt; OBSERVED */
    static final TextPattern DEMON = TextPattern.of("mob.combat.demonlord_demon",
            "ⓆⓊⒶⓏⒾⒾ|ⓉⓎⓅⒽⓄⒺⓊⓈ", "ⓆⓊⒶⓏⒾⒾ", "ⓉⓎⓅⒽⓄⒺⓊⓈ");
    static final List<TextPattern> ALL = List.of(PUP, CHIEF, DEMON);

    private SlayerCleanupPatterns() {}
}
