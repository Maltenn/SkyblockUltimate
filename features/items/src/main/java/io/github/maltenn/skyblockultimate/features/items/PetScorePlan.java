package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.estimate.Part;
import io.github.maltenn.skyblockultimate.api.item.PetLeveling;
import io.github.maltenn.skyblockultimate.api.item.PetSkills;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/** Minimum spend at or above the reward. An incomplete result contains only the best single action. */
record PetScorePlan(boolean complete, double coins, Duration time, List<Action> actions) {
    record Action(String type, Rarity tier, PetRoute route, int gain) {
        private static final Comparator<Action> ORDER = Comparator.comparingDouble((Action a) -> a.cost() / a.gain)
                .thenComparingDouble(Action::cost).thenComparing(Action::type);

        double cost() { return route.coins().orElseThrow(); }

        String text() {
            String name = Part.name(type);
            String start = Part.name(route.start().name()) + " " + name;
            String what = switch (route.source()) {
                case OWN -> name + " to " + Part.name(tier.name()) + " at Kat";
                case CRAFT -> "Craft " + (route.start() == Rarity.COMMON ? name : start);
                case BUY -> "Buy " + start;
                case NPC -> "Buy " + start + " from NPC";
            };
            if (!route.owned() && route.kat() > 0) what += ", Kat to " + Part.name(tier.name());
            return what + " · " + Format.coins(Math.round(cost())) + " · +" + gain;
        }
    }

    String summary() {
        return "Cheapest way: " + Format.coins(Math.round(coins)) + " · " + actions.size()
                + (actions.size() == 1 ? " pet" : " pets")
                + (time.isZero() ? "" : " · " + KatPlan.duration(time) + " at Kat");
    }

    static PetScorePlan find(PetScore score, int missing, PetRoute.Search search) {
        var kinds = new ArrayList<List<Action>>();
        for (String type : PetSkills.types()) {
            var copy = score.copies().get(type);
            int before = score.best(type);
            var fresh = search.routes(type, Rarity.MYTHIC, Set.of(), null);
            var own = copy != null && copy.eligible() ? search.routes(type, Rarity.MYTHIC, Set.of(), copy) : null;
            var options = new ArrayList<Action>();
            for (int i = 0; i < fresh.size(); i++) {
                var tier = Rarity.values()[i];
                var route = fresh.get(i);
                if (own != null && own.get(i).coins().isPresent()
                        && own.get(i).coins().getAsDouble() <= route.coins().orElse(Double.POSITIVE_INFINITY)) {
                    route = own.get(i);
                }
                if (route.coins().isEmpty()) continue;
                int level = route.owned() ? new PetLeveling(type, tier).levelAt(copy.xp()).level() : 1;
                int gain = PetScore.points(type, tier, level) - before;
                if (gain > 0) options.add(new Action(type, tier, route, gain));
            }
            if (!options.isEmpty()) kinds.add(options);
        }
        return choose(missing, kinds);
    }

    private record Path(double cost, Path previous, Action action) {}

    static PetScorePlan choose(int missing, List<List<Action>> kinds) {
        // Cap overshoots at the goal. Descending order keeps each source in the previous kind's row.
        int limit = Math.min(missing, kinds.size() * 7);
        Path[] best = new Path[limit + 1];
        best[0] = new Path(0, null, null);
        Action first = null;
        for (var options : kinds) {
            for (var option : options) {
                if (first == null || Action.ORDER.compare(option, first) < 0) first = option;
            }
            for (int i = limit - 1; i >= 0; i--) {
                if (best[i] == null) continue;
                for (var option : options) {
                    int next = Math.min(limit, i + option.gain);
                    double cost = best[i].cost + option.cost();
                    if (best[next] == null || cost < best[next].cost) best[next] = new Path(cost, best[i], option);
                }
            }
        }
        if (limit < missing || best[limit] == null) {
            return new PetScorePlan(false, 0, Duration.ZERO, first == null ? List.of() : List.of(first));
        }
        var actions = new ArrayList<Action>();
        Duration time = Duration.ZERO;
        for (Path p = best[limit]; p.action != null; p = p.previous) {
            actions.add(p.action);
            time = time.plus(p.action.route.time());
        }
        actions.sort(Action.ORDER);
        return new PetScorePlan(true, best[limit].cost, time, List.copyOf(actions));
    }
}
