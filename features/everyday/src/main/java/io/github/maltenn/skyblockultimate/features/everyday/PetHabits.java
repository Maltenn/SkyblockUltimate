package io.github.maltenn.skyblockultimate.features.everyday;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/** The pets the player had out in the last rounds of one activity, newest first. */
final class PetHabits {
    static final int KEPT = 10;
    private static final Pattern NAME = Pattern.compile("[\\p{L}0-9.'’ &-]{1,40}");

    private final List<String> pets = new ArrayList<>();

    static PetHabits read(String label) {
        var habits = new PetHabits();
        for (String name : label.split("\n")) {
            if (NAME.matcher(name).matches() && habits.pets.size() < KEPT) habits.pets.add(name);
        }
        return habits;
    }

    String encode() {
        return String.join("\n", pets);
    }

    void add(String pet) {
        if (!NAME.matcher(pet).matches()) return;
        pets.addFirst(pet);
        while (pets.size() > KEPT) pets.removeLast();
    }

    /** Also true for a pet that stayed out after our line: then it is the player's choice. */
    boolean used(String pet) {
        return pets.stream().anyMatch(pet::equalsIgnoreCase);
    }

    /** The usual pet, once it was out in that many of the noted rounds. */
    Optional<String> usual(int rounds) {
        return usual().filter(name -> pets.stream().filter(name::equals).count() >= rounds);
    }

    /** The pet used most there. Of two, the one used last. */
    Optional<String> usual() {
        var counts = new HashMap<String, Integer>();
        for (String name : pets) counts.merge(name, 1, Integer::sum);
        int most = counts.values().stream().mapToInt(Integer::intValue).max().orElse(0);
        return pets.stream().filter(name -> counts.get(name) == most).findFirst();
    }
}
