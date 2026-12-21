package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class ScathaPatterns {
    /** Source: SkyHanni RareDropMessages.kt (raredrop.pet.droppedmessage); OBSERVED */
    static final TextPattern PET_DROP = TextPattern.anchored("chat.mining.pet_drop", "PET DROP!",
            "(?:\\p{Co} *)?PET DROP! +(?<pet>[A-Za-z][A-Za-z' -]*?)"
            + "(?: +[\\[(]\\+(?:(?<mf>\\d[\\d,]{0,17})%? *(?:[✯\\p{Co}] *)?Magic Find"
            + "|\\d[\\d,]{0,17}(?:\\.\\d+)? *[☘\\p{Co}]?)[\\])])?",
            "PET DROP! Baby Yeti (+168% ✯ Magic Find)", "PET DROP! Baby Yeti (+168 ✯ Magic Find)",
            "PET DROP! Scatha (+124✯ Magic Find)",
            "PET DROP! Slug (+1300☘)", "PET DROP! Rat", "PET DROP! Scatha (+124% ✯ Magic Find)",
            "PET DROP! Scatha", "PET DROP! Scatha (+124\uE01A Magic Find)");

    /** Source: no reference for the name tag (SkyHanni MobDetection.kt lists Worm and Scatha as unsupported,
     * SkyOcean Scathas.kt tells them apart by head texture); UNVERIFIED. The mob names are from Skysoft
     * mobs.json and bestiary.json (WORM_MONSTER is now "Stoneworm", bestiary "stoneworm" with Scatha) and
     * SkyOcean SpawnedWorm.kt; the older "Worm" name is kept. */
    static final TextPattern WORM = TextPattern.of("mob.mining.worm",
            "(?:\\[Lv(?<level>\\d{1,3})\\] +)?(?<kind>Stoneworm|Worm(?! +Membrane\\b)|Scatha)(?: +.*)?",
            "[Lv5] Stoneworm 5/5❤", "Stoneworm", "[Lv10] Scatha 10/10❤",
            "[Lv5] Worm 5,000/5,000❤", "[Lv10] Scatha 10,000/10,000❤", "Worm", "Scatha");

    static final List<TextPattern> ALL = List.of(PET_DROP, WORM);
}
