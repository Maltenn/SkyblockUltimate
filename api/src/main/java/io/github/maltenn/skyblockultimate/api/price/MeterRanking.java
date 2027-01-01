package io.github.maltenn.skyblockultimate.api.price;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.item.ProductNames;
import io.github.maltenn.skyblockultimate.api.text.ShortNumber;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.OptionalDouble;
import java.util.Set;

/** One page of guaranteed drops. Each payment consumes its goal and leaves any surplus on the meter. */
@Experimental
public final class MeterRanking {
    private static final int BEST = 5;
    /** Without coins there is no order of worth: the drops that are hardest to get, soonest first. */
    private static final int RAREST = 8;
    private static final int NAME = 22;
    /** Ids that stand for many things: only the name says which. */
    private static final Set<String> MANY = Set.of("", "ENCHANTED_BOOK", "RUNE", "UNIQUE_RUNE", "ATTRIBUTE_SHARD", "POTION", "PET");


    private record Pick(String name, long goal, long left, OptionalDouble worth, boolean estimated) {}

    private final Prices prices;
    private final SaleFees fees;
    private final boolean coins;
    private final List<Pick> picks = new ArrayList<>();
    private Pick chosen;
    private int unpriced;

    public MeterRanking(Prices prices, SaleFees fees) {
        this.prices = prices;
        this.fees = fees;
        coins = prices.valuation() != Valuation.NPC;
    }

    public static String priceKey(String id, String named) {
        return MANY.contains(id) ? named : id;
    }

    /** Zero quantity keeps an unavailable selection visible without ranking it. Empty cost means before costs. */
    public void add(String name, String key, long goal, long left, boolean selected, double amount,
                    long gain, OptionalDouble cost) {
        var price = coins && amount > 0 && !key.isEmpty() ? prices.worthOf(key) : OptionalDouble.empty();
        var worth = price.isEmpty() ? price : OptionalDouble.of(
                (fees.after(prices, key, price.getAsDouble()) * amount - cost.orElse(0))
                        * Math.min(1, (double) gain / goal));
        var pick = new Pick(name, goal, left, worth, cost.isEmpty());
        if (selected) chosen = pick;
        if (amount == 0) return;
        if (coins && price.isEmpty()) unpriced++;
        else picks.add(pick);
    }

    public boolean hasRows() {
        return !picks.isEmpty() || chosen != null;
    }

    public Element card(String progress, String rate, String ironman, Element trailing, List<Element> hints) {
        if (coins) picks.sort(Comparator.comparingDouble((Pick pick) -> pick.worth().getAsDouble()).reversed());
        else picks.sort(Comparator.comparingLong(Pick::goal).reversed());
        List<Pick> shown = new ArrayList<>(picks.subList(0, Math.min(picks.size(), coins ? BEST : RAREST)));
        if (!coins) shown.sort(Comparator.comparingLong(Pick::left));
        if (chosen != null && !shown.contains(chosen)) shown.add(chosen);
        if (shown.isEmpty() && unpriced == 0) return Element.EMPTY;

        List<Element> rows = new ArrayList<>();
        if (!shown.isEmpty()) rows.add(coins ? Ui.columnNames(progress, rate) : Ui.columnNames(progress));
        boolean estimates = false;
        for (int i = 0; i < shown.size(); i++) {
            Pick pick = shown.get(i);
            String label = (pick == chosen ? "▶ " : "") + shortName(pick.name());
            var left = Ui.value(grouped(pick.left()));
            if (!coins) {
                rows.add(Ui.columns(label, left));
                continue;
            }
            String worth = pick.worth().isEmpty() ? "–" : signed(pick.worth().getAsDouble());
            if (pick.estimated() && pick.worth().isPresent()) {
                estimates = true;
                worth = "*" + worth;
            }
            boolean best = i == 0 && !pick.estimated() && pick.worth().isPresent();
            rows.add(Ui.columns(label, left, best ? Ui.key(worth) : Ui.value(worth)));
        }
        if (estimates) rows.add(Ui.hint("* Before the chest price"));
        if (unpriced > 0) rows.add(Ui.hint("No price: " + unpriced));
        rows.addAll(hints);
        return Ui.card(Ui.header(coins ? "Worth choosing" : ironman, trailing), rows);
    }

    private static String grouped(long n) {
        return n < 1000 ? Long.toString(n) : String.format(Locale.ROOT, "%,d", n);
    }

    private static String signed(double coins) {
        long value = coins < 1000 ? Math.round(coins) : Math.round(coins / 100) * 100;
        long size = Math.abs(value);
        return (value < 0 ? "−" : "+") + (size >= 10_000 ? ShortNumber.of(size) : grouped(size));
    }

    /** {@code Enchanted Book (Smite VI)} is {@code Smite VI}: a card beside a menu has little room. */
    public static String shortName(String name) {
        String text = ProductNames.withoutIcon(name).strip();
        if (text.startsWith("Enchanted Book (") && text.endsWith(")")) text = text.substring(16, text.length() - 1);
        return text.length() <= NAME ? text : text.substring(0, NAME - 1).strip() + "…";
    }
}
