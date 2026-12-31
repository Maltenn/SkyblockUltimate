package io.github.maltenn.skyblockultimate.features.items;

import java.util.List;
import java.util.Map;

/**
 * How much damage one player survives, from their stats: Health x (1 + Defense / 100). True damage ignores Defense
 * and healing is another question, so neither is in here (docs/research/damage-page.md).
 *
 * <p>Besides {@code health}, {@code defense} and {@code combat} a change can hold {@code ward} (Defense against what the
 * player fights), {@code health_percent} and {@code defense_percent}, {@code bulk} (Defense for each Health),
 * {@code fortress} (Health for each Defense) and {@code less} (percent less damage taken). Below zero they go away
 * again out of numbers that had them.
 *
 * @param ward Defense against what the player fights, which the stats menu does not show
 * @param less how much less the player takes from that already, in percent
 */
record LifeModel(double health, double defense, double ward, double less) implements PlayerGoal {
    /** Nothing makes a player immortal. */
    private static final double MOST_LESS = 90;

    /** @param stats as {@link DamageInput#model} adds them up */
    static LifeModel of(Map<String, Double> stats) {
        return new LifeModel(stats.getOrDefault("health", 0.0), stats.getOrDefault("defense", 0.0),
                stats.getOrDefault("ward", 0.0), stats.getOrDefault("less", 0.0));
    }

    private static double at(Map<String, Double> more, String stat) {
        return more.getOrDefault(stat, 0.0);
    }

    private static double times(double percent) {
        return percent >= 0 ? 1 + percent / 100 : 1 / (1 - percent / 100);
    }

    @Override
    public LifeModel with(Map<String, Double> more) {
        double all = 1 + at(more, "combat") / 100;
        double nextHealth = (health * all + at(more, "health")) * times(at(more, "health_percent"));
        double nextDefense = (defense * all + at(more, "defense")) * times(at(more, "defense_percent"));
        double bulk = at(more, "bulk");
        double fortress = at(more, "fortress");
        double plain = nextDefense;
        // What goes away was worked out from the Health of before.
        nextDefense += bulk * (bulk > 0 ? nextHealth : health);
        nextHealth += fortress * (fortress > 0 ? plain : defense);
        return new LifeModel(Math.max(0, nextHealth), Math.max(0, nextDefense), Math.max(0, ward + at(more, "ward")),
                Math.max(0, less + at(more, "less")));
    }

    double effective() {
        return health * (1 + (defense + ward) / 100) / (1 - Math.min(MOST_LESS, less) / 100);
    }

    @Override
    public double outcome(Map<String, Double> more) {
        return with(more).effective();
    }

    @Override
    public String word() {
        return "effective health";
    }

    @Override
    public List<String> tunes() {
        return List.of("health", "defense");
    }
}
