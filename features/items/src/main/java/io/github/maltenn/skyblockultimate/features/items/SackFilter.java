package io.github.maltenn.skyblockultimate.features.items;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BiPredicate;
import java.util.regex.Pattern;

final class SackFilter {
    private static final Pattern VALUE = Pattern.compile("([<>]=?)([0-9]+(?:\\.[0-9]+)?)([kmb]?)");
    private final List<BiPredicate<SackBook.Entry, Double>> tests = new ArrayList<>();

    SackFilter(String filter) {
        for (String term : filter.toLowerCase(Locale.ROOT).split("\\s+")) {
            if (term.isEmpty()) continue;
            var comparison = VALUE.matcher(term);
            if (term.equals("full")) tests.add((e, v) -> SackBook.full(e));
            else if (term.startsWith("sack:")) {
                String sack = term.substring(5);
                tests.add((e, v) -> {
                    String slug = e.slug();
                    for (String size : List.of("small_", "medium_", "large_")) {
                        if (slug.startsWith(size)) slug = slug.substring(size.length());
                    }
                    return e.slug().equals(sack) || slug.equals(sack) || slug.equals(sack + "_sack");
                });
            } else if (comparison.matches()) {
                String op = comparison.group(1);
                double threshold = Double.parseDouble(comparison.group(2)) * switch (comparison.group(3)) {
                    case "k" -> 1e3;
                    case "m" -> 1e6;
                    case "b" -> 1e9;
                    default -> 1;
                };
                tests.add((e, v) -> switch (op) {
                    case ">" -> v > threshold;
                    case ">=" -> v >= threshold;
                    case "<" -> v < threshold;
                    default -> v <= threshold;
                });
            } else {
                boolean exclude = term.startsWith("-");
                String word = exclude ? term.substring(1) : term;
                tests.add((e, v) -> exclude != (e.name() + " " + e.key()).toLowerCase(Locale.ROOT).contains(word));
            }
        }
    }

    boolean matches(SackBook.Entry entry, double value) {
        for (var test : tests) if (!test.test(entry, value)) return false;
        return true;
    }
}
