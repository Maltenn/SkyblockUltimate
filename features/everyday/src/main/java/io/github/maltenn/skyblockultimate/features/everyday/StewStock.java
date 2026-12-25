package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * One ingredient against what the player has.
 *
 * @param have in the inventory and, when known exactly, in the sacks
 * @param rough the sack amount when it is only roughly known (rounded, or read long ago), else 0
 */
record StewStock(String name, long need, long have, long rough, State state) {
    /** In the order the panel lists them. UNMATCHED: no item of that name is known, so nothing can be counted. */
    enum State { MISSING, UNKNOWN, UNMATCHED, COVERED }

    static List<StewStock> of(Map<String, Long> needs, Collection<SkyblockItem> inventory, SackStock sacks,
                              Prices prices, long now, long maxAge) {
        var rows = new ArrayList<StewStock>();
        needs.forEach((name, need) -> rows.add(of(name, need, inventory, sacks, prices, now, maxAge)));
        rows.sort(Comparator.comparing(StewStock::state).thenComparing(r -> r.have - r.need));
        return rows;
    }

    /** @param inventory null while it has not been read */
    private static StewStock of(String name, long need, Collection<SkyblockItem> inventory, SackStock sacks,
                                Prices prices, long now, long maxAge) {
        var known = prices.idForName(name);
        var sack = sacks == null ? null : known.flatMap(sacks::forItem).or(() -> sacks.forName(name)).orElse(null);
        Set<String> ids = new HashSet<>();
        known.ifPresent(ids::add);
        if (sack != null) sack.itemId().ifPresent(ids::add);
        long have = 0;
        boolean carried = false;
        if (inventory != null) {
            for (var item : inventory) {
                if (!ids.contains(item.id()) && !name.equalsIgnoreCase(item.name())) continue;
                have += item.count();
                carried = true;
            }
        }
        if (ids.isEmpty() && sack == null && !carried) return new StewStock(name, need, 0, 0, State.UNMATCHED);
        boolean read = sack != null && sack.amount() >= 0;
        boolean exact = read && sack.exact() && sack.readMillis() >= 0 && now - sack.readMillis() < maxAge;
        if (exact) have += sack.amount();
        State state = have >= need ? State.COVERED : exact && inventory != null ? State.MISSING : State.UNKNOWN;
        return new StewStock(name, need, have, read && !exact ? sack.amount() : 0, state);
    }

    /** "12/64", "12+/64" when there may be more, "~1,100/2,000" when rough, "×64" when nothing is known. */
    String amount() {
        if (state == State.UNMATCHED || state == State.UNKNOWN && have == 0 && rough == 0) return "×" + number(need, true);
        String have = state != State.UNKNOWN ? number(this.have, false)
                : rough > 0 ? "~" + number(this.have + rough, false)
                : number(this.have, false) + "+";
        return have + "/" + number(need, true);
    }

    /** Whole up to 99,999. Above that the stock rounds down and the need up, so a gap never looks closed. */
    private static String number(long value, boolean up) {
        if (value < 100_000) return String.format(Locale.ROOT, "%,d", value);
        return String.format(Locale.ROOT, "%,dk", (value + (up ? 999 : 0)) / 1000);
    }
}
