package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What one player's hits do, from their stats. Only ratios count: how much more a change brings, never how much damage
 * a mob takes. The formula and its sources: docs/research/damage-page.md.
 *
 * <p>Besides stats a change can hold {@code hit} (more damage of swings and arrows) and {@code any} (that and of
 * abilities), which both add up with the player's other bonuses, {@code extra} and {@code must} (more by themselves)
 * and {@code combat} (percent of the player's Strength, Crit Damage and Intelligence) or {@code strength_percent}.
 *
 * @param stats what the player has of each stat, the weapon included. {@code damage} is the weapon's own
 * @param bonus every "deals more damage" that adds up with the others, in percent
 * @param scaling how much Intelligence does for the ability of the weapon
 * @param weapon what is special about the weapon
 */
record DamageModel(Style style, Map<String, Double> stats, double bonus, double scaling, Trait weapon) implements PlayerGoal {
    enum Style {
        MELEE("Melee"), ARROWS("Arrows"), ABILITY("Abilities");

        final String label;

        Style(String label) {
            this.label = label;
        }
    }

    /**
     * @param fast whether Attack Speed does anything for the weapon
     * @param crit the part of the Crit Chance that counts with it
     */
    record Trait(boolean fast, double crit) {
        static final Trait PLAIN = new Trait(true, 1);

        static Trait of(String id, boolean bow) {
            String plain = id.startsWith("STARRED_") ? id.substring("STARRED_".length()) : id;
            // Attack Speed shortens the pause of a shortbow. An ordinary bow is drawn as slowly as ever.
            boolean fast = !bow || plain.contains("SHORTBOW") || plain.equals("ITEM_SPIRIT_BOW") || plain.equals("MOSQUITO_BOW")
                    || plain.equals("TERMINATOR");
            // "Divides your Crit Chance by 4!"
            return new Trait(fast, plain.equals("TERMINATOR") ? .25 : 1);
        }
    }

    static final double SPEED_CAP = 100;
    static final double FEROCITY_CAP = 500;
    /** From the "Ability Damage Scaling" of the item list, for weapons whose ability does the damage. */
    private static final double USUAL_SCALING = .3;

    DamageModel {
        stats = Map.copyOf(stats);
        scaling = scaling > 0 ? scaling : USUAL_SCALING;
    }

    static Trait trait(SkyblockItem weapon) {
        return Trait.of(weapon.id(), MissingUpgrades.plain(weapon.type()).equals("BOW"));
    }

    double stat(String name) {
        return stats.getOrDefault(name, 0.0);
    }

    private double sum(Map<String, Double> more, String name) {
        double have = stat(name);
        double part = UpgradeWorth.COMBAT_STATS.contains(name) ? have * more.getOrDefault("combat", 0.0) / 100 : 0;
        if (name.equals("strength")) part += have * more.getOrDefault("strength_percent", 0.0) / 100;
        return Math.max(0, have + part + more.getOrDefault(name, 0.0));
    }

    /** Twice as high is twice the damage in the same time. */
    @Override
    public double outcome(Map<String, Double> more) {
        double any = 1 + (bonus + more.getOrDefault("any", 0.0)) / 100;
        double extra = 1 + (more.getOrDefault("extra", 0.0) + more.getOrDefault("must", 0.0)) / 100;
        // What a swing or an arrow sets off by itself does nothing for an ability.
        if (style == Style.ABILITY) {
            return (1 + sum(more, "intelligence") / 100 * scaling) * (1 + sum(more, "ability_damage") / 100) * any;
        }
        double chance = Math.min(100, sum(more, "crit_chance") * weapon.crit()) / 100;
        return (5 + sum(more, "damage")) * (1 + sum(more, "strength") / 100) * (1 + chance * sum(more, "crit_damage") / 100)
                * (any + more.getOrDefault("hit", 0.0) / 100) * extra
                * (1 + (weapon.fast() ? Math.min(SPEED_CAP, sum(more, "attack_speed")) : 0) / 100)
                * (1 + Math.min(FEROCITY_CAP, sum(more, "ferocity")) / 100);
    }

    /** How much more damage the change is with another weapon in the hand, whose stats are in the change already. */
    double gain(Map<String, Double> more, DamageModel other) {
        double now = outcome(Map.of());
        return now <= 0 ? 0 : (other.outcome(more) / now - 1) * 100;
    }

    DamageModel wielding(Trait other) {
        return new DamageModel(style, stats, bonus, scaling, other);
    }

    @Override
    public String word() {
        return UpgradeWorth.DAMAGE;
    }

    @Override
    public List<String> tunes() {
        return DamageInput.ADVISED;
    }

    @Override
    public DamageModel with(Map<String, Double> more) {
        var next = new HashMap<>(stats);
        double added = 0;
        for (var stat : more.entrySet()) {
            if (stat.getKey().equals("any") || stat.getKey().equals("hit") && style != Style.ABILITY) added += stat.getValue();
            else next.merge(stat.getKey(), stat.getValue(), Double::sum);
        }
        return new DamageModel(style, next, bonus + added, scaling, weapon);
    }
}
