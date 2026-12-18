package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.features.items.SupercraftReading.Ingredient;
import io.github.maltenn.skyblockultimate.features.items.SupercraftReading.Reading;
import io.github.maltenn.skyblockultimate.features.items.SupercraftReading.Source;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalLong;

final class SupercraftMath {
    private SupercraftMath() {}

    interface SackLookup {
        OptionalLong amount(Optional<String> id, String name);
    }

    record Detail(Ingredient ingredient, OptionalLong crafts, OptionalLong leftover) {}
    record Plan(OptionalLong maxCrafts, OptionalLong maxItems, boolean estimate, Optional<Ingredient> limit,
                Map<Ingredient, Long> shortForNext, List<Detail> details) {
        long totalShort() {
            return shortForNext.values().stream().reduce(0L, SupercraftMath::add);
        }
    }

    // Missing keys mean unknown. A received inventory snapshot supplies explicit zeros.
    static Plan plan(Reading reading, Map<String, Long> byId, Map<String, Long> byName, SackLookup sacks) {
        var counted = new ArrayList<Ingredient>();
        Ingredient limit = null;
        boolean unknown = false;
        boolean estimate = false;
        long max = Long.MAX_VALUE;
        for (Ingredient input : reading.ingredients()) {
            Ingredient i = input;
            if (i.have().isEmpty()) {
                Long held = i.id().map(byId::get).orElse(byName.get(i.name()));
                var stored = sacks.amount(i.id(), i.name());
                if (held != null || stored.isPresent()) {
                    long total = add(held == null ? 0 : held, stored.orElse(0));
                    i = new Ingredient(i.name(), i.id(), i.perCraft(), OptionalLong.of(total), Source.ESTIMATE, i.gameTimes());
                }
            }
            counted.add(i);
            estimate |= i.source() == Source.ESTIMATE;
            if (i.have().isEmpty()) {
                unknown = true;
            } else {
                long crafts = i.have().getAsLong() / i.perCraft();
                if (limit == null || crafts < max) {
                    limit = i;
                    max = crafts;
                }
            }
        }
        var missing = new LinkedHashMap<Ingredient, Long>();
        var details = new ArrayList<Detail>();
        boolean known = !unknown && limit != null;
        for (Ingredient i : counted) {
            var crafts = i.have().isPresent() ? OptionalLong.of(i.have().getAsLong() / i.perCraft()) : OptionalLong.empty();
            // max * need <= have. Subtract first so even max + 1 cannot overflow.
            long left = known ? i.have().getAsLong() - max * i.perCraft() : 0;
            if (known && left < i.perCraft()) missing.put(i, i.perCraft() - left);
            details.add(new Detail(i, crafts, known ? OptionalLong.of(left) : OptionalLong.empty()));
        }
        return new Plan(known ? OptionalLong.of(max) : OptionalLong.empty(),
                known ? OptionalLong.of(product(max, reading.perCraft())) : OptionalLong.empty(),
                estimate, known ? Optional.of(limit) : Optional.empty(), Map.copyOf(missing), List.copyOf(details));
    }

    private static long product(long a, long b) {
        try {
            return Math.multiplyExact(a, b);
        } catch (ArithmeticException overflow) {
            return Long.MAX_VALUE;
        }
    }

    private static long add(long a, long b) {
        return Long.MAX_VALUE - a < b ? Long.MAX_VALUE : a + b;
    }

    static OptionalDouble nextCost(Plan plan, Prices prices) {
        if (plan.shortForNext().isEmpty()) return OptionalDouble.empty();
        double sum = 0;
        for (var entry : plan.shortForNext().entrySet()) {
            var i = entry.getKey();
            var id = i.id().or(() -> prices.idForName(i.name()));
            if (id.isEmpty()) return OptionalDouble.empty();
            var price = prices.bazaarBuy(id.get());
            if (price.isEmpty()) return OptionalDouble.empty();
            sum += price.getAsDouble() * entry.getValue();
        }
        return Double.isFinite(sum) ? OptionalDouble.of(sum) : OptionalDouble.empty();
    }
}
