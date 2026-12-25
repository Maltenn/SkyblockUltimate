package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.HudParts;
import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import java.util.List;

/**
 * Move the game's HUD (issue #1452): offers the hotbar, the experience bar, health and mana, the action bar,
 * the held item's name and the scoreboard in the HUD editor. On by default, which changes nothing: every part
 * starts switched off there and is drawn where the game draws it until the player switches it on and drags it.
 * Places, sizes and the island they are for are rows of the HUD layout, so this feature keeps no state of its own
 * and a warp has nothing to forget.
 */
@RegisterFeature(id = "everyday.vanilla_hud")
public final class VanillaHud implements Feature {
    /** The parts a player can move, in the order the editor lists them. */
    public static final List<VanillaElement> PARTS = List.of(VanillaElement.HOTBAR, VanillaElement.EXPERIENCE_BAR,
            VanillaElement.HEALTH_AND_FOOD, VanillaElement.ACTION_BAR, VanillaElement.HELD_ITEM_NAME,
            VanillaElement.SIDEBAR);

    @Override
    public void activate(FeatureContext context) {
        HudParts parts = context.service(HudParts.class);
        for (VanillaElement part : PARTS) {
            context.own(parts.movable(part));
        }
    }
}
