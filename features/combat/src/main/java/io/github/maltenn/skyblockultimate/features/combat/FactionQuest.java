package io.github.maltenn.skyblockultimate.features.combat;

import java.util.Locale;
import java.util.Set;

record FactionQuest(Category category, String name, int amount, int progress, State state) {
    enum Category { Fetch, Fishing, Miniboss, Rescue, Dojo, Kuudra }
    enum State { TODO, READY, CLAIMED }

    static final Set<String> TESTS = io.github.maltenn.skyblockultimate.api.skyblock.DojoPatterns.TESTS;
    private static final Set<String> FISH = Set.of("Blobfish", "Flyfish", "Golden Fish", "Gusher", "Karate Fish",
            "Lavahorse", "Mana Ray", "Moldfin", "Skeleton Fish", "Slugfish", "Soul Fish", "Steaming-Hot Flounder",
            "Sulphur Skitter", "Vanille", "Volcanic Stonefish", "Obfuscated 1", "Obfuscated 2", "Obfuscated 3");

    FactionQuest {
        if (amount < 1 || name.isBlank()) throw new IllegalArgumentException();
        progress = Math.clamp(progress, 0, amount);
    }

    static Category classify(String name, boolean quantity) {
        if (CrimsonBoss.byName(name).isPresent()) return Category.Miniboss;
        if (FactionQuestPatterns.KUUDRA.compiled().matcher(name).matches()) return Category.Kuudra;
        if (name.equals("Rescue Mission")) return Category.Rescue;
        if (name.contains(" Rank ")) return Category.Dojo;
        if (FISH.contains(name)) return Category.Fishing;
        return quantity ? Category.Fetch : null;
    }

    KeyTier tier() {
        var match = FactionQuestPatterns.KUUDRA.compiled().matcher(name);
        return match.matches() ? KeyTier.valueOf(match.group("tier").toUpperCase(Locale.ROOT)) : null;
    }

    String requirement() {
        return switch (category) {
            case Kuudra -> tier().label + " tier";
            case Dojo -> name.replace(" Rank ", " rank ");
            default -> name;
        };
    }

    boolean open(Category wanted) {
        return category == wanted && state == State.TODO;
    }

    FactionQuest with(State next) {
        return new FactionQuest(category, name, amount, progress, next);
    }

    FactionQuest advance(long count, int target) {
        if (state != State.TODO) return this;
        return new FactionQuest(category, name, target, Math.clamp(count, 0, target),
                count >= target ? State.READY : State.TODO);
    }
}
