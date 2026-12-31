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
    private final Values values;

    PerkFlags(FeatureContext context) {
        this.context = context;
        values = context.service(Values.class);
        ElectionReadings.BORROWED.values().forEach(names -> names.forEach(this::register));
        List.of("Long Term Investment", "Volume Trading", "Stock Exchange", "Shopping Spree",
                "Sweet Benevolence", "Extra Event", "A Time for Giving", "Chivalrous Carnival",
                "Turbo Minions", "AH Closed", "Quad Taxes", "Double Mobs HP", "Moar Skillz",
                "Perkpocalypse", "Statspocalypse", "Jerrypocalypse", "Bribe", "Darker Auctions")
                .forEach(this::register);
    }

    /**
     * Unknown until proven: the election's data can lag behind a new term, and while Jerry is mayor it never lists what
     * he borrowed. The Diana helpers work while this is not known, and rest only when it is known to be off. Nobody without
     * a ritual notices: each waits for a spade, a dug burrow or a mythological creature (DianaUnknownMayorTest).
     */
    private static final String RITUAL = "mythological_ritual";

    private static final Map<String, Perk> KNOWN = new HashMap<>();

    /** A perk's id, empty when its name has no letter or digit, and the value that says whether it is active. */
    private record Perk(String id, ValueKey<Boolean> key) {
        static Perk of(String name) {
            String id = flag(name);
            return new Perk(id, id.isEmpty() ? null : ValueKey.of("mayor.perk." + id + ".active", Boolean.class));
        }
    }

    private static String flag(String name) {
        String id = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_").replaceAll("^_|_$", "");
        if (id.isEmpty()) {
            return "";
        }
        if (Character.isDigit(id.charAt(0))) {
            id = "perk_" + id;
        }
        return id;
    }

    private String register(String name) {
        // The mayors' perks, twice for each warp: their names are worked out once.
        Perk perk = KNOWN.computeIfAbsent(name, Perk::of);
        if (!perk.id.isEmpty()) {
            publishers.computeIfAbsent(perk.id, id -> context.own(values.publish(perk.key)));
        }
        return perk.id;
    }

    void update(Snapshot data, String borrowed) {
        Set<String> active = new HashSet<>();
        if (data != null) {
            data.perks().forEach(p -> active.add(register(p.name())));
            data.minister().ifPresent(m -> active.add(register(m.perk().name())));
            data.candidates().forEach(c -> c.perks().forEach(p -> register(p.name())));
            // Jerry brings Finnegan's other perks, but never the feast (docs/game/guides/mayors.md).
            ElectionReadings.BORROWED.getOrDefault(borrowed, List.of()).stream().filter(p -> !p.equals("Grand Feast"))
                    .forEach(p -> active.add(register(p)));
        }
        boolean known = data != null && (!borrowed.isEmpty() || !data.name().equalsIgnoreCase("Jerry"));
        publishers.forEach((key, value) -> {
            if (!known && key.equals(RITUAL) && !active.contains(key)) value.clear();
            else value.set(active.contains(key));
        });
    }
}
