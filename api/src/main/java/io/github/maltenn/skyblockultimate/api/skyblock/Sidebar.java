package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.List;
import java.util.Objects;

/**
 * The SkyBlock sidebar as plain, cleaned text.
 *
 * @param title the title, usually {@code SKYBLOCK}
 * @param lines every line, top to bottom, without colour codes and filler characters
 * @param sections the lines split at blank lines, blank lines left out; Hypixel groups related
 *     lines (date and area, currencies, objective, event) this way
 * @param unparsed lines no built-in reader recognised, for the debug report
 */
@Experimental
public record Sidebar(String title, List<String> lines, List<List<String>> sections, List<String> unparsed) {
    public static final Sidebar EMPTY = new Sidebar("", List.of(), List.of(), List.of());

    public Sidebar {
        Objects.requireNonNull(title, "title");
        lines = List.copyOf(lines);
        sections = sections.stream().map(List::copyOf).toList();
        unparsed = List.copyOf(unparsed);
    }
}
