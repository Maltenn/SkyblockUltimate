package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.item.InventoryQuery;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.PiggyPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.track.SavedNumbers;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.List;
import java.util.Set;

/**
 * What a death takes from the purse: 10%, as the bank's own menu says ("You lose 10% of the coins in your purse when
 * dying in combat"), less what the player's items save. {@link PiggyPatterns#DAMAGE} keeps the Piggy Bank up to date.
 */
final class DeathCoins {
    private static final double SHARE = 0.1;
    private static final ValueKey<Long> COOKIE = ValueKey.of("cookie.seconds_left", Long.class);
    /** Dying costs nothing here (docs/game/economy-minions.md, Coins and purse). */
    private static final Set<String> FREE = Set.of("dungeon", "kuudras_hollow", "the_rift", "glacite_mineshafts", "safari");
    private static final Set<String> CALM = Set.of("hub", "dungeon_hub", "private_island", "garden");
    private static final List<ValueKey<SkyblockItem>> ARMOR = List.of(SkyblockValues.ARMOR_HELMET,
            SkyblockValues.ARMOR_CHESTPLATE, SkyblockValues.ARMOR_LEGGINGS, SkyblockValues.ARMOR_BOOTS);
    private static final String PIGGY = "PIGGY_BANK";
    private static final String CRACKED = "CRACKED_PIGGY_BANK";
    /** Since patch 0.28; 75% before. */
    private static final double CRACKED_SAVES = 0.95;
    /** A Piggy Bank does nothing for a smaller loss. */
    private static final double PIGGY_FROM = 20_000;
    /** The smallest loss worth a word: a tenth of 20,000 coins. */
    static final long SMALL = 2_000;
    /** Nearly all of a player's coins are in the purse when a death takes this part of everything they own. */
    private static final double NEARLY_ALL = 1 / 12.0;
    private static final String LABEL = "piggy";
    private static final String PAGE = "piggy_page";

    private final Values values;
    private final SkyblockState sky;
    private final InventoryQuery inventory;
    private final Tracker tracker;

    DeathCoins(Values values, SkyblockState sky, InventoryQuery inventory, Tracker tracker) {
        this.values = values;
        this.sky = sky;
        this.inventory = inventory;
        this.tracker = tracker;
    }

    static boolean free(String island) { return FREE.contains(Islands.id(island)); }

    static boolean calm(String island) { return CALM.contains(Islands.id(island)); }

    /**
     * From which loss on a death is worth a word: {@code set}, or less for a player who has few coins and carries nearly
     * all of them.
     *
     * @param owned purse and bank together, negative while the bank is not known: then {@code set} counts
     */
    static long limit(long set, double owned) {
        return owned < 0 || set <= SMALL ? set : Math.clamp((long) (owned * NEARLY_ALL), SMALL, set);
    }

    /** Whether the Cookie Buff runs, or null while the game has not said. */
    Boolean cookie() {
        Long seconds = values.get(COOKIE).orElse(null);
        return seconds == null ? null : seconds > 0;
    }

    /** Coins a death would take now: 0 when protected, and when the Cookie Buff is not known. */
    long loss(long purse) {
        if (purse <= 0 || !Boolean.FALSE.equals(cookie())) return 0;
        double saved = worn();
        if (saved < 1 && purse * SHARE > PIGGY_FROM) saved = Math.max(saved, piggy());
        return saved >= 1 ? 0 : (long) (purse * SHARE * (1 - saved));
    }

    private double worn() {
        // The pet card names the pet; every Phoenix above Epic keeps all coins (Eternal Coins).
        if (values.get(PetPanel.NAME).filter("Phoenix"::equals).isPresent()
                && values.get(PetPanel.RARITY).filter("EPIC"::equalsIgnoreCase).isEmpty()) return 1;
        double saved = 0;
        int emerald = 0;
        for (ValueKey<SkyblockItem> slot : ARMOR) {
            SkyblockItem item = values.get(slot).orElse(null);
            if (item == null) continue;
            // "Bank V: Saves 50% of your coins on death" (recording of 2026-12-17).
            saved += item.enchantments().getOrDefault("ultimate_bank", 0) * 0.1;
            if (item.id().startsWith("EMERALD_ARMOR_")) emerald++;
        }
        return emerald == 4 ? 1 : Math.min(1, saved);
    }

    private double piggy() {
        for (String line : sky.sidebar().lines()) {
            if (BankPatterns.PIGGY.compiled().matcher(line).matches()) return 1;
        }
        double[] best = {tracker.label(LABEL).flatMap(SavedNumbers::decimal).orElse(0.0)};
        if (best[0] < 1) inventory.contains(item -> {
            best[0] = Math.max(best[0], worth(item.id()));
            return best[0] >= 1;
        });
        return best[0];
    }

    private static double worth(String id) {
        return PIGGY.equals(id) ? 1 : CRACKED.equals(id) ? CRACKED_SAVES : 0;
    }

    /** The Accessory Bag is only seen while it is open, one page at a time. */
    void bag(Menu menu) {
        if (menu.items().isEmpty()) return;
        double found = 0;
        for (var item : menu.items()) found = Math.max(found, worth(item.skyblockId().orElse("")));
        if (found > 0) {
            tracker.setLabel(LABEL, Double.toString(found));
            tracker.setLabel(PAGE, menu.title());
        } else if (tracker.label(PAGE).filter(menu.title()::equals).isPresent()) {
            forget();
        }
    }

    void died(TextMatch match) {
        if (match.group("lost") != null) forget();
        else if (tracker.label(LABEL).isPresent()) tracker.setLabel(LABEL, Double.toString(CRACKED_SAVES));
    }

    private void forget() {
        tracker.removeLabel(LABEL);
        tracker.removeLabel(PAGE);
    }
}
