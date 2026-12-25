package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class BottlePatterns {
    private BottlePatterns() {}

    /** Source: NotEnoughUpdates-REPO items/*_IN_A_BOTTLE.json ("Charge: 0/50,000"; SkyHanni ChargeBottleNotification.kt reads only item ids, Feesh ThunderBottleProgress.kt
     * reads the thunder_charge custom data, which BottleCharge also reads); OBSERVED for that form */
    static final TextPattern CHARGE = TextPattern.of("lore.fishing.bottle_charge",
            "(?:Thunder |Storm |Hurricane )?Charge: *(?<current>\\d[\\d,.]*[kKmM]?) *"
                    + "(?:/ *(?<max>\\d[\\d,.]*[kKmM]?))?(?: *\\((?<percent>\\d{1,3}(?:\\.\\d+)?)%\\))?",
            "Charge: 18,500/50,000", "Charge: 18,500 / 50,000", "Charge: 0/50,000",
            "Thunder Charge: 12.5k/50k", "Charge: 18,500/50,000 (37%)");

    static final List<TextPattern> ALL = List.of(CHARGE);
}
