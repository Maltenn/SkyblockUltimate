package io.github.maltenn.skyblockultimate.core.item;

import io.github.maltenn.skyblockultimate.api.item.MenuSearch;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.OptionalDouble;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The inventory search query, in the box over a menu and in remembered storage. Words must all appear in the item's name, lore, SkyBlock id or
 * reforge, in any order and case ({@code hyperion 5}, {@code legendary sword}); a word starting
 * with {@code -} must not ({@code -cake}). A price filter compares the stack's value:
 * {@code >1m}, {@code <500k}, {@code >=2.5b}. An empty query matches everything.
 *
 * <p>Initials of three letters or more stand for a name ({@code aotv}, {@code hpb}). A number after a
 * word is that word's level, written either way: {@code sharpness 7} and {@code sharp vii} find
 * Sharpness VII but not Sharpness VI. Where the word has no level, the number may be anywhere.
 */
public final class ItemSearch implements MenuSearch.Filter {
    private static final Pattern PRICE = Pattern.compile("([<>]=?)(\\d+(?:\\.\\d+)?)([kmb]?)");

    private record PriceFilter(String op, double amount) {
        boolean test(double value) {
            return switch (op) {
                case ">" -> value > amount;
                case ">=" -> value >= amount;
                case "<" -> value < amount;
                default -> value <= amount;
            };
        }
    }

    private static final UnaryOperator<String> NO_TAGS = id -> "";

    private final String text;
    /** The player's own words for an item id. */
    private final UnaryOperator<String> tags;
    private final List<Word> include = new ArrayList<>();
    private final List<String> exclude = new ArrayList<>();
    private final List<PriceFilter> prices = new ArrayList<>();

    /**
     * One word that must be there.
     *
     * @param levelled finds the word before this one with its level, or null when this is no level
     * @param start finds this Roman numeral where a word starts, null for digits
     */
    private record Word(String text, int level, Pattern levelled, Pattern start) {
        static Word of(String text, String before) {
            int level = before.length() < 3 ? 0 : level(text);
            if (level == 0) return new Word(text, 0, null, null);
            return new Word(text, level,
                    Pattern.compile(Pattern.quote(before) + "[a-z']* ([0-9]{1,2}|[ivxl]{1,7})(?![a-z0-9]|[,.][0-9])"),
                    Character.isDigit(text.charAt(0)) ? null : Pattern.compile("\\b" + text));
        }

        boolean in(SearchText item) {
            if (levelled == null) return item.all.contains(text) || item.initials(text);
            boolean other = false;
            Matcher found = levelled.matcher(item.all);
            while (found.find()) {
                if (level(found.group(1)) == level) return true;
                other = true;
            }
            // "fire v" may be on its way to Fire Veil.
            if (start != null) return start.matcher(other ? item.names : item.all).find();
            return !other && item.all.contains(text);
        }

        /** 1 to 99 in digits or Roman numerals, else 0. */
        static int level(String word) {
            if (word.length() <= 2 && word.chars().allMatch(c -> c >= '0' && c <= '9')) return Integer.parseInt(word);
            int total = 0;
            int before = 0;
            for (int i = word.length() - 1; i >= 0; i--) {
                int digit = switch (word.charAt(i)) {
                    case 'i' -> 1;
                    case 'v' -> 5;
                    case 'x' -> 10;
                    case 'l' -> 50;
                    default -> 0;
                };
                if (digit == 0) return 0;
                total += digit < before ? -digit : digit;
                before = Math.max(before, digit);
            }
            return total;
        }
    }

    private ItemSearch(String text, UnaryOperator<String> tags) {
        this.text = text;
        this.tags = tags;
        String before = "";
        for (String word : text.toLowerCase(Locale.ROOT).split("\\s+")) {
            if (word.isEmpty()) {
                continue;
            }
            Matcher price = PRICE.matcher(word);
            if (price.matches()) {
                double scale = switch (price.group(3)) {
                    case "k" -> 1e3;
                    case "m" -> 1e6;
                    case "b" -> 1e9;
                    default -> 1;
                };
                prices.add(new PriceFilter(price.group(1), Double.parseDouble(price.group(2)) * scale));
            } else if (word.length() > 1 && word.startsWith("-")) {
                exclude.add(word.substring(1));
            } else {
                Word next = Word.of(word, before);
                include.add(next);
                before = next.level == 0 ? word : "";
                continue;
            }
            before = "";
        }
    }

    public static ItemSearch parse(String text) {
        return parse(text, NO_TAGS);
    }

    /** @param tags words the player gave an item id, both in lower case; an empty text for none */
    public static ItemSearch parse(String text, UnaryOperator<String> tags) {
        return new ItemSearch(text == null ? "" : text.strip(), tags);
    }

    private boolean tagged(SearchText item, String word) {
        if (item.id().isEmpty()) return false;
        String words = tags.apply(item.id());
        return words != null && !words.isEmpty() && words.contains(word);
    }

    public String text() {
        return text;
    }

    @Override
    public boolean isEmpty() {
        return include.isEmpty() && exclude.isEmpty() && prices.isEmpty();
    }

    @Override
    public boolean matches(MenuSearch.Text item, Supplier<OptionalDouble> worth) {
        var found = (SearchText) item;
        for (Word word : include) {
            if (!word.in(found) && !tagged(found, word.text)) {
                return false;
            }
        }
        for (String word : exclude) {
            if (found.all.contains(word) || tagged(found, word)) {
                return false;
            }
        }
        if (!prices.isEmpty()) {
            OptionalDouble total = worth.get();
            if (total.isEmpty()) {
                return false;
            }
            for (PriceFilter filter : prices) {
                if (!filter.test(total.getAsDouble())) {
                    return false;
                }
            }
        }
        return true;
    }

    @Override
    public boolean names(MenuSearch.Text item) {
        var found = (SearchText) item;
        return include.stream().allMatch(word -> found.names.contains(word.text) || found.initials(word.text)
                || tagged(found, word.text));
    }

    /**
     * @param value the value of one item, for price filters (multiplied by the stack count here)
     */
    public boolean matches(SkyblockItem item, Function<SkyblockItem, OptionalDouble> value) {
        return isEmpty() || matches(SearchText.of(item), () -> {
            OptionalDouble each = value.apply(item);
            return each.isEmpty() ? each : OptionalDouble.of(each.getAsDouble() * Math.max(1, item.count()));
        });
    }

    /** For a plain item (no SkyBlock data): only words can match, against its name and lore. */
    public boolean matchesPlain(String name, List<String> lore) {
        return isEmpty() || matches(new SearchText(name, "", lore), OptionalDouble::empty);
    }
}
