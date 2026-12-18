package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.PetInfo;
import io.github.maltenn.skyblockultimate.api.item.PetLeveling;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

final class PetSeen {
    private record Copy(Rarity tier, int level) {}
    private final Map<String, Copy> copies = new LinkedHashMap<>();

    boolean remember(PetInfo pet) {
        if (!Double.isFinite(pet.exp()) || pet.exp() < 0) return false;
        int level = new PetLeveling(pet.type(), pet.tier()).levelAt(pet.exp()).level();
        Copy old = copies.get(pet.type());
        if (old == null ? copies.size() >= 200 : old.level() >= level) return false;
        copies.put(pet.type(), new Copy(pet.tier(), level));
        return old == null || old.tier() != pet.tier();
    }

    Optional<Rarity> tier(String type) {
        return Optional.ofNullable(copies.get(type)).map(Copy::tier);
    }

    String save() {
        return copies.entrySet().stream().map(e -> e.getKey() + "=" + e.getValue().tier())
                .collect(Collectors.joining(","));
    }

    void load(String label) {
        copies.clear();
        // Only tiers persist. Fresh observations take priority over a previous session.
        for (String pair : label.split(",")) {
            if (copies.size() >= 200) break;
            int split = pair.indexOf('=');
            if (split > 0) Rarity.parse(pair.substring(split + 1)).ifPresent(tier ->
                    copies.put(pair.substring(0, split), new Copy(tier, 0)));
        }
    }
}
