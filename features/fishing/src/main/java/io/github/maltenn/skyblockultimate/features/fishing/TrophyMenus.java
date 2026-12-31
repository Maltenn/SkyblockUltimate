package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.features.fishing.TrophyCatalog.Fish;
import io.github.maltenn.skyblockultimate.features.fishing.TrophyCollection.Rank;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

final class TrophyMenus {
    /** Source: SkyHanni TrophyFishManager.kt; OBSERVED */
    static final TextPattern TITLE = TextPattern.of("menu.fishing.trophy_fish",
            "Trophy Fish(?:ing)?", "Trophy Fish", "Trophy Fishing");
    /** Source: SkyHanni TrophyFishManager.kt; OBSERVED */
    static final TextPattern TIER = TextPattern.of("menu.fishing.trophy_tier",
            "(?i) *(?<tier>bronze|silver|gold|diamond)\\s+(?:[✔✓]\\s*\\((?<count>"
                    + FishingCounts.NUMBER + ")\\)|[✖✗✘])",
            "Gold ✔ (1)", "Bronze ✔ (12)", "Diamond ✖", "Gold ✔ (1,204)");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern RANK = TextPattern.of("menu.fishing.trophy_rank",
            "(?<rank>Novice|Adept|Expert|Master) Trophy Fisher", "Novice Trophy Fisher", "Master Trophy Fisher");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern CAUGHT = TextPattern.of("menu.fishing.trophy_rank_caught",
            "Caught\\s*(?<caught>[0-9]{1,2})\\s*/\\s*(?<goal>[0-9]{1,2})", "Caught 0 / 15", "Caught 14 / 18");

    /** Source: no reference; UNVERIFIED */
    static final TextPattern FILLET = TextPattern.of("menu.fishing.fillet",
            "Fillet Trophy Fish", "Fillet Trophy Fish");

    record Progress(Rank rank, long caught, long goal) {
        boolean mismatch(TrophyCollection book) {
            return goal != book.goal(rank) || caught != Math.min(goal, book.progress(rank));
        }
    }

    private Menu lastMenu;
    private Pattern titlePattern;
    private Pattern filletPattern;
    private boolean relevant;

    // Menu snapshots are immutable. Slot overlays and the panel share the same read.
    boolean relevant(Menu menu) {
        if (lastMenu != menu || titlePattern != TITLE.compiled() || filletPattern != FILLET.compiled()) {
            titlePattern = TITLE.compiled();
            filletPattern = FILLET.compiled();
            relevant = classify(menu);
            lastMenu = menu;
        }
        return relevant;
    }

    /** Odger's own list, not his fillet menu. */
    boolean list(Menu menu) {
        return relevant(menu) && titlePattern.matcher(menu.title()).matches();
    }

    void clear() {
        lastMenu = null;
    }

    private boolean classify(Menu menu) {
        if (titlePattern.matcher(menu.title()).matches()) return true;
        if (menu.items().isEmpty()) return false;
        var fillet = filletPattern.matcher("");
        for (MenuItem item : menu.items()) {
            if (fillet.reset(item.name()).matches()) return true;
        }
        return false;
    }

    static Map<String, Map<TrophyTier, Long>> read(Menu menu) {
        if (!TITLE.compiled().matcher(menu.title()).matches()) return Map.of();
        Map<String, Map<TrophyTier, Long>> result = new HashMap<>();
        for (MenuItem item : menu.items()) {
            if (item.lore().size() < 4 || item.itemId().equals("minecraft:gray_dye")) continue;
            var fish = TrophyCatalog.byName(item.name());
            if (fish.isEmpty()) continue;
            var row = new EnumMap<TrophyTier, Long>(TrophyTier.class);
            for (String line : item.lore()) {
                var match = TIER.compiled().matcher(line.strip());
                if (!match.matches()) continue;
                String count = match.group("count");
                long parsed = count == null ? 0 : FishingCounts.parse(count);
                if (parsed >= 0) row.put(TrophyTier.parse(match.group("tier")), parsed);
            }
            if (row.size() == 4) result.put(fish.get().key(), row);
        }
        return result;
    }

    static Optional<Progress> progress(Menu menu, Rank preferred) {
        if (menu.items().isEmpty()) return Optional.empty();
        var name = RANK.compiled().matcher("");
        Progress first = null;
        for (MenuItem item : menu.items()) {
            name.reset(item.name().strip());
            if (!name.matches()) continue;
            Rank rank = Rank.valueOf(name.group("rank").toUpperCase(Locale.ROOT));
            for (String line : item.lore()) {
                var match = CAUGHT.compiled().matcher(line.strip());
                if (!match.matches()) continue;
                var progress = new Progress(rank, Long.parseLong(match.group("caught")), Long.parseLong(match.group("goal")));
                if (rank == preferred) return Optional.of(progress);
                if (first == null) first = progress;
            }
        }
        return Optional.ofNullable(first);
    }

    static String title(String key) {
        return Character.toUpperCase(key.charAt(0)) + key.substring(1);
    }

    static String missing(TrophyCollection book, Rank next, int limit) {
        return book.missing(next, limit).stream().map(Fish::name).collect(Collectors.joining(" · "));
    }

    static long mask(TrophyCollection book, Fish fish) {
        long bits = 0;
        for (TrophyTier tier : TrophyTier.values()) {
            if (book.has(fish.key(), tier)) bits |= 1L << tier.ordinal();
        }
        return bits;
    }

    static Element row(String name, long mask, Rank next) {
        Span[] spans = new Span[4];
        for (TrophyTier tier : TrophyTier.values()) {
            int i = tier.ordinal();
            boolean caught = (mask & (1L << i)) != 0;
            boolean needed = next != Rank.NONE && next.required() == tier && (mask >> i) == 0;
            spans[i] = Span.of((i == 0 ? "" : " ") + tier.name().charAt(0) + (caught ? "✓" : ""),
                    caught ? Tone.SUCCESS.color() : needed ? Tone.WARNING.color() : ThemeTokens.HUD_LABEL);
        }
        return Ui.row(name, spans);
    }

    static Element panel(TrophyCollection book, TrophyInventory.Totals held, int limit,
                         Progress comparison) {
        List<Element> rows = new ArrayList<>();
        Rank next = book.next();
        if (next == Rank.NONE) rows.add(Ui.row("Collection", "Complete", Tone.SUCCESS));
        else {
            long progress = comparison != null && comparison.rank() == next
                    ? comparison.caught() : book.progress(next);
            rows.add(Ui.row("Next", title(next.key()) + " " + progress + "/" + book.goal(next)));
            rows.add(Ui.meter((float) progress / book.goal(next)));
        }
        book.pity().ifPresent(p -> rows.add(Ui.row("Next pity", p.display())));
        if (held.fillet() > 0) rows.add(Ui.row("Fillet", held.fillet() + " fish → " + String.format(Locale.US, "%,d", held.magma())
                + " Magmafish" + TrophyInventory.estimate(held.coins(), 1)));
        held.bait().forEach((fish, n) -> rows.add(Ui.hint("Keep " + n + " " + fish + " for bait, store it first")));
        if (held.sell() > 0) rows.add(Ui.row("Store before filleting", held.sell() + " to auction", Tone.WARNING));
        if (comparison != null && comparison.mismatch(book)) rows.add(Ui.chip("Odger counts differently", Tone.WARNING));
        // The menu itself shows every fish: here are the likeliest ones that still count for the next rank.
        List<Fish> missing = book.missing(next, Integer.MAX_VALUE);
        missing.stream().limit(2L * limit).forEach(fish -> rows.add(row(fish.name(), mask(book, fish), next)));
        if (missing.size() > 2 * limit) rows.add(Ui.hint("+" + (missing.size() - 2 * limit) + " more"));
        return Ui.card(Ui.header("Trophy Fish", Ui.value(book.cells() + "/72 tiers")), rows);
    }
}
