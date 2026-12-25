package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * The SkyBlock sidebar as plain, cleaned text.
 *
 * @param title the title, usually {@code SKYBLOCK}
 * @param lines every line, top to bottom, without colour codes and filler characters
 * @param sections the lines split at blank lines, blank lines left out; Hypixel groups related
 *     lines (date and area, currencies, objective, event) this way
 * @param unparsed lines no built-in reader recognised, for the debug report
 * @param barPercent coloured segment bars by zero-based line index, absent when colour is unknown
 * @param symbolColors for lines that end in a row of one repeated symbol, such as {@code Effigies: ⧯⧯⧯}: the legacy colour of
 *     each symbol, 0 to 15, by zero-based line index; absent when a colour is unknown
 * @param kinds what each line is, one per line, in words that stay the same while its numbers change:
 *     {@code purse}, {@code objective} for that heading and every line under it, or the line's own label
 *     as an id ({@code north_stars}). Empty for a blank line
 */
@Experimental
public record Sidebar(String title, List<String> lines, List<List<String>> sections, List<String> unparsed,
                      Map<Integer, Integer> barPercent, Map<Integer, List<Integer>> symbolColors, List<String> kinds) {
    public Sidebar(String title, List<String> lines, List<List<String>> sections, List<String> unparsed) {
        this(title, lines, sections, unparsed, Map.of(), Map.of(), List.of());
    }

    public static final Sidebar EMPTY = new Sidebar("", List.of(), List.of(), List.of());

    public Sidebar {
        Objects.requireNonNull(title, "title");
        lines = List.copyOf(lines);
        sections = sections.stream().map(List::copyOf).toList();
        unparsed = List.copyOf(unparsed);
        barPercent = Map.copyOf(barPercent);
        symbolColors = Map.copyOf(symbolColors);
        kinds = List.copyOf(kinds);
    }
}
