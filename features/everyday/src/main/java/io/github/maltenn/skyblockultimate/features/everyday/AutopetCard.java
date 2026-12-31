package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/** What is certainly wrong with the rules, beside the Autopet page. Empty when nothing is. */
final class AutopetCard {
    private static final int ROWS = 8;

    private AutopetCard() {}

    /**
     * @param usual activity to the pet the player usually has out there
     * @param gone whether the player certainly has no such pet
     */
    static Element of(AutopetRules read, Map<String, String> usual, Predicate<String> gone, Optional<PetSwaps.Fight> fight) {
        List<Element> rows = new ArrayList<>();
        Map<String, List<AutopetRules.Rule>> triggers = new LinkedHashMap<>();
        for (var rule : read.rules()) {
            String name = "#" + rule.number() + (rule.pet().isEmpty() ? "" : " " + rule.pet());
            if (!rule.pet().isEmpty() && gone.test(rule.pet())) {
                rows.add(Ui.row(name, "Not in your Pets", Tone.WARNING));
            } else if (rule.off()) {
                // Switched off on purpose, as far as we know, unless it has the pet the player still uses.
                rows.add(Ui.row(name, "Off", usual.containsValue(rule.pet()) ? Tone.WARNING : Tone.NEUTRAL));
            } else if (rule.never()) {
                rows.add(Ui.row(name, "Exceptions cancel it", Tone.WARNING));
            } else if (rule.known() && !rule.open() && !rule.pet().isEmpty()) {
                triggers.computeIfAbsent(rule.trigger(), ignored -> new ArrayList<>()).add(rule);
            }
        }
        for (var same : triggers.values()) {
            if (same.stream().map(AutopetRules.Rule::pet).distinct().count() < 2) continue;
            rows.add(Ui.row(same.stream().map(rule -> "#" + rule.number()).collect(Collectors.joining(", ")),
                    "Same trigger", Tone.WARNING));
        }
        // A new rule needs room, or one of the rules above to make it from.
        if (read.complete() && (read.used() < read.limit() || !rows.isEmpty())) {
            missing(read, usual, gone).forEach((pet, activities) ->
                    rows.add(Ui.row(String.join(", ", activities) + ": " + pet, "No rule")));
        }
        fight.ifPresent(f -> rows.add(Ui.row(f.pets(), "Undone at once ×" + f.times(), Tone.WARNING)));
        if (rows.isEmpty()) return Element.EMPTY;
        if (rows.size() > ROWS) {
            int more = rows.size() - ROWS + 1;
            rows.subList(ROWS - 1, rows.size()).clear();
            rows.add(Ui.hint("+" + more + " more"));
        }
        return Ui.card(Ui.header("Autopet"), rows);
    }

    /** Usual pets that no rule has. One pet for everything never needs a rule. */
    private static Map<String, List<String>> missing(AutopetRules read, Map<String, String> usual, Predicate<String> gone) {
        Map<String, List<String>> found = new LinkedHashMap<>();
        if (usual.values().stream().distinct().count() < 2) return found;
        usual.forEach((activity, pet) -> {
            if (gone.test(pet) || read.rules().stream().anyMatch(rule -> rule.pet().equalsIgnoreCase(pet))) return;
            found.computeIfAbsent(pet, ignored -> new ArrayList<>())
                    .add(Character.toUpperCase(activity.charAt(0)) + activity.substring(1));
        });
        return found;
    }
}
