package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips.MenuLine;
import io.github.maltenn.skyblockultimate.api.skyblock.Election.Snapshot;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.ArrayList;
import java.util.List;

/**
 * The minister and the one perk they bring, under the mayor in Calendar and Events: the game lists only the
 * mayor's perks there (live recordings of 2026-12-14 and 2026-12-17, "Mayor Marina" and "Mayor Cole").
 */
final class MinisterNote {
    private static final int WIDTH = 36;
    private static final int MAX_LINES = 8;

    private MinisterNote() {}

    static List<MenuLine> lines(Menu menu, MenuItem icon, Snapshot election) {
        if (election == null || election.minister().isEmpty() || !menu.type().equals("calendar")
                || !icon.name().equalsIgnoreCase("Mayor " + election.name())) return List.of();
        // Should the game ever name the minister itself, ours would only repeat it.
        var minister = election.minister().get();
        String title = "Minister " + minister.name();
        if (menu.items().stream().anyMatch(item -> item.name().contains(title))
                || icon.lore().stream().anyMatch(line -> line.contains(title))) return List.of();
        var lines = new ArrayList<TooltipLine>();
        lines.add(new TooltipLine("", TooltipLine.GRAY));
        lines.add(new TooltipLine(title, TooltipLine.GREEN));
        lines.add(new TooltipLine(EverydayText.clean(minister.perk().name()), TooltipLine.YELLOW));
        wrap(EverydayText.clean(minister.perk().description())).forEach(text ->
                lines.add(new TooltipLine(text, TooltipLine.GRAY)));
        int after = icon.lore().size() - 1;
        return lines.stream().map(line -> new MenuLine(after, line)).toList();
    }

    static List<String> wrap(String text) {
        var lines = new ArrayList<String>();
        var line = new StringBuilder();
        for (String word : text.strip().split("\\s+")) {
            if (!line.isEmpty() && line.length() + 1 + word.length() > WIDTH) {
                if (lines.size() == MAX_LINES - 1) {
                    lines.add(line + "...");
                    return lines;
                }
                lines.add(line.toString());
                line.setLength(0);
            }
            if (!line.isEmpty()) line.append(' ');
            line.append(word);
        }
        if (!line.isEmpty()) lines.add(line.toString());
        return lines;
    }
}
