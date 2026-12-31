package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import java.util.Locale;

/** Plain menu text only. All patterns await a live recording, including bonus levels. */
record HotfPerk(String name, int level, int max, State state, boolean selected, Cost cost, boolean toggle) {
    enum State { ENABLED, DISABLED, LOCKED, UNKNOWN }

    record Cost(long amount, String currency) {
    }

    /** Source: SkyHanni HotfData.kt; OBSERVED */
    static final TextPattern LEVEL = TextPattern.of("menu.foraging.hotf_level",
            "Level (?<level>\\d{1,3})(?:/(?<max>\\d{1,3}))?(?:\\s+.*)?", "Level 3/50", "Level 50", "Level 2/5 (+1)",
            "Level 21/50");
    /** Source: SkyHanni HotfData.kt; OBSERVED */
    static final TextPattern ENABLED = TextPattern.of("menu.foraging.hotf_enabled", "ENABLED", "ENABLED");
    /** Source: SkyHanni HotfData.kt; OBSERVED */
    static final TextPattern SELECTED = TextPattern.of("menu.foraging.hotf_selected", "SELECTED!?", "SELECTED");
    /** Source: no HotF reference (SkyHanni HotmData.kt perk.disabled reads the same line in HotM); UNVERIFIED */
    static final TextPattern DISABLED = TextPattern.of("menu.foraging.hotf_disabled",
            "DISABLED|Click to select!", "DISABLED", "Click to select!");
    /** Source: SkyHanni HotfData.kt; OBSERVED */
    static final TextPattern LOCKED = TextPattern.of("menu.foraging.hotf_locked",
            "Requires\\b.*|(?<forest>.*Forest!)|Click to unlock!|LOCKED", "Requires Tier 5", "Click to unlock!",
            "Forest!",
            "Requires Strength Boost",
            "Requires Damage Boost");
    /** Source: no HotF reference (SkyHanni HotmData.kt perk.cost.new reads a bare "Cost" line in HotM); UNVERIFIED */
    static final TextPattern COST = TextPattern.of("menu.foraging.hotf_cost",
            "Cost:?\\s*(?<price>.*)", "Cost", "Cost: 1,331 Forest Whispers");
    /** Source: no reference (no mod reads the HotF price line); UNVERIFIED */
    static final TextPattern PRICE = TextPattern.of("menu.foraging.hotf_price",
            "(?<amount>\\d{1,12}|\\d{1,3}(?:,\\d{3}){1,3}) (?<currency>(?:Forest|Desert) Whispers|Tokens? of the Forest)",
            "1,331 Forest Whispers", "1,331 Desert Whispers", "1 Token of the Forest");

    static final List<TextPattern> LINES = List.of(LEVEL, ENABLED, SELECTED, DISABLED, LOCKED, COST, PRICE);

    static HotfPerk read(String name, List<String> lore) {
        return read(name, lore, new PageMatchers(TextPattern::compiled));
    }

    static HotfPerk read(String name, List<String> lore, PageMatchers lines) {
        int level = -1;
        int max = -1;
        State state = State.UNKNOWN;
        boolean selected = false;
        boolean awaitingPrice = false;
        Cost cost = null;
        for (int i = 0; i < lore.size(); i++) {
            String line = lore.get(i).strip();
            if (line.isEmpty()) {
                continue;
            }
            var rank = level < 0 ? lines.of(LEVEL, line) : null;
            if (rank != null) {
                level = Integer.parseInt(rank.group("level"));
                max = rank.group("max") == null ? level : Integer.parseInt(rank.group("max"));
            }
            var lock = lines.of(LOCKED, line);
            if (lines.matches(SELECTED, line)) {
                selected = true;
                state = State.ENABLED;
            } else if (lines.matches(ENABLED, line)) {
                state = State.ENABLED;
            } else if (lines.matches(DISABLED, line)) {
                state = State.DISABLED;
            } else if (lock != null && !name.equals(HotfCosts.CENTER)
                    && (lock.group("forest") == null || i == lore.size() - 1)) {
                state = State.LOCKED;
            }

            var header = lines.of(COST, line);
            if (header != null) {
                line = header.group("price").strip();
                awaitingPrice = true;
            }
            if (awaitingPrice && !line.isEmpty()) {
                var price = lines.of(PRICE, line);
                if (price != null) {
                    cost = new Cost(Long.parseLong(price.group("amount").replace(",", "")), price.group("currency").replace("Tokens of", "Token of"));
                }
                awaitingPrice = false;
            }
        }
        return new HotfPerk(name, level, max, state, selected, cost, level < 0 && state != State.UNKNOWN);
    }

    boolean maxed() {
        return level > 0 && max > 0 && level >= max && state != State.LOCKED;
    }

    String saved() {
        return level + " " + max + " " + (selected ? "SELECTED" : state.name())
                + (cost == null ? "" : " " + cost.amount() + " " + cost.currency());
    }

    static HotfPerk restore(String name, String saved) {
        try {
            String[] parts = saved.split(" ", 4);
            int level = Integer.parseInt(parts[0]);
            int max = Integer.parseInt(parts[1]);
            boolean selected = parts[2].equals("SELECTED");
            State state = selected ? State.ENABLED : State.valueOf(parts[2]);
            Cost cost = null;
            if (parts.length == 4) {
                var price = PRICE.compiled().matcher(parts[3]);
                if (!price.matches()) throw new IllegalArgumentException();
                cost = new Cost(Long.parseLong(price.group("amount")), price.group("currency"));
            }
            if (level < -1 || level > 999 || max < -1 || max > 999) throw new IllegalArgumentException();
            return new HotfPerk(name, level, max, state, selected, cost, level < 0 && state != State.UNKNOWN);
        } catch (IllegalArgumentException | IndexOutOfBoundsException ignored) {
            return read(name, List.of());
        }
    }

    String summary() {
        String rank = level < 0 ? "" : level + "/" + max + " ";
        return rank + state.name().toLowerCase(Locale.ROOT);
    }
}
