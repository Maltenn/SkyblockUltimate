package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.estimate.PartPrice;
import io.github.maltenn.skyblockultimate.api.estimate.UpgradeTable;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.features.items.MissingUpgrades.Kind;
import io.github.maltenn.skyblockultimate.features.items.MissingUpgrades.Missing;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;

/** Mutually exclusive upgrades. Only the winning change to each slot goes into the sum. */
final class ToolParts {
    record Part(String id, String slot, String name, String need, Map<String, Double> stats, Map<String, Long> inputs) {}

    private static final Map<String, UpgradeTable.Row> FIELDS = new HashMap<>();
    static final List<Part> ALL;

    static {
        for (var row : UpgradeTable.load().rows()) {
            if (row.group().equals("parts")) FIELDS.put(row.label(), row);
        }
        ALL = UpgradeTable.resource("tool_parts.tsv").stream().map(line -> {
            var c = line.split("\t");
            var stats = new HashMap<String, Double>();
            if (!c[4].isEmpty()) for (String pair : c[4].split(",")) {
                int at = pair.indexOf(':');
                stats.put(pair.substring(0, at), Double.valueOf(pair.substring(at + 1)));
            }
            var inputs = new HashMap<String, Long>();
            if (!c[5].equals("-")) for (String pair : c[5].split(",")) {
                int at = pair.indexOf(':');
                inputs.merge(pair.substring(0, at), Long.valueOf(pair.substring(at + 1)), Long::sum);
            }
            return new Part(c[0], c[1], c[2], c[3], Map.copyOf(stats), Map.copyOf(inputs));
        }).toList();
    }

    private ToolParts() {}

    static void drill(SkyblockItem item, UpgradeWorth worth, Prices prices, List<Missing> out,
                      Collection<SkyblockItem> carried) {
        best("Engine", FIELDS.get("Engine").value(item), worth, prices, out, carried);
        best("Module", FIELDS.get("Module").value(item), worth, prices, out, carried);
        if (FIELDS.get("Tank").value(item) == null) {
            out.add(new Missing("Fuel tank", OptionalDouble.empty(), Kind.CHOICE, Map.of(), ""));
        }
    }

    // SkyHanni FishingApi.getFishingRodPart reads line.part. Respect the estimator's older aliases too.
    static boolean emptyLine(SkyblockItem item) {
        Object line = item.attribute("line").orElse(null);
        if (line instanceof Map<?, ?> map) line = map.get("part");
        if (line != null && !line.equals("") || FIELDS.get("Line").value(item) != null) return false;
        Object parts = FIELDS.get("Rod").value(item);
        return parts == null || parts instanceof Map<?, ?> map && !map.containsKey("line") && !map.containsKey("LINE");
    }

    static void line(SkyblockItem item, UpgradeWorth worth, Prices prices, List<Missing> out) {
        if (emptyLine(item)) best("Line", null, worth, prices, out, List.of());
    }

    private static void best(String slot, Object installed, UpgradeWorth worth, Prices prices, List<Missing> out,
                             Collection<SkyblockItem> carried) {
        Part old = null;
        if (installed != null) {
            String id = installed.toString().strip().toUpperCase(Locale.ROOT);
            for (Part part : ALL) {
                if (slot.equals(part.slot()) && id.equals(part.id())) old = part;
            }
            // Its effect has no score: a perk level, Cold or fuel. Nobody can say that stats are better.
            if (old == null || old.stats().isEmpty()) return;
        }
        boolean market = prices.valuation() == Valuation.MARKET;
        Missing best = null;
        for (Part part : ALL) {
            if (!slot.equals(part.slot()) || part == old || part.stats().isEmpty()) continue;
            var change = part.stats();
            if (old != null) {
                var delta = new HashMap<>(change);
                old.stats().forEach((stat, amount) -> delta.merge(stat, -amount, Double::sum));
                change = delta;
            }
            var gain = worth.stats(change);
            if (!gain.useful()) continue;
            var step = price(part, old, prices, market, carried).worth(Optional.of(gain));
            if (best == null || better(step, best)) best = step;
        }
        if (best != null) out.add(best);
        else if (old == null && slot.equals("Module")) {
            out.add(new Missing("Upgrade module", OptionalDouble.empty(), Kind.CHOICE, Map.of(), ""));
        }
    }

    private static boolean better(Missing next, Missing best) {
        boolean priced = next.coins().isPresent();
        if (priced != best.coins().isPresent()) return priced;
        return next.value(priced) > best.value(priced);
    }

    private static Missing price(Part part, Part old, Prices prices, boolean market, Collection<SkyblockItem> carried) {
        var finished = Map.of(part.id(), 1L);
        String need = part.need();
        if (part.id().equals("GOBLIN_OMELETTE_SUNNY_SIDE")) need += ", 4× fuel";
        if (!market) return new Missing(part.name() + " (" + need + ")", OptionalDouble.empty(), Kind.STEP, finished, "");
        var buy = cost(prices, part.id());
        var inputs = part.inputs();
        // A loose predecessor can be consumed once. Never assume the mounted one can be recovered.
        for (Part previous : ALL) {
            if (!previous.slot().equals(part.slot()) || inputs.getOrDefault(previous.id(), 0L) != 1) continue;
            for (var stack : carried) {
                if (stack.id().equals(previous.id())) {
                    inputs = new HashMap<>(inputs);
                    inputs.remove(previous.id());
                    break;
                }
            }
        }
        if (!inputs.isEmpty() && (old == null || !inputs.containsKey(old.id()))) {
            double forge = 0;
            for (var input : inputs.entrySet()) {
                forge += cost(prices, input.getKey()).orElse(Double.NaN) * input.getValue();
                if (!Double.isFinite(forge)) break;
            }
            if (forge > 0 && forge < buy.orElse(Double.POSITIVE_INFINITY)) {
                return new Missing(part.name(), OptionalDouble.of(forge), Kind.STEP, inputs, "Forge, " + need);
            }
        }
        return new Missing(part.name(), buy, Kind.STEP, finished, need);
    }

    private static OptionalDouble cost(Prices prices, String id) {
        var bazaar = prices.bazaarBuy(id);
        if (bazaar.orElse(0) > 0) return bazaar;
        var typical = CraftCost.typical(prices, id);
        return typical.isPresent() ? typical : PartPrice.of(id, prices).coins();
    }
}
