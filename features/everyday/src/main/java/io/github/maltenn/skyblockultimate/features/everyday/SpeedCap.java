package io.github.maltenn.skyblockultimate.features.everyday;

import java.util.List;
import java.util.Optional;

final class SpeedCap {
    private static final List<String> YOUNG = List.of("YOUNG_DRAGON_HELMET", "YOUNG_DRAGON_CHESTPLATE",
            "YOUNG_DRAGON_LEGGINGS", "YOUNG_DRAGON_BOOTS");

    private SpeedCap() {}

    static long of(long override, Optional<String> helmet, List<String> armorIds, Optional<String> heldId,
                   String island, String petName, long reading) {
        if (override > 0) return override;
        long cap = 400;
        if ("Snail".equals(petName)) {
            cap = 100;
        } else if ("Black Cat".equals(petName) || helmet.filter("RACING_HELMET"::equals).isPresent()
                || armorIds.containsAll(YOUNG)
                || ("garden".equals(island) && heldId.filter("CACTUS_KNIFE"::equals).isPresent())) {
            cap = 500;
        }
        if (reading <= cap) return cap;
        return reading > Long.MAX_VALUE - 99 ? Long.MAX_VALUE : (reading + 99) / 100 * 100;
    }
}
