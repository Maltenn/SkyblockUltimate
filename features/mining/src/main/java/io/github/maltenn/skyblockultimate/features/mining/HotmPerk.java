package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import java.util.Locale;

/** Plain menu text only. All patterns await a live recording, including bonus levels. */
record HotmPerk(String name, int level, int max, State state, boolean selected, Cost cost) {
    enum State { ENABLED, DISABLED, LOCKED, UNKNOWN }

    record Cost(long amount, String currency) {
    }

    /** Source: SkyHanni HotmData.kt; OBSERVED */
    static final TextPattern LEVEL = TextPattern.of("menu.mining.hotm_level",
            "Level (?<level>\\d{1,3})(?:/(?<max>\\d{1,3}))?(?: \\(.*\\).*)?", "Level 1/50 (0 0%):skull:",
            "Level 1/50", "Level 3/50", "Level 50", "Level 3/50 (+1)");
    /** Source: SkyHanni HotmData.kt; OBSERVED */
    static final TextPattern ENABLED = TextPattern.of("menu.mining.hotm_enabled", "ENABLED", "ENABLED");
    /** Source: SkyHanni HotmData.kt; OBSERVED */
    static final TextPattern SELECTED = TextPattern.of("menu.mining.hotm_selected", "SELECTED!?", "SELECTED");
    /** Source: SkyHanni HotmData.kt; OBSERVED */
    static final TextPattern DISABLED = TextPattern.of("menu.mining.hotm_disabled",
            "DISABLED|Click to select!", "DISABLED", "Click to select!");
    /** Source: SkyHanni HotmData.kt; OBSERVED */
    static final TextPattern LOCKED = TextPattern.of("menu.mining.hotm_locked",
            "Requires\\b.*|.*Mountain!|Click to unlock!|LOCKED", "Mountain!", "Requires Tier 10", "Requires Mining Speed", "Requires Tier 5", "Click to unlock!");
    /** Source: SkyHanni HotmData.kt; OBSERVED */
    static final TextPattern COST = TextPattern.of("menu.mining.hotm_cost",
            "Cost:?\\s*(?<price>.*)", "Cost", "Cost: 1,234 Mithril Powder");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern PRICE = TextPattern.of("menu.mining.hotm_price",
            "(?<amount>\\d{1,12}|\\d{1,3}(?:,\\d{3}){1,3}) (?<currency>(?:Mithril|Gemstone|Glacite) Powder|Tokens? of the Mountain)",
            "1,234 Mithril Powder", "1 Token of the Mountain");

    static HotmPerk read(String name, List<String> lore) {
        int level = -1;
        int max = -1;
        State state = State.UNKNOWN;
        boolean selected = false;
        boolean awaitingPrice = false;
        Cost cost = null;
        for (String raw : lore) {
            String line = raw.strip();
            if (line.isEmpty()) {
                continue;
            }
            var rank = LEVEL.compiled().matcher(line);
            if (level < 0 && rank.matches()) {
                level = Integer.parseInt(rank.group("level"));
                max = rank.group("max") == null ? level : Integer.parseInt(rank.group("max"));
            }
            if (SELECTED.compiled().matcher(line).matches()) {
                selected = true;
                state = State.ENABLED;
            } else if (ENABLED.compiled().matcher(line).matches()) {
                state = State.ENABLED;
            } else if (DISABLED.compiled().matcher(line).matches()) {
                state = State.DISABLED;
            } else if (LOCKED.compiled().matcher(line).matches()) {
                state = State.LOCKED;
            }

            var header = COST.compiled().matcher(line);
            if (header.matches()) {
                line = header.group("price").strip();
                awaitingPrice = true;
            }
            if (awaitingPrice && !line.isEmpty()) {
                var price = PRICE.compiled().matcher(line);
                if (price.matches()) {
                    cost = new Cost(Long.parseLong(price.group("amount").replace(",", "")), price.group("currency").replace("Tokens of", "Token of"));
                }
                awaitingPrice = false;
            }
        }
        return new HotmPerk(name, level, max, state, selected, cost);
    }

    boolean maxed() {
        return level > 0 && level >= max && state != State.LOCKED;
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
