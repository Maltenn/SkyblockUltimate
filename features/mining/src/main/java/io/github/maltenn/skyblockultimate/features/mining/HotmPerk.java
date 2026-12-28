package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/** Plain menu text only. All patterns await a live recording, including bonus levels. */
/**
 * @param unlockable a locked perk whose menu says that a click unlocks it, and names nothing that is still missing.
 *                   Not saved: a perk read from a save never claims it.
 */
record HotmPerk(String name, int level, int max, State state, boolean selected, Cost cost, boolean unlockable) {
    enum State { ENABLED, DISABLED, LOCKED, UNKNOWN }

    HotmPerk(String name, int level, int max, State state, boolean selected, Cost cost) {
        this(name, level, max, state, selected, cost, false);
    }

    record Cost(long amount, String currency) {
    }

    /** Source: SkyHanni HotmData.kt; OBSERVED */
    static final TextPattern LEVEL = TextPattern.anchored("menu.mining.hotm_level", "Level ",
            "Level (?<level>\\d{1,3})(?:/(?<max>\\d{1,3}))?(?: \\(.*\\).*)?", "Level 1/50 (0 0%):skull:",
            "Level 1/50", "Level 3/50", "Level 50", "Level 3/50 (+1)");
    /** Source: SkyHanni HotmData.kt; OBSERVED */
    static final TextPattern ENABLED = TextPattern.anchored("menu.mining.hotm_enabled", "ENABLED", "ENABLED", "ENABLED");
    /** Source: SkyHanni HotmData.kt; OBSERVED */
    static final TextPattern SELECTED = TextPattern.anchored("menu.mining.hotm_selected", "SELECTED", "SELECTED!?", "SELECTED");
    /** Source: SkyHanni HotmData.kt; OBSERVED */
    static final TextPattern DISABLED = TextPattern.of("menu.mining.hotm_disabled",
            "DISABLED|Click to select!", "DISABLED", "Click to select!");
    /** Source: SkyHanni HotmData.kt; OBSERVED */
    static final TextPattern LOCKED = TextPattern.of("menu.mining.hotm_locked",
            "Requires\\b.*|.*Mountain!|Click to unlock!|LOCKED", "Mountain!", "Requires Tier 10", "Requires Mining Speed", "Requires Tier 5", "Click to unlock!");
    /** Source: SkyHanni HotmData.kt; OBSERVED */
    static final TextPattern COST = TextPattern.anchored("menu.mining.hotm_cost", "Cost",
            "Cost:?\\s*(?<price>.*)", "Cost", "Cost: 1,234 Mithril Powder");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern PRICE = TextPattern.of("menu.mining.hotm_price",
            "(?<amount>\\d{1,12}|\\d{1,3}(?:,\\d{3}){1,3}) (?<currency>(?:Mithril|Gemstone|Glacite) Powder|Tokens? of the Mountain)",
            "1,234 Mithril Powder", "1 Token of the Mountain");

    static HotmPerk read(String name, List<String> lore) {
        return new Reader().read(name, lore);
    }

    /** Reads perk after perk, and a perk whose lore did not change only once. */
    static final class Reader {
        /** More than the tree has perks. */
        private static final int LIMIT = 256;
        private static final List<TextPattern> PATTERNS = List.of(LEVEL, ENABLED, SELECTED, DISABLED, LOCKED, COST, PRICE);

        private record Known(List<String> lore, HotmPerk perk) {}

        private final Map<String, Known> known = new HashMap<>();
        private final Pattern[] basis = new Pattern[PATTERNS.size()];
        private final LineMatcher level = new LineMatcher(LEVEL);
        private final LineMatcher enabled = new LineMatcher(ENABLED);
        private final LineMatcher selected = new LineMatcher(SELECTED);
        private final LineMatcher disabled = new LineMatcher(DISABLED);
        private final LineMatcher locked = new LineMatcher(LOCKED);
        private final LineMatcher cost = new LineMatcher(COST);
        private final LineMatcher price = new LineMatcher(PRICE);

        HotmPerk read(String name, List<String> lore) {
            for (int i = 0; i < basis.length; i++) {
                var now = PATTERNS.get(i).compiled();
                if (basis[i] == now) continue;
                basis[i] = now;
                known.clear();
            }
            var before = known.get(name);
            if (before != null && before.lore.equals(lore)) return before.perk;
            if (known.size() >= LIMIT) known.clear();
            var perk = parse(name, lore);
            known.put(name, new Known(lore, perk));
            return perk;
        }

        private HotmPerk parse(String name, List<String> lore) {
            int rank = -1;
            int max = -1;
            State state = State.UNKNOWN;
            boolean chosen = false;
            boolean awaitingPrice = false;
            boolean open = false;
            boolean blocked = false;
            Cost paid = null;
            for (String raw : lore) {
                String line = raw.strip();
                if (line.isEmpty()) {
                    continue;
                }
                var levels = rank < 0 ? level.match(line) : null;
                if (levels != null) {
                    rank = Integer.parseInt(levels.group("level"));
                    max = levels.group("max") == null ? rank : Integer.parseInt(levels.group("max"));
                }
                if (selected.matches(line)) {
                    chosen = true;
                    state = State.ENABLED;
                } else if (enabled.matches(line)) {
                    state = State.ENABLED;
                } else if (disabled.matches(line)) {
                    state = State.DISABLED;
                } else if (locked.matches(line)) {
                    state = State.LOCKED;
                    // Only this line says that a token is all it takes. Every other one names what is still missing.
                    if (line.equals("Click to unlock!")) open = true;
                    else blocked = true;
                }
                var header = cost.match(line);
                if (header != null) {
                    line = header.group("price").strip();
                    awaitingPrice = true;
                }
                if (awaitingPrice && !line.isEmpty()) {
                    var amount = price.match(line);
                    if (amount != null) {
                        paid = new Cost(Long.parseLong(amount.group("amount").replace(",", "")),
                                amount.group("currency").replace("Tokens of", "Token of"));
                    }
                    awaitingPrice = false;
                }
            }
            return new HotmPerk(name, rank, max, state, chosen, paid, state == State.LOCKED && open && !blocked);
        }
    }

    /** A perk that still has a price is not at its maximum: an omelette lends the last level. */
    boolean maxed() {
        return cost == null && level > 0 && level >= max && state != State.LOCKED;
    }

    // Save the observed price with the rank. Older profile labels contain only the summary.
    String saved() {
        return summary() + (cost == null ? "" : " " + cost.amount() + " " + cost.currency());
    }

    static HotmPerk restore(String name, String saved) {
        String[] parts = saved.split(" ", saved.contains("/") ? 4 : 3);
        try {
            int i = parts[0].contains("/") ? 1 : 0;
            String[] rank = parts[0].split("/");
            State state = State.valueOf(parts[i].toUpperCase(Locale.ROOT));
            Cost cost = parts.length == i + 3 ? new Cost(Long.parseLong(parts[i + 1]), parts[i + 2]) : null;
            return new HotmPerk(name, i == 0 ? -1 : Integer.parseInt(rank[0]),
                    i == 0 ? -1 : Integer.parseInt(rank[1]), state, false, cost);
        } catch (IllegalArgumentException | IndexOutOfBoundsException ignored) {
            return new HotmPerk(name, -1, -1, State.UNKNOWN, false, null);
        }
    }

    String summary() {
        String rank = level < 0 ? "" : level + "/" + max + " ";
        return rank + state.name().toLowerCase(Locale.ROOT);
    }
}
