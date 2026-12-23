package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import java.util.*;

record LogbookRead(int page, int pages, List<Entry> entries) {
    record Entry(int slot, String name, long visited, long accepted) {}

    private static final TitleMatch LOGBOOK = new TitleMatch(VisitorLogPatterns.TITLE);

    static Optional<LogbookRead> read(Menu menu) {
        if (!LOGBOOK.test(menu.title())) return Optional.empty();
        var title = VisitorLogPatterns.TITLE.compiled().matcher(menu.title());
        if (!title.matches()) return Optional.empty();
        try {
            int page = title.group("page") == null ? 1 : Integer.parseInt(title.group("page"));
            int pages = title.group("pages") == null ? 1 : Integer.parseInt(title.group("pages"));
            if (page < 1 || page > pages) return Optional.empty();
            List<Entry> entries = new ArrayList<>();
            var visits = VisitorLogPatterns.VISITED.compiled().matcher("");
            var offers = VisitorWorldPatterns.OFFERS_ACCEPTED.compiled().matcher("");
            var alternate = VisitorLogPatterns.COUNT.compiled().matcher("");
            for (var item : menu.items()) {
                long visited = -1;
                long accepted = -1;
                for (String line : item.lore()) {
                    String text = line.strip();
                    if (visits.reset(text).matches()) visited = Long.parseLong(visits.group("count").replace(",", ""));
                    if (offers.reset(text).matches()) {
                        accepted = Long.parseLong(offers.group("count").replace(",", ""));
                    } else if (alternate.reset(text).matches()) {
                        accepted = Long.parseLong(alternate.group("count").replace(",", ""));
                    }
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
