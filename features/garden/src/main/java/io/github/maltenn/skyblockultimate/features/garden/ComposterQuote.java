package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.item.ItemTip;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.MenuButton;
import io.github.maltenn.skyblockultimate.api.item.PanelPart;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.text.ShortNumber;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.ToLongFunction;
import java.util.stream.Collectors;

/** One market snapshot. A missing stock reading still allows unit-price comparisons. */
record ComposterQuote(List<Input> matter, List<Input> fuel, OptionalDouble output) {
    /** More does not fit in an empty inventory. */
    private static final long INVENTORY = 36 * 64;

    record Input(String id, String name, int units, double price) {
        /** For a picture and a click, not for the ranking. */
        Input(String name, int units, double price) {
            this("", name, units, price);
        }

        double perThousand() {
            return price * 1000 / units;
        }

        double fillCost(long missing) {
            return (missing / units) * price;
        }

        String gap(long missing) {
            long left = missing % units;
            return left == 0 ? "" : "One more wastes " + String.format(Locale.ROOT, "%,d", units - left);
        }
    }

    /**
     * Without a Bazaar an input costs what an NPC would have paid for it, and Compost sells nowhere.
     *
     * @param tax the Bazaar tax on the Compost, 0.0125 for 1.25%
     */
    static ComposterQuote read(ComposterInputs data, Prices prices, boolean buyOrder, boolean sellOffer, double tax) {
        double output = prices.valuation() == Valuation.NPC ? 0
                : (sellOffer ? prices.bazaarBuy("COMPOST") : prices.bazaarSell("COMPOST")).orElse(0) * (1 - tax);
        return new ComposterQuote(rank(data.matter(), data.npcBuy(), prices, buyOrder),
                rank(data.fuel(), data.npcBuy(), prices, buyOrder),
                valid(output) ? OptionalDouble.of(output) : OptionalDouble.empty());
    }

    private static boolean valid(double price) {
        return price > 0 && Double.isFinite(price);
    }

    private static List<Input> rank(Map<String, Integer> units, Map<String, Integer> npc, Prices prices, boolean order) {
        List<Input> result = new ArrayList<>();
        units.forEach((id, factor) -> {
            double price = (prices.valuation() == Valuation.NPC ? prices.npcSell(id)
                    : order ? prices.bazaarSell(id) : prices.bazaarBuy(id)).orElse(Double.NaN);
            if (npc.containsKey(id)) {
                price = valid(price) && prices.valuation() == Valuation.MARKET ? Math.min(price, npc.get(id)) : npc.get(id);
            }
            if (valid(price)) {
                String name = Arrays.stream(id.split("_")).filter(s -> !s.isEmpty())
                        .map(s -> s.charAt(0) + s.substring(1).toLowerCase(Locale.ROOT))
                        .collect(Collectors.joining(" "));
                result.add(new Input(id, name, factor, price));
            }
        });
        result.sort(Comparator.comparingDouble(Input::perThousand).thenComparing(Input::name));
        return List.copyOf(result);
    }

    static String signed(double value) {
        return (value < 0 ? "−" : "+") + GardenHud.compact(Math.round(Math.abs(value)));
    }

    Element panel(boolean known, int top, long missingMatter, long missingFuel, Double hourly, Double profit) {
        return panel(known, top, missingMatter, missingFuel, hourly, profit, id -> 0, false, new IdentityHashMap<>());
    }

    /**
     * @param sacks how many of an item the sacks are known to hold
     * @param bazaar whether this profile can buy at the Bazaar
     * @param parts filled with what a click on an item does: out of the sacks, or the Bazaar's page for it
     */
    Element panel(boolean known, int top, long missingMatter, long missingFuel, Double hourly, Double profit,
                  ToLongFunction<String> sacks, boolean bazaar, Map<Element, PanelPart> parts) {
        List<Element> rows = new ArrayList<>();
        if (!known) {
            rows.add(Ui.hint("Open Composter Upgrades"));
        }
        if (hourly != null) {
            Tone tone = hourly < 0 ? Tone.DANGER : Tone.SUCCESS;
            rows.add(Ui.row("Profit/h", signed(hourly), tone));
            rows.add(Ui.row("Per compost", signed(profit), tone));
        }
        section(rows, "Matter", matter, missingMatter, top, sacks, bazaar, parts);
        section(rows, "Fuel", fuel, missingFuel, top, sacks, bazaar, parts);
        if (!parts.isEmpty()) rows.add(Ui.hint("Click an item to get it"));
        return Ui.card(Ui.header("Compost"), rows);
    }

    private static Optional<PanelPart> fetch(Input item, long wanted, ToLongFunction<String> sacks, boolean bazaar) {
        if (item.id().isEmpty() || wanted <= 0) return Optional.empty();
        long stored = Math.min(sacks.applyAsLong(item.id()), Math.min(wanted, INVENTORY));
        if (stored > 0) {
            String text = String.format(Locale.ROOT, "Get %,d from your sacks", stored);
            return Optional.of(new PanelPart(Optional.of(new ItemTip(item.id(), item.name(), List.of(text))),
                    Optional.of(new MenuButton("composter_fill", "Get from sacks", item.id(), "gfs " + item.id() + " " + stored,
                            MenuButtons.State.NORMAL, false))));
        }
        if (!bazaar) return Optional.empty();
        return Optional.of(new PanelPart(Optional.of(new ItemTip(item.id(), item.name(),
                List.of(String.format(Locale.ROOT, "%,d still fit", wanted), "Search it in the Bazaar"))),
                Optional.of(new MenuButton("composter_fill", "Bazaar", item.id(), "bz " + item.name(),
                        MenuButtons.State.NORMAL, false))));
    }

    private static void section(List<Element> rows, String kind, List<Input> inputs, long missing, int top,
                                ToLongFunction<String> sacks, boolean bazaar, Map<Element, PanelPart> parts) {
        rows.add(inputs.isEmpty() ? Ui.row(kind, "No prices") : Ui.header(kind, Ui.value("Coins per 1k")));
        for (int i = 0; i < Math.min(top, inputs.size()); i++) {
            Input item = inputs.get(i);
            String label = item.name();
            String value = ShortNumber.of(item.perThousand());
            if (missing >= 0) {
                label += " ×" + missing / item.units();
                value += " · " + GardenHud.compact(Math.round(item.fillCost(missing))) + " to fill";
            }
            Element line = Ui.row(label, value);
            rows.add(line);
            fetch(item, missing < 0 ? 0 : missing / item.units(), sacks, bazaar)
                    .ifPresent(part -> parts.put(line, part));
            if (i == 0 && missing >= 0 && !item.gap(missing).isEmpty()) {
                rows.add(Ui.hint(item.gap(missing)));
            }
        }
    }
}
