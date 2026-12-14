package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * The SkyBlock tab list split into widgets.
 *
 * @param players the names in the {@code Players} columns, as shown (with level and rank)
 * @param widgets every widget in display order
 * @param footer the footer below the list, where Hypixel shows active effects and the cookie buff
 */
@Experimental
public record TabList(List<String> players, List<TabWidget> widgets, List<String> footer) {
    public static final TabList EMPTY = new TabList(List.of(), List.of(), List.of());

    public TabList {
        players = List.copyOf(players);
        widgets = List.copyOf(widgets);
        footer = List.copyOf(footer);
    }

    /** The first widget with this name, ignoring case, for example {@code widget("Commissions")}. */
    public Optional<TabWidget> widget(String name) {
        Objects.requireNonNull(name);
        for (TabWidget widget : widgets) {
            if (widget.name().equalsIgnoreCase(name)) {
                return Optional.of(widget);
            }
        }
        return Optional.empty();
    }
}
