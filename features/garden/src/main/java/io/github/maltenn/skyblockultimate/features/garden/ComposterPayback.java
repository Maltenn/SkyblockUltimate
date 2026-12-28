package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import java.util.*;
import static io.github.maltenn.skyblockultimate.features.garden.ComposterUpgradeSheet.*;

record ComposterPayback(List<Result> ranked, ComposterQuote quote, long hours, boolean complete) {
    enum Verdict { PAYS, LOSS, NO_GAIN, UNPRICED, NO_COST, MAXED, NO_QUOTE }

    record Ingredient(Part part, OptionalDouble price) {}
    record Result(Upgrade upgrade, Entry entry, List<Ingredient> ingredients, OptionalDouble coins,
                  long brass, OptionalDouble brassCoins, boolean withoutBrass, OptionalDouble total,
                  double before, double after, double gain, long seconds, Verdict verdict,
                  long tankBefore, long tankAfter) {
        boolean pays() { return verdict == Verdict.PAYS; }
    }

    Optional<Result> best() {
        return ranked.stream().filter(Result::pays).findFirst();
    }

    static ComposterPayback calculate(ComposterUpgradeSheet sheet, Prices prices, ComposterQuote quote,
                                      boolean order, boolean countBrass, long hours,
                                      VisitorQuote.Fees fees) {
        double rate = countBrass ? VisitorQuote.best(prices, fees).map(VisitorQuote.Exchange::rate)
                .filter(Double::isFinite).orElse(0d) : 0;
        var rows = new ArrayList<Result>();
        var current = sheet.math();
        for (var key : Upgrade.values()) {
            var entry = sheet.entries().get(key);
            if (entry == null) continue;
            var cost = entry.cost().orElse(new Cost(0, List.of()));
            var ingredients = new ArrayList<Ingredient>();
            double sum = 0;
            for (Part part : cost.parts()) {
                double price = price(prices, part.name(), order) * part.amount();
                ingredients.add(new Ingredient(part, finite(price)));
                sum += price;
            }
            var coins = entry.cost().isPresent() ? finite(sum) : OptionalDouble.empty();
            var brassCoins = rate > 0 ? finite(rate * cost.brass()) : OptionalDouble.empty();
            var total = coins.isPresent() ? finite(sum + rate * cost.brass()) : OptionalDouble.empty();
            var next = sheet.math(key);
            double before = sheet.complete() ? profit(current, quote, hours) : Double.NaN;
            double after = sheet.complete() ? profit(next, quote, hours) : Double.NaN;
            double gain = after - before;
            Verdict verdict;
            if (entry.maxed()) verdict = Verdict.MAXED;
            else if (entry.cost().isEmpty()) verdict = Verdict.NO_COST;
            else if (total.isEmpty()) verdict = Verdict.UNPRICED;
            else if (!Double.isFinite(gain)) verdict = Verdict.NO_QUOTE;
            else if (gain < 0.5) verdict = Verdict.NO_GAIN;
            else if (after <= 0) verdict = Verdict.LOSS;
            else verdict = Verdict.PAYS;
            long seconds = verdict == Verdict.PAYS ? Math.max(1, Math.round(total.orElseThrow() / gain * 3600)) : 0;
            rows.add(new Result(key, entry, List.copyOf(ingredients), coins, cost.brass(), brassCoins,
                    countBrass && rate == 0 && cost.brass() > 0, total, before, after, gain, seconds,
                    verdict, tank(current), tank(next)));
        }
        // Stable sort preserves menu order for non-paying tiers and exact ties.
        rows.sort(Comparator.comparingInt((Result r) -> r.pays() ? 0 : r.entry.maxed() ? 2 : 1)
                .thenComparingLong(Result::seconds).thenComparingDouble(r -> r.pays() ? r.total.orElseThrow() : 0));
        return new ComposterPayback(List.copyOf(rows), quote, hours, sheet.complete());
    }

    private static OptionalDouble finite(double value) {
        return Double.isFinite(value) ? OptionalDouble.of(value) : OptionalDouble.empty();
    }

    private static double price(Prices prices, String name, boolean order) {
        var id = prices.idForName(name);
        return id.isEmpty() ? Double.NaN : priceOf(prices, id.get(), order);
    }

    /** Coins for one, NaN when neither the Bazaar nor the auction house has it. Without them, what an NPC pays for it. */
    static double priceOf(Prices prices, String id, boolean order) {
        if (prices.valuation() == Valuation.NPC) {
            double npc = prices.npcSell(id).orElse(0);
            return npc > 0 ? npc : Double.NaN;
        }
        double bazaar = (order ? prices.bazaarSell(id) : prices.bazaarBuy(id)).orElse(0);
        if (Double.isFinite(bazaar) && bazaar > 0) return bazaar;
        double bin = prices.lowestBin(id).orElse(0);
        return bin > 0 && Double.isFinite(bin) ? bin : Double.NaN;
    }

    private static long tank(ComposterMath m) {
        return m.remaining(m.maxMatter(), m.maxFuel(), -1).seconds();
    }

    private static double profit(ComposterMath m, ComposterQuote quote, long hours) {
        if (quote.matter().isEmpty() || quote.fuel().isEmpty()) return Double.NaN;
        double spend = (m.matter() * quote.matter().getFirst().perThousand()
                + m.fuel() * quote.fuel().getFirst().perThousand()) / 1000;
        double cycles = 3600 / m.seconds();
        if (hours > 0) {
            int full = Math.min(m.maxMatter() / m.matter(), m.maxFuel() / m.fuel());
            cycles = Math.min(cycles, (double) full / hours);
        }
        return cycles * (m.yieldPerCycle() * quote.output().orElse(Double.NaN) - spend);
    }
}
