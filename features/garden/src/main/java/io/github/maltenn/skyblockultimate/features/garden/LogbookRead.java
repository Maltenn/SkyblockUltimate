package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import java.util.*;

record LogbookRead(int page, int pages, List<Entry> entries) {
    record Entry(int slot, String name, long visited, long accepted) {}

    static Optional<LogbookRead> read(Menu menu) {
        var title = VisitorLogPatterns.TITLE.compiled().matcher(menu.title());
        if (!title.matches()) return Optional.empty();
        try {
            int page = title.group("page") == null ? 1 : Integer.parseInt(title.group("page"));
            int pages = title.group("pages") == null ? 1 : Integer.parseInt(title.group("pages"));
            if (page < 1 || page > pages) return Optional.empty();
            List<Entry> entries = new ArrayList<>();
            for (var item : menu.items()) {
                long visited = -1;
                long accepted = -1;
                for (String line : item.lore()) {
                    var visits = VisitorLogPatterns.VISITED.compiled().matcher(line.strip());
                    if (visits.matches()) visited = Long.parseLong(visits.group("count").replace(",", ""));
                    var count = VisitorWorldPatterns.OFFERS_ACCEPTED.compiled().matcher(line.strip());
                    if (!count.matches()) count = VisitorLogPatterns.COUNT.compiled().matcher(line.strip());
                    if (count.matches()) accepted = Long.parseLong(count.group("count").replace(",", ""));
                }
                String name = GardenTab.name(item.name());
                if (visited >= 0 && accepted >= 0 && !name.isEmpty()) {
                    entries.add(new Entry(item.slot(), name, visited, accepted));
                }
            }
            return Optional.of(new LogbookRead(page, pages, List.copyOf(entries)));
        } catch (NumberFormatException ignored) {
            return Optional.empty();
        }
    }
}
