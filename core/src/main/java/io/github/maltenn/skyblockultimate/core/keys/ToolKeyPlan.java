package io.github.maltenn.skyblockultimate.core.keys;

import io.github.maltenn.skyblockultimate.core.keys.ToolKeyPresses.Action;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

/**
 * What the keys set in Controls mean, and which of them get in each other's way.
 *
 * @param bound the keys that work: one key, one action
 * @param twice keys set for more than one action. None of them does anything, since one press must stay one action.
 */
public record ToolKeyPlan<K>(Map<K, Action> bound, Map<K, List<Action>> twice) {
    /** Another use of a key in Controls, by the name the player reads there. */
    public record Use<K>(K key, String name) {
    }

    public static <K> ToolKeyPlan<K> of(Map<Action, K> set) {
        Map<K, List<Action>> actions = new LinkedHashMap<>();
        for (Action action : Action.values()) {
            if (set.containsKey(action)) actions.computeIfAbsent(set.get(action), key -> new ArrayList<>()).add(action);
        }
        Map<K, Action> bound = new LinkedHashMap<>();
        Map<K, List<Action>> twice = new LinkedHashMap<>();
        actions.forEach((key, all) -> {
            if (all.size() == 1) bound.put(key, all.getFirst());
            else twice.put(key, List.copyOf(all));
        });
        return new ToolKeyPlan<>(bound, twice);
    }

    /** For example {@code Farming keys: Space is set for jump and break. Such a key does nothing. ...}. */
    public Optional<String> clash(Function<K, String> name) {
        if (twice.isEmpty()) return Optional.empty();
        List<String> parts = new ArrayList<>();
        twice.forEach((key, actions) -> parts.add(name.apply(key) + " is set for "
                + String.join(" and ", actions.stream().map(action -> action.id).toList())));
        return Optional.of("Farming keys: " + String.join(", ", parts) + ". Such a key does nothing. Pick another one in Controls");
    }

    /**
     * What the keys stop doing with a tool in hand, for example {@code With a farming tool in hand: Space breaks (not
     * Jump)}.
     *
     * @param uses every other use of a key, without the game's own key for the same action
     */
    public Optional<String> instead(List<Use<K>> uses, Function<K, String> name) {
        List<String> parts = new ArrayList<>();
        bound.forEach((key, action) -> {
            var names = uses.stream().filter(use -> use.key().equals(key)).map(Use::name).distinct().toList();
            if (!names.isEmpty()) parts.add(name.apply(key) + " " + action.does + " (not " + String.join(", ", names) + ")");
        });
        return parts.isEmpty() ? Optional.empty()
                : Optional.of("With a farming tool in hand: " + String.join(", ", parts));
    }
}
