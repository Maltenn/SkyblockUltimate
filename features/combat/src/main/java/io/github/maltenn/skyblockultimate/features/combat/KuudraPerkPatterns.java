package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.ResourceBundle;

final class KuudraPerkPatterns {
    private KuudraPerkPatterns() {}

    /** Source: Odin RemovePerks.kt; OBSERVED */
    static final TextPattern TITLE = read("menu.combat.kuudra_perks.title");
    /** Source: Odin RemovePerks.kt; OBSERVED */
    static final TextPattern PERK = read("menu.combat.kuudra_perks.perk");

    private static TextPattern read(String key) {
        var data = ResourceBundle.getBundle("skyblockultimate.KuudraPerkPatterns");
        return TextPattern.of(key, data.getString(key), data.getString(key + ".examples").split(","));
    }
}
