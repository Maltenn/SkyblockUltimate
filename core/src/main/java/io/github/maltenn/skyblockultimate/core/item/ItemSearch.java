package io.github.maltenn.skyblockultimate.core.item;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.OptionalDouble;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The inventory search query. Words must all appear in the item's name, lore, SkyBlock id or
 * reforge, in any order and case ({@code hyperion 5}, {@code legendary sword}); a word starting
 * with {@code -} must not ({@code -cake}). A price filter compares the stack's value:
 * {@code >1m}, {@code <500k}, {@code >=2.5b}. An empty query matches everything.
 */
public final class ItemSearch implements io.github.maltenn.skyblockultimate.api.item.MenuSearch {
    @Override public String query() { return text; }
    @Override public ItemSearch forQuery(String words) { return parse(words); }

    @Override
    public boolean matches(String name, java.util.Optional<String> skyblockId, List<String> lore, OptionalDouble value) {
        for (PriceFilter filter : prices) {
            if (value.isEmpty() || !filter.test(value.getAsDouble())) return false;
        }
        if (include.isEmpty() && exclude.isEmpty()) return true;
        String id = skyblockId.orElse("");
        String haystack = COLOR.matcher(name + "\n" + String.join("\n", lore) + "\n" + id + "\n"
                + id.replace('_', ' ')).replaceAll("").toLowerCase(Locale.ROOT);
        return include.stream().allMatch(haystack::contains) && exclude.stream().noneMatch(haystack::contains);
    }

    private static final Pattern PRICE = Pattern.compile("([<>]=?)(\\d+(?:\\.\\d+)?)([kmb]?)");
    private static final Pattern COLOR = Pattern.compile("§.");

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

    private final String text;
    private final List<String> include = new ArrayList<>();
    private final List<String> exclude = new ArrayList<>();
    private final List<PriceFilter> prices = new ArrayList<>();

    private ItemSearch(String text) {
        this.text = text;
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
                include.add(word);
            }
        }
    }

    public static ItemSearch parse(String text) {
        return new ItemSearch(text == null ? "" : text.strip());
    }

    public String text() {
        return text;
    }

    public boolean isEmpty() {
        return include.isEmpty() && exclude.isEmpty() && prices.isEmpty();
    }

    /**
     * @param value the value of one item, for price filters (multiplied by the stack count here)
     */
    public boolean matches(SkyblockItem item, Function<SkyblockItem, OptionalDouble> value) {
        if (isEmpty()) {
            return true;
        }
        String haystack = haystack(item);
        for (String word : include) {
            if (!haystack.contains(word)) {
                return false;
            }
        }
        for (String word : exclude) {
            if (haystack.contains(word)) {
                return false;
            }
        }
        if (!prices.isEmpty()) {
            OptionalDouble each = value.apply(item);
            if (each.isEmpty()) {
                return false;
            }
            double total = each.getAsDouble() * Math.max(1, item.count());
            for (PriceFilter filter : prices) {
                if (!filter.test(total)) {
                    return false;
                }
            }
        }
        return true;
    }

    /** For a plain item (no SkyBlock data): only words can match, against its name and lore. */
    public boolean matchesPlain(String name, List<String> lore) {
        if (isEmpty()) {
            return true;
        }
        if (!prices.isEmpty()) {
            return false;
        }
        String haystack = (COLOR.matcher(name + "\n" + String.join("\n", lore)).replaceAll(""))
                .toLowerCase(Locale.ROOT);
        return include.stream().allMatch(haystack::contains) && exclude.stream().noneMatch(haystack::contains);
    }

    private static String haystack(SkyblockItem item) {
        StringBuilder out = new StringBuilder(item.name()).append('\n');
        for (String line : item.lore()) {
            out.append(line).append('\n');
        }
        out.append(item.id().replace('_', ' ')).append('\n').append(item.id()).append('\n');
        item.reforge().ifPresent(r -> out.append(r).append('\n'));
        return COLOR.matcher(out).replaceAll("").toLowerCase(Locale.ROOT);
    }
}
