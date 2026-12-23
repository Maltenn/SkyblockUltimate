package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.BowPatterns;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.render.CooldownShades;

/** Shortbows shoot at once, so the game's cooldown shade on them only flickers. */
@RegisterFeature(id = "items.shortbow_overlay")
public final class ShortbowOverlay implements Feature {
    @Override
    public void activate(FeatureContext context) {
        context.own(context.service(CooldownShades.class).hide(context.featureId(), ShortbowOverlay::shortbow));
    }

    static boolean shortbow(SkyblockItem item) {
        if (!item.type().equals("BOW") && !item.type().endsWith(" BOW")) return false;
        var instant = BowPatterns.INSTANT.compiled();
        for (String line : item.lore()) {
            if (instant.matcher(line.strip()).matches()) return true;
        }
        return false;
    }
}
