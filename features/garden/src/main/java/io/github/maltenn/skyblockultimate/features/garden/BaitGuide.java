package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

final class BaitGuide {
    record Bait(String id, String material, List<String> pests, boolean confirmed) {}

    private static final List<Bait> BAITS = List.of("DUNG", "HONEY_JAR", "PLANT_MATTER", "CHEESE_FUEL",
            "COMPOST", "JELLY", "MOONDEW").stream().map(id -> {
                String material = SprayTable.materialForId(id).orElseThrow();
                return new Bait(id, material, SprayTable.pestsFor(material), !id.equals("MOONDEW"));
            }).toList();
    private static final Map<String, Bait> BY_ID = BAITS.stream()
            .collect(Collectors.toUnmodifiableMap(Bait::id, Function.identity()));

    private BaitGuide() {}

    static List<Bait> all() {
        return BAITS;
    }

    static Optional<Bait> forId(String skyblockId) {
        return Optional.ofNullable(BY_ID.get(skyblockId));
    }

    static List<Bait> inTrap(List<MenuItem> items) {
        return items.stream().sorted(Comparator.comparingInt(MenuItem::slot))
                .flatMap(item -> item.skyblockId().flatMap(BaitGuide::forId).stream()).distinct().toList();
    }

    static String match(List<Bait> inTrap, Optional<SprayAdvice> target) {
        if (inTrap.isEmpty()) return "none";
        if (target.isEmpty()) return "unknown";
        return inTrap.stream().anyMatch(b -> b.pests().contains(target.get().pest())) ? "ok" : "wrong";
    }

    static String attracts(Bait bait) {
        return "Attracts " + String.join(", ", bait.pests());
    }
}
