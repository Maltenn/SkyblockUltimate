package io.github.maltenn.skyblockultimate.core.world;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.world.ReeledItem;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Dropped coins, known by the skin of their head because the game gives them no item data. */
public final class CoinHeads {
    /** SkyHanni-REPO constants/Skulls.json COINS_1, COINS_2 and COIN_ITEM_STACK_1 to 3 (MIT, coin_heads.LICENSE.txt); OBSERVED */
    private static final Set<String> SKINS = Set.of(
            "16b90f4fa3ec106bfef21f3b75f541a18e4757674f7d58250fa7e74952f087dc",
            "ccbcce22af559ed6ba6038845db38ccbca2e62b77b87a26a06657109ce0efba6",
            "538071721cc5b4cd406ce431a13f86083a8973e1064d2f8897869930ee6e5237",
            "c9b77999fed3a2758bfeaf0793e52283817bea64044bf43ef29433f954bb52f6",
            "7b951fed6a7b2cbc2036916dec7a46c4a56481564d14f945b6ebc03382766d3b");
    private static final SkyblockItem COINS = new SkyblockItem(ReeledItem.COINS, Optional.empty(), "Coins", List.of(), 1,
            Optional.empty(), "", false, Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(),
            Map.of());

    private CoinHeads() {}

    /** @param skin the texture hash of a dropped head */
    public static Optional<SkyblockItem> item(String skin) {
        return SKINS.contains(skin) ? Optional.of(COINS) : Optional.empty();
    }
}
