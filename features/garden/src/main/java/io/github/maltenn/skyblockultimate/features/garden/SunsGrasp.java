package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.item.EquipmentSnapshot;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.Values;

/**
 * Sun's Grasp: gloves made for breaking crops with an empty hand, so an empty hand is the right tool with them on.
 * The gloves are known once Stats &amp; Equipment was open. Source of the id and the lore: NotEnoughUpdates-REPO.
 */
final class SunsGrasp {
    private static final String ID = "SUNS_GRASP";

    private SunsGrasp() {}

    static boolean active(Values values) {
        return values.get(SkyblockValues.HELD_ITEM).isEmpty()
                && values.get(EquipmentSnapshot.KEY).filter(worn -> ID.equals(worn.ids().get("gloves"))).isPresent();
    }
}
