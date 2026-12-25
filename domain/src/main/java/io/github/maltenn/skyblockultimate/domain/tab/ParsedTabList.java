package io.github.maltenn.skyblockultimate.domain.tab;

import io.github.maltenn.skyblockultimate.api.skyblock.TabList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** What one tab list said. Each value is empty when the tab list did not show it this time. */
public record ParsedTabList(
        TabList tabList,
        List<String> unknownWidgets,
        Optional<String> area,
        Optional<String> profile,
        Optional<Long> skyblockLevel,
        Optional<Long> gems,
        Optional<Long> fairySouls,
        Optional<String> bank,
        Optional<String> personalBank) {
    public ParsedTabList {
        Objects.requireNonNull(tabList, "tabList");
        unknownWidgets = List.copyOf(unknownWidgets);
    }
}
