package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.everyday.profile.NetWorth;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * What the player saves for: an amount, or an item whose price is asked again every time.
 *
 * @param item the price key, empty for an amount
 */
record PayGoal(double amount, String item) {
    private static final Pattern AMOUNT = Pattern.compile("(?<number>\\d[\\d,]*(?:\\.\\d+)?)\\s*(?<unit>[kmb]?)(?: coins)?", Pattern.CASE_INSENSITIVE);
    private static final double MOST = 1e13;

    /**
     * Where the player stands.
     *
     * @param price what it costs, empty without a price
     * @param shared how much of {@code have} lies in the bank of a co-op
     * @param bank whether every account is known
     */
    record State(String name, OptionalDouble price, double have, double shared, boolean bank) {
        double left() {
            return Math.max(0, price.orElse(0) - have);
        }

        String funds() {
            if (!bank) return "Your purse alone: the tab list does not show your bank";
            return shared > 0 ? "With " + Format.shortNumber(shared) + " in the co-op bank" : "Purse and bank counted";
        }
    }

    static PayGoal parse(String text, Prices prices, Values values) {
        var match = AMOUNT.matcher(text.strip());
        if (match.matches()) {
            double number = Double.parseDouble(match.group("number").replace(",", ""));
            double unit = switch (match.group("unit").toLowerCase(Locale.ROOT)) {
                case "k" -> 1e3;
                case "m" -> 1e6;
                case "b" -> 1e9;
                default -> 1;
            };
            double amount = number * unit;
            if (amount < 1 || amount > MOST) throw new IllegalArgumentException("Give an amount, like /sbu earned goal 500m");
            return new PayGoal(amount, "");
        }
        if (prices.valuation() == Valuation.NPC) throw new IllegalArgumentException(
                "Items cannot be bought from players on this profile. Give an amount, like /sbu earned goal 10m");
        return new PayGoal(0, ProfitCommands.item(text.strip(), Map.of(), prices, values));
    }

    String save() {
        return item.isEmpty() ? Long.toString(Math.round(amount)) : "item " + item;
    }

    /** Null for a text that is no goal. */
    static PayGoal read(String text) {
        if (text.startsWith("item ") && text.length() > 5) return new PayGoal(0, text.substring(5));
        try {
            long amount = Long.parseLong(text);
            return amount > 0 && amount <= MOST ? new PayGoal(amount, "") : null;
        } catch (NumberFormatException damaged) {
            return null;
        }
    }

    State state(Prices prices, Values values) {
        var price = OptionalDouble.of(amount);
        String name = Format.shortNumber(amount) + " coins";
        if (!item.isEmpty()) {
            name = prices.nameForId(item).orElse(item);
            price = prices.valuation() == Valuation.NPC ? OptionalDouble.empty() : prices.bazaarBuy(item);
            if (price.isEmpty() && prices.valuation() != Valuation.NPC) price = usual(prices, item);
        }
        double purse = values.get(SkyblockValues.PURSE).orElse(0L);
        var main = NetWorth.bank(values.get(SkyblockValues.BANK).orElse(""));
        var own = values.get(SkyblockValues.PERSONAL_BANK).map(NetWorth::bank);
        // Beside an account of their own, the other one is everybody's.
        boolean coop = own.isPresent() || values.get(SkyblockValues.COOP).orElse(false);
        boolean known = main.isPresent() && own.map(OptionalDouble::isPresent).orElse(true);
        double have = purse + main.orElse(0) + own.map(coins -> coins.orElse(0)).orElse(0.0);
        return new State(name, price, have, coop ? main.orElse(0) : 0, known);
    }

    /** The median of the last days, so that one absurd listing moves no goal. The lowest BIN without a history. */
    private static OptionalDouble usual(Prices prices, String item) {
        for (int days : new int[]{3, 1}) {
            var median = prices.averageBin(item, days);
            if (median.orElse(0) > 0) return median;
        }
        return prices.lowestBin(item);
    }

    /** Hours until the goal, with an activity that earns something. */
    static double hours(State state, PayRate rate) {
        return state.left() / rate.perHour();
    }

    /** {@code Fishing ~14h}, the quickest first. Empty while nothing was done long enough. */
    static String ways(State state, Map<PayActivity, PayRate> rates, int most) {
        return PayRate.ranked(rates).stream().filter(activity -> rates.get(activity).perHour() > 0).limit(most)
                .map(activity -> activity.title + " " + about(hours(state, rates.get(activity)))).collect(Collectors.joining(" · "));
    }

    static String about(double hours) {
        return hours < 1 ? "under 1h" : "~" + (hours < 10_000 ? String.format(Locale.ROOT, "%,d", Math.round(hours))
                : Format.shortNumber(hours)) + "h";
    }

    /** One line for chat. */
    static String say(State state, Map<PayActivity, PayRate> rates) {
        if (state.price().isEmpty()) return state.name() + ": no price";
        if (state.left() == 0) return state.name() + ": you have the coins. " + state.funds();
        String ways = ways(state, rates, 3);
        return state.name() + ": " + Format.shortNumber(state.left()) + " left · "
                + (ways.isEmpty() ? "how long shows after half an hour of one activity" : ways) + ". " + state.funds();
    }
}
