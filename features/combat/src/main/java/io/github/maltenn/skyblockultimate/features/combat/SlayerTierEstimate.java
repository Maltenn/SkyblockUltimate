package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.SaleFees;
import io.github.maltenn.skyblockultimate.api.skyblock.DropOdds;
import io.github.maltenn.skyblockultimate.api.skyblock.MagicFind;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.combat.SlayerLevels.Tier;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;

/**
 * What a tier would bring on average before the player has bosses of their own to count: the chances of its drops at
 * their Magic Find, sold after fees, less the price of the quest. The RNG meter is left out. Magic Find counts for the
 * tokens too: 178 recorded Revenant V at about 156 gave 123 Revenant Flesh each, 48 without it.
 *
 * @param magicFind the player's general Magic Find, empty while nobody has read it
 */
record SlayerTierEstimate(SlayerLevels line, int level, OptionalDouble magicFind, boolean half, boolean cheaper) {
    private static final double PRICED = 0.7;

    /** Empty while the slayer level is unknown: it decides what drops. */
    static Optional<SlayerTierEstimate> of(SlayerLevels line, Tracker levels, Values values) {
        var level = level(levels, line);
        if (line == SlayerLevels.VAMPIRE || level.isEmpty()) return Optional.empty();
        boolean cheaper = true;
        for (var each : SlayerLevels.CHEAPER) cheaper &= level(levels, each).orElse(0) >= 7;
        var found = values.get(MagicFind.TOTAL);
        return Optional.of(new SlayerTierEstimate(line, level.get(),
                found.isPresent() ? OptionalDouble.of(found.get()) : OptionalDouble.empty(),
                values.get(SlayerLevel.SLASHED).orElse(false), cheaper));
    }

    private static Optional<Integer> level(Tracker levels, SlayerLevels line) {
        return levels.label(line.type).flatMap(SlayerLevelState::parse).map(SlayerLevelState::level);
    }

    /** Empty when the tier is locked, or when too few of its drops have a price to say anything. */
    OptionalDouble profit(Tier tier, Prices prices, SaleFees fees) {
        if (!line.opens(tier.number(), level)) return OptionalDouble.empty();
        // A slayer level adds 1 Magic Find against its own boss, the ninth adds 2.
        double luck = magicFind.orElse(0) + level + (level == 9 ? 1 : 0);
        List<SlayerDrops.Drop> drops = SlayerDrops.from(tier, level);
        double sum = 0;
        int priced = 0;
        for (var drop : drops) {
            var price = prices.worthOf(drop.item());
            if (price.isEmpty()) continue;
            priced++;
            sum += drop.amount(tier.number()) * DropOdds.copies(drop.chance(tier.number()), luck) * fees.after(prices, drop.item(), price.getAsDouble());
        }
        if (priced < drops.size() * PRICED) return OptionalDouble.empty();
        return OptionalDouble.of(sum - tier.cost() * (half ? 0.5 : 1) * (cheaper ? 0.96 : 1));
    }
}
