package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.SlotText.*;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import java.util.List;
import java.util.function.Supplier;

/** Own only the current registration, even after repeated menu cache invalidations. */
final class SlotLabelRegistration implements Subscription {
    private final Supplier<Subscription> register;
    private Subscription current;

    SlotLabelRegistration(Supplier<Subscription> register) {
        this.register = register;
        current = register.get();
    }

    void watch(FeatureContext context, Settings settings) {
        for (Setting<?> setting : List.of(STARS, PET_LEVEL, BOOK_LEVEL, MINION_TIER, POTION_LEVEL,
                CAKE_YEAR, RUNE_LEVEL, SACK_FILL, SKILL_LEVEL, COLLECTION_TIER, MASTER_STAR, MASTER_SKULL,
                KUUDRA_KEY, DUNGEON_POTION, RANCHERS_SPEED, RANCHERS_CAP, EVOLVING, PREHISTORIC_EGG,
                LARVA_HOOK, VACUUM_PESTS, SKYBLOCK_LEVEL, BESTIARY_TIER, UPGRADE_TIER, STATS_TUNING,
                GUIDE_MARKS, COMMUNITY_UPGRADES, DUNGEON_LEVELS, CHIP_LEVELS, ESSENCE_PERKS, ESSENCE_AMOUNT,
                AUTOPET_LEVEL, DUNGEON_HEAD, EDITION, BINGO_PLACE, BOOK_NAME, TOOLKIT_MARK, BREWING, TAB_WIDGETS,
                COUNTERS)) {
            context.own(settings.onChange(setting, ignored -> {
                current.close();
                current = register.get();
            }));
        }
    }

    @Override
    public void close() {
        current.close();
    }
}
