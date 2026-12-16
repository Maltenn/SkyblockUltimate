package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.skyblock.Election.Snapshot;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Include inactive perks for rules. Newly encountered API perks stay addressable for this session. */
final class PerkFlags {
    private final Map<String, ValuePublisher<Boolean>> publishers = new HashMap<>();
    private final FeatureContext context;

    PerkFlags(FeatureContext context) {
        this.context = context;
        ElectionReadings.BORROWED.values().forEach(names -> names.forEach(this::register));
        List.of("Long Term Investment", "Volume Trading", "Stock Exchange", "Shopping Spree",
                "Sweet Benevolence", "Extra Event", "A Time for Giving", "Chivalrous Carnival",
                "Turbo Minions", "AH Closed", "Quad Taxes", "Double Mobs HP", "Moar Skillz",
                "Perkpocalypse", "Statspocalypse", "Jerrypocalypse", "Bribe", "Darker Auctions")
                .forEach(this::register);
    }

    private String register(String name) {
        String id = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_").replaceAll("^_|_$", "");
        if (id.isEmpty()) {
            return "";
        }
        if (Character.isDigit(id.charAt(0))) {
            id = "perk_" + id;
        }
        publishers.computeIfAbsent(id, key -> context.own(context.service(Values.class)
                .publish(ValueKey.of("mayor.perk." + key + ".active", Boolean.class))));
        return id;
    }

    void update(Snapshot data, String borrowed) {
        Set<String> active = new HashSet<>();
        if (data != null) {
            data.perks().forEach(p -> active.add(register(p.name())));
            data.minister().ifPresent(m -> active.add(register(m.perk().name())));
            data.candidates().forEach(c -> c.perks().forEach(p -> register(p.name())));
            ElectionReadings.BORROWED.getOrDefault(borrowed, List.of()).forEach(p -> active.add(register(p)));
        }
        publishers.forEach((key, value) -> value.set(active.contains(key)));
    }
}
