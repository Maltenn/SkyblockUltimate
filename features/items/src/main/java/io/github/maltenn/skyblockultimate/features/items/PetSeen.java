package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.PetInfo;
import io.github.maltenn.skyblockultimate.api.item.PetLeveling;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

final class PetSeen {
    private record Copy(Rarity tier, int level) {}
    private final Map<String, Copy> copies = new LinkedHashMap<>();
    /** Types seen in more than one rarity: chat does not say which copy leveled. */
    private final Set<String> mixed = new LinkedHashSet<>();

    boolean remember(PetInfo pet) {
        if (!Double.isFinite(pet.exp()) || pet.exp() < 0) return false;
        int level = new PetLeveling(pet.type(), pet.tier()).levelAt(pet.exp()).level();
        Copy old = copies.get(pet.type());
        boolean another = old != null && old.tier() != pet.tier() && mixed.add(pet.type());
        if (old == null ? copies.size() >= 200 : old.level() >= level) return another;
        copies.put(pet.type(), new Copy(pet.tier(), level));
        return old == null || old.tier() != pet.tier();
    }

    /** The rarity, only when every copy seen has the same one. */
    Optional<Rarity> onlyTier(String type) {
        return mixed.contains(type) ? Optional.empty() : tier(type);
    }

    Optional<Rarity> tier(String type) {
        return Optional.ofNullable(copies.get(type)).map(Copy::tier);
    }

    String save() {
        return copies.entrySet().stream().map(e -> e.getKey() + "=" + e.getValue().tier())
                .collect(Collectors.joining(","));
    }

    String saveMixed() {
        return String.join(",", mixed);
    }

    void load(String label, String mixedLabel) {
        copies.clear();
        mixed.clear();
        // Only tiers persist. Fresh observations take priority over a previous session.
        for (String pair : label.split(",")) {
            if (copies.size() >= 200) break;
            int split = pair.indexOf('=');
            if (split > 0) Rarity.parse(pair.substring(split + 1)).ifPresent(tier ->
                    copies.put(pair.substring(0, split), new Copy(tier, 0)));
        }
        for (String type : mixedLabel.split(",")) if (copies.containsKey(type)) mixed.add(type);
    }
}
