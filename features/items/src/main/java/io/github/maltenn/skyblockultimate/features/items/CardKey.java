package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.List;
import java.util.Optional;

record CardKey(String itemId, String name, List<String> lore) {
    static boolean hidden(String name) {
        return SuperpairsPatterns.HIDDEN.compiled().matcher(name).matches();
    }

    static Optional<CardKey> of(MenuItem item) {
        if (item.name().isBlank() || hidden(item.name())) return Optional.empty();
        return Optional.of(new CardKey(item.itemId(), item.name(), item.lore().stream()
                .filter(line -> !line.isBlank() && !hidden(line)).toList()));
    }

    Card card(int slot, long seq) {
        boolean powerup = lore.stream().anyMatch(SuperpairsPatterns.POWERUP.compiled().asMatchPredicate());
        return new Card(slot, this, label(), itemId, powerup, seq);
    }

    String label() {
        if (name.equals("Enchanted Book")) {
            return lore.stream().filter(SuperpairsPatterns.BOOK.compiled().asMatchPredicate())
                    .findFirst().orElse(name);
        }
        var pet = SuperpairsPatterns.PET.compiled().matcher(name);
        return pet.matches() ? pet.group("pet") : name;
    }
}
