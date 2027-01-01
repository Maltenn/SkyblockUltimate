package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.estimate.UpgradeTable;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * What the game's own enchanted books say: top level, where the enchantment comes from, what takes it and
 * what it conflicts with ({@code data/items/enchants.tsv}, from NotEnoughUpdates-REPO, MIT).
 */
record EnchantBooks(Map<String, Book> books) {
    /**
     * @param table highest level the enchantment table gives, 0 when it gives none
     * @param bazaar lowest level the Bazaar sells, 0 when it sells none
     * @param combine highest level two equal books make, 0 when nothing says so
     */
    record Book(String id, String name, int top, int table, int bazaar, Set<String> types, Set<String> conflicts,
                int combine) {
        boolean ultimate() {
            return id.startsWith("ultimate_");
        }
    }

    /** Enchantments of which an item takes only one. */
    record Choice(List<Book> books) {
        String label() {
            if (books.size() == 1) return books.getFirst().name();
            if (books.size() == 2) return books.getFirst().name() + " or " + books.getLast().name();
            String shared = shared();
            return shared.isEmpty() ? books.getFirst().name() + " or " + (books.size() - 1) + " others" : "any " + shared;
        }

        private String shared() {
            var words = new ArrayList<>(List.of(books.getFirst().name().split("[ -]")));
            for (Book book : books) words.retainAll(List.of(book.name().split("[ -]")));
            return words.isEmpty() ? "" : words.getLast();
        }
    }

    private static class Holder {
        static final EnchantBooks BOOKS = parse(UpgradeTable.resource("enchants.tsv"));
    }

    static EnchantBooks load() {
        return Holder.BOOKS;
    }

    static EnchantBooks parse(List<String> lines) {
        Map<String, Book> books = new LinkedHashMap<>();
        for (String line : lines) {
            String[] c = line.split("\t", -1);
            books.put(c[0], new Book(c[0], c[1], Integer.parseInt(c[2]), Integer.parseInt(c[3]), Integer.parseInt(c[4]),
                    Set.of(c[5].split("\\|")), c[6].isEmpty() ? Set.of() : Set.of(c[6].split("\\|")), Integer.parseInt(c[7])));
        }
        return new EnchantBooks(books);
    }

    Optional<Book> find(String enchant) {
        return Optional.ofNullable(books.get(id(enchant)));
    }

    /** Items made before a rename keep the old id until the game converts them, and Prosecute is in capitals. */
    private static String id(String enchant) {
        return enchant.equals("looting") ? "looting_new" : enchant.toLowerCase(Locale.ROOT);
    }

    /** The enchantments this type takes that are not on the item and not ruled out by one that is. */
    List<Choice> open(SkyblockItem item, String type) {
        Set<String> applied = new HashSet<>();
        item.enchantments().keySet().forEach(enchant -> applied.add(id(enchant)));
        // One For All removes every other enchantment.
        if (applied.contains("ultimate_one_for_all")) return List.of();
        boolean turbo = applied.stream().anyMatch(enchant -> enchant.startsWith("turbo_"));
        boolean ultimate = applied.stream().anyMatch(enchant -> enchant.startsWith("ultimate_"));
        List<Book> free = new ArrayList<>();
        for (Book book : books.values()) {
            if (!book.types().contains(type) || applied.contains(book.id()) || book.table() + book.bazaar() == 0
                    || turbo && book.id().startsWith("turbo_") || ultimate && book.ultimate()
                    || conflict(book, applied)) {
                continue;
            }
            free.add(book);
        }
        List<Choice> choices = new ArrayList<>();
        while (!free.isEmpty()) {
            Book first = free.removeFirst();
            List<Book> same = new ArrayList<>(2);
            same.add(first);
            for (var rest = free.iterator(); rest.hasNext();) {
                Book book = rest.next();
                if (either(first, book)) {
                    same.add(book);
                    rest.remove();
                }
            }
            choices.add(new Choice(List.copyOf(same)));
        }
        return choices;
    }

    private static boolean either(Book first, Book book) {
        return first.conflicts().contains(book.id()) || first.ultimate() && book.ultimate()
                || first.id().startsWith("turbo_") && book.id().startsWith("turbo_");
    }

    /** A loop, not a stream: this runs for every book on every new hover. */
    private boolean conflict(Book book, Set<String> applied) {
        for (String enchant : applied) {
            if (conflict(book, enchant)) return true;
        }
        return false;
    }

    private boolean conflict(Book book, String applied) {
        Book other = books.get(applied);
        return book.conflicts().contains(applied) || other != null && other.conflicts().contains(book.id());
    }
}
