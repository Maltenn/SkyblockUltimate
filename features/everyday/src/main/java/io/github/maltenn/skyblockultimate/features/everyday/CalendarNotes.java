package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.item.Tooltips.MenuLine;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Tooltip lines on the calendar pages, worked out when a page changes and only looked up while drawing. */
final class CalendarNotes {
    @FunctionalInterface
    interface Writer {
        List<MenuLine> lines(Menu menu, MenuItem item);
    }

    private Menu page;
    private Map<Integer, List<MenuLine>> notes = Map.of();

    private CalendarNotes() {}

    static void add(FeatureContext context, Writer writer) {
        var self = new CalendarNotes();
        context.on(MenuChanged.class, change -> self.read(change.menu().orElse(null), writer));
        context.own(context.service(Tooltips.class).addMenu(context.featureId(), (menu, item) ->
                self.page == menu ? self.notes.getOrDefault(item.slot(), List.of()) : List.of()));
    }

    private void read(Menu menu, Writer writer) {
        page = null;
        notes = Map.of();
        if (menu == null || !(menu.type().equals("calendar") || menu.type().equals("calendar_month"))) return;
        var found = new HashMap<Integer, List<MenuLine>>();
        for (var item : menu.items()) {
            var lines = item.lore().isEmpty() ? List.<MenuLine>of() : writer.lines(menu, item);
            if (!lines.isEmpty()) found.put(item.slot(), lines);
        }
        page = menu;
        notes = found;
    }
}
