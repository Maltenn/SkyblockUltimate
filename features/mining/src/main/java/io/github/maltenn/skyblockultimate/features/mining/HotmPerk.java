package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalLong;

/** Plain menu text only. All patterns await a live recording, including bonus levels. */
record HotmPerk(String name, int level, int max, State state, boolean selected, Cost cost) {
    enum State { ENABLED, DISABLED, LOCKED, UNKNOWN }

    record Cost(long amount, String currency) {
    }

    private static final TextPattern LEVEL = TextPattern.of("menu.mining.hotm_level",
            "Level (?<level>\\d{1,3})(?:/(?<max>\\d{1,3}))?(?: \\(\\+\\d+\\))?", "Level 3/50", "Level 50");
    private static final TextPattern ENABLED = TextPattern.of("menu.mining.hotm_enabled", "ENABLED", "ENABLED");
    private static final TextPattern SELECTED = TextPattern.of("menu.mining.hotm_selected", "SELECTED!?", "SELECTED");
    private static final TextPattern DISABLED = TextPattern.of("menu.mining.hotm_disabled",
            "DISABLED|Click to select!", "DISABLED", "Click to select!");
    private static final TextPattern LOCKED = TextPattern.of("menu.mining.hotm_locked",
            "Requires\\b.*|Click to unlock!|LOCKED", "Requires Tier 5", "Click to unlock!");
    private static final TextPattern COST = TextPattern.of("menu.mining.hotm_cost",
            "Cost:?\\s*(?<price>.*)", "Cost", "Cost: 1,234 Mithril Powder");
    private static final TextPattern PRICE = TextPattern.of("menu.mining.hotm_price",
            "(?<amount>\\d{1,12}|\\d{1,3}(?:,\\d{3}){1,3}) (?<currency>(?:Mithril|Gemstone|Glacite) Powder|Tokens? of the Mountain)",
            "1,234 Mithril Powder", "1 Token of the Mountain");

    // docs/game/mining.md. No inferred caps or estimates for perks without a documented exponent.
    private static final Map<String, Double> EXPONENT = Map.ofEntries(
            Map.entry("Mining Speed", 3.0), Map.entry("Mining Fortune", 3.05),
            Map.entry("Titanium Insanium", 3.1), Map.entry("Luck of the Cave", 3.07),
            Map.entry("Efficient Miner", 2.6), Map.entry("Quick Forge", 3.2),
            Map.entry("Old School", 4.0), Map.entry("Professional", 2.3),
            Map.entry("Gem Lover", 4.0), Map.entry("Seasoned Mineman", 2.3),
            Map.entry("Blockhead", 4.0), Map.entry("Subterranean Fisher", 3.07),
            Map.entry("Keep It Cool", 3.07), Map.entry("Lonesome Miner", 3.07),
            Map.entry("Great Explorer", 4.0), Map.entry("Speedy Mineman", 3.2),
            Map.entry("Powder Buff", 3.2), Map.entry("Fortunate Mineman", 3.2),
            Map.entry("No Stone Unturned", 3.05), Map.entry("Strong Arm", 2.3),
            Map.entry("Steady Hand", 2.6), Map.entry("Warm Hearted", 3.1),
            Map.entry("Surveyor", 4.0), Map.entry("Metal Head", 4.0),
            Map.entry("Rags to Riches", 3.05), Map.entry("Eager Adventurer", 2.3),
            Map.entry("Crystalline", 3.3), Map.entry("Gifts from the Departed", 2.45),
            Map.entry("Dead Man's Chest", 3.2), Map.entry("Vanguard Seeker", 3.1));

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
                    cost = new Cost(Long.parseLong(price.group("amount").replace(",", "")), price.group("currency"));
                }
                awaitingPrice = false;
            }
        }
        return new HotmPerk(name, level, max, state, selected, cost);
    }

    boolean maxed() {
        return level > 0 && level >= max && state != State.LOCKED;
    }

    OptionalLong total() {
        Double exponent = EXPONENT.get(name);
        if (exponent == null || level < 0 || max < level) {
            return OptionalLong.empty();
        }
        long sum = 0;
        for (int n = level; n < max; n++) {
            sum += (long) Math.floor(Math.pow(n + 1, exponent));
        }
        return OptionalLong.of(sum);
    }

    String summary() {
        String rank = level < 0 ? "" : level + "/" + max + " ";
        return rank + state.name().toLowerCase(Locale.ROOT);
    }
}
