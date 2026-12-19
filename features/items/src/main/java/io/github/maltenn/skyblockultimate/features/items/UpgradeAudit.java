package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * What an item is still missing (roadmap M2, items 1): Recombobulator, reforge, Hot Potato and
 * Fuming Potato Books, The Art of War, dungeon stars and empty unlocked gem slots, as one tooltip
 * line. Only for weapons, armour and accessories, where these upgrades exist.
 */
@RegisterFeature(id = "items.upgrade_audit")
public final class UpgradeAudit implements Feature {
    static final Set<String> WEAPONS = Set.of("SWORD", "LONGSWORD", "BOW");
    static final Set<String> ARMOR = Set.of("HELMET", "CHESTPLATE", "LEGGINGS", "BOOTS");
    static final Set<String> ACCESSORIES = Set.of("ACCESSORY", "HATCESSORY");
    static final int HOT_POTATO = 10;
    static final int FUMING = 15;

    @Override
    public void activate(FeatureContext context) {
        context.own(context.service(Tooltips.class).add(context.featureId(), UpgradeAudit::lines));
    }

    static List<TooltipLine> lines(SkyblockItem item) {
        List<String> missing = missing(item);
        if (missing.isEmpty()) {
            return List.of();
        }
        return List.of(new TooltipLine("Missing: " + String.join(", ", missing), TooltipLine.RED).asDetail());
    }

    static List<String> missing(SkyblockItem item) {
        String base = item.type().startsWith("DUNGEON ") ? item.type().substring("DUNGEON ".length()) : item.type();
        boolean weapon = WEAPONS.contains(base);
        boolean armor = ARMOR.contains(base);
        boolean accessory = ACCESSORIES.contains(base);
        List<String> missing = new ArrayList<>();
        if (!(weapon || armor || accessory) || item.rarity().isEmpty() || item.pet().isPresent()) {
            return missing;
        }
        if (!item.recombobulated()) {
            missing.add("Recombobulator");
        }
        if (item.reforge().isEmpty()) {
            missing.add("Reforge");
        }
        if (weapon || armor) {
            if (item.hotPotatoBooks() < HOT_POTATO) {
                missing.add(plural(HOT_POTATO - item.hotPotatoBooks(), "Hot Potato Book"));
            } else if (item.hotPotatoBooks() < FUMING) {
                missing.add(plural(FUMING - item.hotPotatoBooks(), "Fuming Potato Book"));
            }
        }
        if (weapon && !item.artOfWar()) {
            missing.add("The Art of War");
        }
        if (item.isDungeonItem() && item.stars() < 5) {
            missing.add(plural(5 - item.stars(), "star"));
        }
        long emptyGems = item.unlockedGemSlots().stream().filter(slot -> !item.gems().containsKey(slot)).count();
        if (emptyGems > 0) {
            missing.add(plural((int) emptyGems, "empty gem slot"));
        }
        return missing;
    }

    private static String plural(int count, String what) {
        return count + " " + what + (count == 1 ? "" : "s");
    }
}
