package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.stream.Collectors;

/** One market snapshot. A missing stock reading still allows unit-price comparisons. */
record ComposterQuote(List<Input> matter, List<Input> fuel, OptionalDouble output) {
    record Input(String name, int units, double price) {
        double perThousand() {
            return price * 1000 / units;
        }

        double fillCost(long missing) {
            return (missing / units) * price;
        }

        String gap(long missing) {
            long left = missing % units;
            return left == 0 ? "" : left + " short, one more is " + (units - left) + " too much";
        }
    }

    static ComposterQuote read(ComposterInputs data, Prices prices, boolean buyOrder, boolean sellOffer) {
        var output = sellOffer ? prices.bazaarBuy("COMPOST") : prices.bazaarSell("COMPOST");
        return new ComposterQuote(rank(data.matter(), data.npcBuy(), prices, buyOrder),
                rank(data.fuel(), data.npcBuy(), prices, buyOrder),
                valid(output.orElse(0)) ? output : OptionalDouble.empty());
    }

    private static boolean valid(double price) {
        return price > 0 && Double.isFinite(price);
    }

    private static List<Input> rank(Map<String, Integer> units, Map<String, Integer> npc, Prices prices, boolean order) {
        List<Input> result = new ArrayList<>();
        units.forEach((id, factor) -> {
            double price = (order ? prices.bazaarSell(id) : prices.bazaarBuy(id)).orElse(Double.NaN);
            if (npc.containsKey(id)) {
                price = valid(price) ? Math.min(price, npc.get(id)) : npc.get(id);
            }
            if (valid(price)) {
                String name = Arrays.stream(id.split("_")).filter(s -> !s.isEmpty())
                        .map(s -> s.charAt(0) + s.substring(1).toLowerCase(Locale.ROOT))
                        .collect(Collectors.joining(" "));
                result.add(new Input(name, factor, price));
            }
        });
        result.sort(Comparator.comparingDouble(Input::perThousand).thenComparing(Input::name));
        return List.copyOf(result);
    }

    static String signed(double value) {
        return (value < 0 ? "-" : "+") + GardenHud.compact(Math.round(Math.abs(value)));
    }

    Element panel(boolean known, int top, long missingMatter, long missingFuel, Double hourly, Double profit) {
        List<Element> rows = new ArrayList<>();
        if (!known) {
            rows.add(Ui.row("Upgrades unknown", "Open Composter Upgrades", Tone.INFO));
        }
        if (hourly != null) {
            Tone tone = hourly < 0 ? Tone.DANGER : Tone.SUCCESS;
            rows.add(Ui.row("Profit/h", signed(hourly), tone));
            rows.add(Ui.row("Per compost", signed(profit), tone));
        } else {
            rows.add(Ui.row("Profit/h", "No price", Tone.INFO));
        }
        section(rows, "Matter", matter, missingMatter, top);
        section(rows, "Fuel", fuel, missingFuel, top);
        return Ui.card(Ui.header("Compost"), rows);
    }

    private static void section(List<Element> rows, String kind, List<Input> inputs, long missing, int top) {
        rows.add(Ui.row(kind, inputs.isEmpty() ? "No prices" : "Coins per 1,000", Tone.INFO));
        for (int i = 0; i < Math.min(top, inputs.size()); i++) {
            Input item = inputs.get(i);
            String label = item.name();
            String value = String.format(Locale.ROOT, "%,.2f", item.perThousand());
            if (missing >= 0) {
                label += " x" + missing / item.units();
                value += "  " + GardenHud.compact(Math.round(item.fillCost(missing))) + " total";
            }
            rows.add(Ui.row(label, value, i == 0 ? Tone.ACCENT : Tone.NEUTRAL));
            if (missing >= 0 && !item.gap(missing).isEmpty()) {
                rows.add(Ui.row("", item.gap(missing), Tone.INFO));
            }
        }
    }
}
