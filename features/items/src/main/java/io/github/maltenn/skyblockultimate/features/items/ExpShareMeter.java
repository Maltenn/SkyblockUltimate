package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.PetInfo;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Shared pet XP: worked out from the skill XP while playing, then held against the exact XP the next look
 * into the menu shows. That comparison corrects everything the formula cannot know, such as pet items.
 */
final class ExpShareMeter {
    private static final Map<String, String> SKILLS = UpgradeTable.resource("pet_skills.tsv").stream()
            .map(line -> line.split("\t"))
            .collect(Collectors.toUnmodifiableMap(row -> row[0], row -> row[1]));
    /** Below this, rounding and the level bar's delay weigh too much to learn from. */
    private static final double ENOUGH = 2_000;
    private static final Set<String> PAYING = Set.of("Combat", "Farming", "Fishing", "Mining", "Foraging",
            "Enchanting", "Alchemy");

    /** @param at when the menu showed it */
    record Look(double exp, long at) {}

    /** @param gained since the look before, 0 when nothing came in */
    record Gain(double gained, long millis) {}

    private final Map<String, Look> looks = new HashMap<>();
    private final Map<String, Double> expected = new HashMap<>();
    /** Worked out under an earlier correction, which it already includes. */
    private final Map<String, Double> settled = new HashMap<>();
    private final Map<String, Gain> gains = new HashMap<>();
    /** Pets that also earned in ways the formula leaves out, or with an input missing. */
    private final Set<String> tainted = new HashSet<>();

    static String key(PetInfo pet) {
        return pet.uuid().map(Object::toString).orElseGet(() -> pet.type() + ";" + pet.tier());
    }

    static Optional<String> skill(String type) {
        return Optional.ofNullable(SKILLS.get(type.toUpperCase(Locale.ROOT).replace(' ', '_')));
    }

    /**
     * What one skill XP is worth to a pet of a skill: a pet of another skill gets a third, or a twelfth of
     * enchanting and alchemy. Fishing counts half more. Mining did until 2026-08-04 (wiki, Pets); SkyHanni and
     * Skysoft still have it.
     */
    static OptionalDouble worth(String pet, String skill) {
        if (!PAYING.contains(skill)) return OptionalDouble.empty();
        boolean own = pet.equals("All") || pet.equals(skill);
        return OptionalDouble.of(switch (skill) {
            case "Fishing" -> own ? 1.5 : 0.5;
            case "Enchanting", "Alchemy" -> own ? 1 : 1.0 / 12;
            default -> own ? 1 : 1.0 / 3;
        });
    }

    /** Shared XP before correction, empty when a part is unknown. */
    static OptionalDouble shared(double skillXp, String skill, String active, String shared, int tenths, double boost) {
        var from = worth(active, skill);
        var to = worth(shared, skill);
        if (from.isEmpty() || to.isEmpty() || !(skillXp > 0)) return OptionalDouble.empty();
        return OptionalDouble.of(skillXp * from.getAsDouble() * boost * tenths / 1000.0 * to.getAsDouble());
    }

    void expect(String key, double xp) {
        expected.merge(key, xp, Double::sum);
    }

    /**
     * The correction changes, as when a mayor's perk starts or ends. What came in so far keeps the old
     * one, and the reading that ends this stretch mixes two rates, so nothing is learned from it.
     */
    void rebase(double old) {
        for (String key : looks.keySet()) {
            Double before = expected.remove(key);
            if (before == null) continue;
            settled.merge(key, before * old, Double::sum);
            tainted.add(key);
        }
    }

    void taint(String key) {
        tainted.add(key);
    }

    Optional<Gain> gain(String key) {
        return Optional.ofNullable(gains.get(key)).filter(g -> g.gained() > 0);
    }

    /** XP now: the last exact reading and what was worked out since. */
    OptionalDouble now(String key, double correction) {
        Look look = looks.get(key);
        return look == null ? OptionalDouble.empty()
                : OptionalDouble.of(look.exp() + settled.getOrDefault(key, 0.0)
                        + expected.getOrDefault(key, 0.0) * correction);
    }

    /** Exact XP from the menu. Returns how much more came in than expected, for each pet that can tell. */
    List<Double> look(List<PetInfo> pets, long now) {
        List<Double> ratios = new ArrayList<>();
        Set<String> present = new HashSet<>();
        for (PetInfo pet : pets) {
            String key = key(pet);
            if (!present.add(key) || !Double.isFinite(pet.exp()) || pet.exp() < 0) continue;
            Look before = looks.put(key, new Look(pet.exp(), now));
            if (before == null) {
                forget(key);
                continue;
            }
            double gained = pet.exp() - before.exp();
            // The menu repaints itself while it is open. A look counts once XP came in.
            if (gained == 0) {
                looks.put(key, before);
                expected.remove(key);
                settled.remove(key);
                continue;
            }
            double hoped = expected.getOrDefault(key, 0.0);
            if (gained > 0 && hoped >= ENOUGH && !tainted.contains(key)) {
                double ratio = gained / hoped;
                if (ratio > 0.1 && ratio < 10) ratios.add(ratio);
            }
            forget(key);
            if (gained > 0) gains.put(key, new Gain(gained, Math.max(0, now - before.at())));
        }
        // A pet taken out earns elsewhere or not at all: it starts over when it comes back.
        looks.keySet().retainAll(present);
        expected.keySet().retainAll(present);
        settled.keySet().retainAll(present);
        gains.keySet().retainAll(present);
        tainted.retainAll(present);
        return ratios;
    }

    private void forget(String key) {
        expected.remove(key);
        settled.remove(key);
        tainted.remove(key);
        gains.remove(key);
    }
}
