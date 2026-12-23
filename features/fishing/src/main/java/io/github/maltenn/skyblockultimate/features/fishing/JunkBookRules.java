package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import java.util.*;
import java.util.function.Function;

final class JunkBookRules {
    private JunkBookRules() {}

    private static final List<String> ROMAN = List.of("", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X");

    record Entry(String name, OptionalInt level) {
        Entry {
            name = normalize(name);
        }
    }

    record Book(String id, int level, String name, String priceKey) {}
    enum Reason { LISTED, CHEAP }
    record Verdict(Reason reason, OptionalDouble each, List<Book> books) {}

    static String roman(int level) {
        return level > 0 && level < ROMAN.size() ? ROMAN.get(level) : Integer.toString(level);
    }

    static String coins(double value) {
        return FishingProfit.compact(Math.round(value));
    }

    private static String normalize(String name) {
        var result = new StringBuilder();
        for (char c : name.toLowerCase(Locale.ROOT).toCharArray()) {
            if (c >= 'a' && c <= 'z' || c >= '0' && c <= '9') result.append(c);
        }
        return result.toString();
    }

    private static int level(String token) {
        int numeral = ROMAN.indexOf(token);
        if (numeral > 0) return numeral;
        if (token.isEmpty() || !token.chars().allMatch(Character::isDigit)) return 0;
        try {
            return Integer.parseInt(token);
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    static List<Entry> parse(String text) {
        var result = new ArrayList<Entry>();
        for (String raw : text.split(",")) {
            String name = raw.strip().toUpperCase(Locale.ROOT);
            boolean key = name.startsWith("ENCHANTMENT_");
            if (key) name = name.substring("ENCHANTMENT_".length());
            int split = name.lastIndexOf(key ? '_' : ' ');
            OptionalInt number = OptionalInt.empty();
            if (split >= 0) {
                String token = name.substring(split + 1);
                int n = level(token);
                if (n > 0 && (key ? Character.isDigit(token.charAt(0)) : n <= 10)) {
                    number = OptionalInt.of(n);
                    name = name.substring(0, split);
                }
            }
            var entry = new Entry(name, number);
            if (!entry.name.isEmpty()) result.add(entry);
        }
        return List.copyOf(result);
    }

    private static Optional<Book> lore(SkyblockItem item) {
        for (String line : item.lore()) {
            if (line.isBlank()) break;
            var match = JunkBookPatterns.ENCHANT.compiled().matcher(line.strip());
            if (match.matches()) {
                int n = level(match.group("level"));
                if (n > 0) return Optional.of(new Book("", n, match.group("name") + " " + roman(n), ""));
            }
        }
        return Optional.empty();
    }

    private static String title(String id) {
        var words = new StringJoiner(" ");
        for (String word : id.split("_")) {
            if (!word.isEmpty()) words.add(Character.toUpperCase(word.charAt(0)) + word.substring(1));
        }
        return words.toString();
    }

    static List<Book> books(SkyblockItem item) {
        if (!item.id().equals("ENCHANTED_BOOK")) return List.of();
        var data = item.enchantments();
        if (data.isEmpty()) return lore(item).stream().toList();
        var result = new ArrayList<Book>();
        data.forEach((raw, n) -> {
            if (raw.isBlank() || n <= 0) return;
            String id = raw.toLowerCase(Locale.ROOT);
            String name = title(id) + " " + roman(n);
            if (data.size() == 1) name = lore(item).filter(b -> b.level == n).map(Book::name).orElse(name);
            result.add(new Book(id, n, name, "ENCHANTMENT_" + id.toUpperCase(Locale.ROOT) + "_" + n));
        });
        result.sort(Comparator.comparing(Book::id));
        return List.copyOf(result);
    }

    static boolean listed(Book book, List<Entry> entries) {
        String id = normalize(book.id);
        String shortId = book.id.startsWith("ultimate_") ? normalize(book.id.substring(9)) : id;
        String display = normalize(book.name.substring(0, book.name.lastIndexOf(' ')));
        return entries.stream().anyMatch(e -> e.level.orElse(book.level) == book.level
                && (e.name.equals(id) || e.name.equals(shortId) || e.name.equals(display)));
    }

    /** What a stack and the player's lists say, whatever it costs today. Without books it is never junk. */
    record Sorted(List<Book> books, boolean named) {
        static final Sorted NEVER = new Sorted(List.of(), false);
    }

    static Sorted sort(SkyblockItem item, List<Entry> junk, List<Entry> keep, long maxValue) {
        var books = books(item);
        if (books.isEmpty() || books.stream().anyMatch(b -> listed(b, keep))) return Sorted.NEVER;
        boolean named = books.stream().allMatch(b -> listed(b, junk));
        return named || maxValue > 0 ? new Sorted(books, named) : Sorted.NEVER;
    }

    static Optional<Verdict> judge(SkyblockItem item, List<Entry> junk, List<Entry> keep, long maxValue,
                                   Function<String, OptionalDouble> price) {
        return judge(sort(item, junk, keep, maxValue), maxValue, price);
    }

    static Optional<Verdict> judge(Sorted sorted, long maxValue, Function<String, OptionalDouble> price) {
        var books = sorted.books();
        if (books.isEmpty()) return Optional.empty();
        boolean named = sorted.named();
        double total = 0;
        for (Book book : books) {
            var part = book.priceKey.isEmpty() ? OptionalDouble.empty() : price.apply(book.priceKey);
            if (part.isEmpty()) {
                return named ? Optional.of(new Verdict(Reason.LISTED, OptionalDouble.empty(), books)) : Optional.empty();
            }
            total += part.getAsDouble();
        }
        if (!named && total >= maxValue) return Optional.empty();
        return Optional.of(new Verdict(named ? Reason.LISTED : Reason.CHEAP, OptionalDouble.of(total), books));
    }
}
