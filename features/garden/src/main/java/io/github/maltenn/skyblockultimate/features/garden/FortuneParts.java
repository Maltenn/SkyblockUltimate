package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.StatPatterns;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;

/**
 * How much of an item's Farming Fortune its reforge and its gems give, and what a better one would add. The item's data
 * names both, a table has their amounts, and only an amount the item itself prints in brackets counts.
 */
record FortuneParts(double reforge, double gems) {
    static final FortuneParts NONE = new FortuneParts(0, 0);

    private record Reforge(String name, String item, String stone, double coins, List<Double> fortune) {}
    private record Gem(String quality, double removal, List<Double> fortune) {}

    private static final Map<String, Reforge> REFORGES = reforges();
    private static final List<Gem> GEMS = rows("fortune_gems.csv", "quality,").stream()
            .map(part -> new Gem(part[0], Double.parseDouble(part[1]), numbers(part, 2))).toList();
    /** Worn for pests rather than for crops, so no other reforge is an upgrade. */
    private static final Set<String> FOR_PESTS = Set.of("mantid", "squeaky");

    private static Map<String, Reforge> reforges() {
        var result = new LinkedHashMap<String, Reforge>();
        for (String[] part : rows("fortune_reforges.csv", "reforge,")) {
            result.put(part[0], new Reforge(part[1], part[2], part[3], Double.parseDouble(part[4]), numbers(part, 5)));
        }
        return result;
    }

    private static List<Double> numbers(String[] part, int from) {
        return Arrays.stream(part).skip(from).map(Double::parseDouble).toList();
    }

    private static List<String[]> rows(String file, String header) {
        try (var in = FortuneParts.class.getResourceAsStream("/data/garden/" + file)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).lines()
                    .filter(row -> !row.startsWith("#") && !row.startsWith(header)).map(row -> row.split(",")).toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static double at(List<Double> fortune, Optional<Rarity> rarity) {
        int index = rarity.map(Rarity::ordinal).orElse(Integer.MAX_VALUE);
        return index < fortune.size() ? fortune.get(index) : 0;
    }

    private static double gems(SkyblockItem item) {
        double sum = 0;
        for (var slot : item.gems().entrySet()) {
            if (!slot.getKey().startsWith("PERIDOT")) continue;
            for (var gem : GEMS) if (gem.quality.equals(slot.getValue())) sum += at(gem.fortune, item.rarity());
        }
        return sum;
    }

    /** The amounts in brackets behind Farming Fortune: books first, then the reforge, then the gems. */
    private static List<Double> printed(SkyblockItem item) {
        for (String line : item.lore()) {
            if (!line.contains("Farming Fortune:")) continue;
            var stat = StatPatterns.STAT.compiled().matcher(line.strip());
            if (!stat.matches() || !stat.group("name").equals("Farming Fortune")) continue;
            var result = new ArrayList<Double>();
            for (String part : stat.group("bonus").split("[^0-9.,]+")) {
                if (!part.isEmpty()) result.add(Double.parseDouble(part.replace(",", "")));
            }
            return result;
        }
        return List.of();
    }

    static FortuneParts of(SkyblockItem item) {
        var printed = printed(item);
        if (printed.isEmpty()) return NONE;
        var known = item.reforge().map(REFORGES::get);
        double reforge = known.map(row -> at(row.fortune, item.rarity())).orElse(0d);
        double gems = gems(item);
        int last = printed.size() - 1;
        boolean gem = gems > 0 && printed.get(last) == gems;
        int before = gem ? last - 1 : last;
        boolean own = reforge > 0 && before >= 0 && printed.subList(0, before + 1).contains(reforge);
        return new FortuneParts(own ? reforge : 0, gem ? gems : 0);
    }

    FortuneParts plus(FortuneParts other) {
        return new FortuneParts(reforge + other.reforge, gems + other.gems);
    }

    /** The reforge and the gem that would add the most to one item, each with its price. */
    static List<FortuneAdvice.Candidate> advice(SkyblockItem item, String place, String kind, Prices prices) {
        var result = new ArrayList<FortuneAdvice.Candidate>(2);
        reforge(item, place, kind, prices).ifPresent(result::add);
        gem(item, place, prices).ifPresent(result::add);
        return result;
    }

    private static Optional<FortuneAdvice.Candidate> reforge(SkyblockItem item, String place, String kind, Prices prices) {
        String applied = item.reforge().orElse("");
        if (FOR_PESTS.contains(applied)) return Optional.empty();
        double now = Optional.ofNullable(REFORGES.get(applied)).map(row -> at(row.fortune, item.rarity())).orElse(0d);
        return REFORGES.values().stream().filter(row -> row.item.equals(kind) && !row.stone.isEmpty())
                .filter(row -> at(row.fortune, item.rarity()) > now)
                .map(row -> new FortuneAdvice.Candidate(place + ": " + row.name, at(row.fortune, item.rarity()) - now,
                        cost(prices, row.stone, row.coins), ""))
                .max(Comparator.comparingDouble(FortuneAdvice.Candidate::gain)
                        .thenComparing(Comparator.comparingDouble(FortuneAdvice.Candidate::per).reversed()));
    }

    /** One slot at a time: an empty unlocked one first, else the weakest gem one quality up. */
    private static Optional<FortuneAdvice.Candidate> gem(SkyblockItem item, String place, Prices prices) {
        FortuneAdvice.Candidate best = null;
        for (String slot : item.unlockedGemSlots()) {
            if (slot.startsWith("PERIDOT") && !item.gems().containsKey(slot)) best = gem(item, place, -1, 2, prices);
        }
        for (var slot : item.gems().entrySet()) {
            if (best != null || !slot.getKey().startsWith("PERIDOT")) continue;
            for (int i = 0; i < GEMS.size() - 1; i++) {
                if (GEMS.get(i).quality.equals(slot.getValue())) best = gem(item, place, i, i + 1, prices);
            }
        }
        return Optional.ofNullable(best).filter(option -> option.gain() > 0);
    }

    private static FortuneAdvice.Candidate gem(SkyblockItem item, String place, int from, int to, Prices prices) {
        var next = GEMS.get(to);
        double now = from < 0 ? 0 : at(GEMS.get(from).fortune, item.rarity());
        String quality = next.quality.charAt(0) + next.quality.substring(1).toLowerCase(Locale.ROOT);
        return new FortuneAdvice.Candidate(place + ": " + quality + " Peridot", at(next.fortune, item.rarity()) - now,
                cost(prices, next.quality + "_PERIDOT_GEM", from < 0 ? 0 : GEMS.get(from).removal), "");
    }

    private static OptionalDouble cost(Prices prices, String id, double coins) {
        if (prices.valuation() == Valuation.NPC) return OptionalDouble.empty();
        var price = prices.bazaarBuy(id);
        if (price.isEmpty()) price = prices.lowestBin(id);
        return price.orElse(0) > 0 ? OptionalDouble.of(price.getAsDouble() + coins) : OptionalDouble.empty();
    }
}
