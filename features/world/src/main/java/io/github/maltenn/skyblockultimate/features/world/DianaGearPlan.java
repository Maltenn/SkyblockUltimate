package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.DianaGearTable.amount;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.api.skyblock.AttributeLevels;
import io.github.maltenn.skyblockultimate.features.world.DianaGearRead.Piece;
import java.util.*;
import java.util.function.Function;

record DianaGearPlan(List<Row> rows, long unknown, String hint, String order) {
    record Row(String slot, String id, String name, Double percent, Long cost, String source) {
        double value() { return cost == null || percent == null ? Double.POSITIVE_INFINITY : cost / percent; }
    }

    /** Ends the source of a row whose price is what crafting it costs. */
    static final String CRAFTED = " · craft";

    record Options(Valuation valuation, String sort, long maxMillions, Set<String> hide) {}

    static DianaGearPlan build(DianaGearBook book, DianaGearMath math, AttributeLevels attrs, Options options,
                               Function<String, Optional<CraftQuote>> quotes) {
        var builder = new Builder(book, math, options, quotes, new ArrayList<>());
        long unknown = DianaGearRead.SLOTS.stream().filter(s -> book.get(s) == null || book.get(s).id().equals("UNKNOWN")).count();
        String hint = unknown > 0 ? "Open Stats & Equipment to read the rest" : "";
        builder.replace("helmet", "CROWN_OF_GREED", "Crown of Greed");
        builder.replace("cloak", "GOLDEN_FLEECE", "Golden Fleece");
        var pet = book.get("griffin");
        if (pet == null || book.get("petsComplete") == null) {
            unknown++;
            if (hint.isEmpty()) hint = "Open Pets to read the rest";
        } else {
            if (pet.id().equals("GRIFFIN;4") && math.tier() != Rarity.MYTHIC)
                builder.add("griffin", "GRIFFIN;5", "Mythic Griffin", null, 1, "Manticore and King Minos");
            if (pet.held().isEmpty())
                builder.step("griffin", "FOUR_EYED_FISH", "Four-Eyed Fish", 0d, 0d, 1);
        }
        Piece blade = book.get("weapon");
        if (blade == null) {
            unknown++;
            if (hint.isEmpty()) hint = "Hold your blade to read it";
        } else if (blade.blade()) {
            if (blade.id().equals("DAEDALUS_AXE") && blade.tiers() > 0) {
                double current = blade.mf() != null ? blade.mf() : blade.tiers() * amount(blade.id(), "mf");
                builder.step("weapon", "STARRED_DAEDALUS_AXE", "Starred blade", current, 0d, blade.tiers());
            }
            if (blade.looting() == 6 || blade.looting() == 0)
                builder.step("weapon", "ENCHANTMENT_LOOTING_7", "Looting VII",
                        blade.looting() == 6 ? amount("ENCHANTMENT_LOOTING_6", "mf") : 0d, 0d, 1);
        }
        if (attrs == null || !attrs.complete()) {
            unknown++;
            if (hint.isEmpty()) hint = "Open the Attribute Menu to read the rest";
        }
        if (attrs != null) attrs.byShard().forEach((id, level) -> {
            var facts = DianaGearTable.DATA.get(id);
            if (facts == null || !level.enabled() || level.level() < 0 || level.level() >= 10 || level.need() <= 0) return;
            var fact = facts.getFirst();
            if (!fact.stat().equals("mf") && !fact.stat().equals("tracking")) return;
            builder.gain("attribute", id, level.name() + " " + (level.level() + 1), 0d, 0d,
                    fact.stat().equals("mf") ? fact.amount() : 0d, fact.stat().equals("tracking") ? fact.amount() : 0d,
                    level.need(), fact.source());
        });
        String sort = options.valuation() == Valuation.NPC ? "gain" : options.sort();
        Comparator<Row> byGain = Comparator.comparingDouble((Row r) -> -r.percent());
        Comparator<Row> order = switch (sort) {
            case "gain" -> byGain;
            case "price" -> Comparator.comparing(Row::cost, Comparator.nullsLast(Comparator.naturalOrder()));
            default -> Comparator.comparingDouble(Row::value);
        };
        builder.rows.sort(Comparator.comparingInt((Row r) -> r.percent() == null ? 0 : r.cost() == null ? 2 : 1)
                .thenComparing(order).thenComparing(byGain).thenComparing(Row::id));
        return new DianaGearPlan(List.copyOf(builder.rows), unknown, hint,
                sort.equals("value") ? "coins per +1%" : sort);
    }

    private record Builder(DianaGearBook book, DianaGearMath math, Options options,
                           Function<String, Optional<CraftQuote>> quotes, List<Row> rows) {
        void replace(String slot, String id, String name) {
            var old = book.worn(slot);
            if (old == null || old.id().equals(id) || old.id().equals("CROWN_OF_AVARICE")) return;
            boolean empty = old.id().equals("EMPTY");
            if (old.mythos() && book.mythos() != null)
                name += " · Mythos " + book.mythos() + " to " + (book.mythos() - 1);
            if (!empty && (old.mf() == null || old.tracking() == null)) return;
            step(slot, id, name, empty ? 0d : old.mf(), empty ? 0d : old.tracking(), 1);
        }

        void step(String slot, String id, String name, Double oldM, Double oldT, int multiplier) {
            var facts = DianaGearTable.DATA.get(id);
            var t = amount(id, "tracking");
            gain(slot, id, name, oldM, oldT, amount(id, "mf") * multiplier, t == null ? 0d : t,
                    1, facts.stream().map(DianaGearTable.Fact::source).distinct().reduce((a, b) -> a + " / " + b).orElseThrow());
        }

        void gain(String slot, String id, String name, Double oldM, Double oldT, double m, double t,
                  int count, String source) {
            var gain = math.gain(oldM, oldT, m, t);
            if (gain.isPresent() && gain.getAsDouble() > 0)
                add(slot, id, name, gain.getAsDouble() * 100, count, source);
        }

        void add(String slot, String id, String name, Double percent, int count, String source) {
            if (options.hide().contains(id) || !slot.equals("attribute") && book.owns(id)) return;
            Long cost = null;
            if (options.valuation() != Valuation.NPC) {
                var quote = quotes.apply(id);
                if (quote.isPresent()) {
                    double price = quote.get().unitCost() * count;
                    if (Double.isFinite(price) && price > 0) cost = Math.max(1L, Math.round(price));
                    if (quote.get().route() == CraftQuote.Route.CRAFT) source += CRAFTED;
                }
                if (options.maxMillions() > 0 && (cost == null || cost > options.maxMillions() * 1_000_000)) return;
            }
            rows.add(new Row(slot, id, name, percent, cost, source));
        }
    }
}
