package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/** The item names one search sign can find, matched by words in any order. */
final class SearchNames {
    record Name(String text, String lower) {}

    private final List<Name> names;

    private SearchNames(Collection<String> names) {
        var unique = new TreeMap<String, Name>();
        for (String name : names) {
            String text = SearchBook.plain(name);
            String lower = text.toLowerCase(Locale.ROOT);
            if (!text.isEmpty() && text.length() <= 60) unique.putIfAbsent(lower, new Name(text, lower));
        }
        this.names = List.copyOf(unique.values());
    }

    static SearchNames of(SearchPlace place, Prices prices, ItemUpgrades upgrades) {
        Map<String, String> all = prices.itemNames();
        return new SearchNames(switch (place) {
            case AUCTION -> all.entrySet().stream().filter(e -> !refused(upgrades, e.getKey()))
                    .map(Map.Entry::getValue).toList();
            case BAZAAR -> all.entrySet().stream().filter(e -> prices.bazaarBuy(e.getKey()).isPresent()
                    || prices.bazaarSell(e.getKey()).isPresent()).map(Map.Entry::getValue).toList();
            case MUSEUM -> upgrades.museumEntries().stream()
                    .flatMap(e -> prices.nameForId(e.id()).stream()).toList();
        });
    }

    /** Hypixel's item list says the auction house never has it. */
    static boolean refused(ItemUpgrades upgrades, String id) {
        return !MenuFocusItems.auctionable(upgrades, id).orElse(true);
    }

    List<String> all() { return names.stream().map(Name::text).toList(); }

    /** Best first: starts with the text, then a word that does, then anywhere. Shorter before longer. */
    List<String> find(String query, Collection<String> more, int limit) {
        String[] words = query.toLowerCase(Locale.ROOT).strip().split("\\s+");
        record Match(String text, int rank) {}
        var found = new ArrayList<Match>();
        for (Name name : names) {
            int rank = rank(name.lower(), words);
            if (rank < 3) found.add(new Match(name.text(), rank));
        }
        for (String text : more) {
            int rank = rank(text.toLowerCase(Locale.ROOT), words);
            if (rank < 3) found.add(new Match(text, rank));
        }
        return found.stream().sorted(Comparator.comparingInt(Match::rank)
                        .thenComparingInt(m -> m.text().length()).thenComparing(Match::text))
                .map(Match::text).distinct().limit(limit).toList();
    }

    static boolean matches(String name, String query) {
        return query.isEmpty()
                || rank(name.toLowerCase(Locale.ROOT), query.toLowerCase(Locale.ROOT).split("\\s+")) < 3;
    }

    private static int rank(String name, String[] words) {
        int rank = 0;
        for (int i = 0; i < words.length; i++) {
            int at = name.indexOf(words[i]);
            if (at < 0) return 3;
            if (at > 0 && !name.contains(" " + words[i])) rank = 2;
            else if (i == 0 && at > 0) rank = Math.max(rank, 1);
        }
        return rank;
    }
}
