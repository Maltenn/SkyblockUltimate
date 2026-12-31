package io.github.maltenn.skyblockultimate.features.items;

import java.util.List;
import java.util.Map;

/** What upgrades are judged by for one player: the damage they do, or how much they survive. */
interface PlayerGoal {
    /** A number to compare: twice as high is twice as good. */
    double outcome(Map<String, Double> more);

    /** The same player after a change of plain stats, to judge the next one on top of it. */
    PlayerGoal with(Map<String, Double> more);

    /** As in "+3% damage". */
    String word();

    /** The stats worth a Tuning Point. */
    List<String> tunes();

    /** How much better the change is, in percent. Below zero for a loss. */
    default double gain(Map<String, Double> more) {
        double now = outcome(Map.of());
        return now <= 0 ? 0 : (outcome(more) / now - 1) * 100;
    }
}
