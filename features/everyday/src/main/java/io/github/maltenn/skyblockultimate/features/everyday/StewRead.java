package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.StewPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * The Witches Stew menu.
 *
 * @param open stews not eaten yet, the ready ones included
 * @param needs ingredients of all open stews together, by name
 * @param unread requirement lines without a readable amount, as they stand in the lore
 */
record StewRead(int eaten, int ready, int open, Map<String, Long> needs, List<String> unread) {
    enum Status { EATEN, READY, OPEN }

    static StewRead read(Menu menu, SkyblockState game) {
        int eaten = 0;
        int ready = 0;
        int open = 0;
        var needs = new TreeMap<String, Long>(String.CASE_INSENSITIVE_ORDER);
        var unread = new ArrayList<String>();
        for (var item : menu.items()) {
            var status = status(item, game).orElse(null);
            if (status == null) continue;
            if (status == Status.EATEN) {
                eaten++;
                continue;
            }
            open++;
            if (status == Status.READY) ready++;
            ingredients(item.lore(), game, needs, unread);
        }
        return new StewRead(eaten, ready, open, needs, unread);
    }

    /** Empty for anything that is not a stew, such as a pane or a button. */
    static Optional<Status> status(MenuItem item, SkyblockState game) {
        if (!item.itemId().equals("minecraft:player_head")) return Optional.empty();
        var lore = item.lore();
        int last = last(lore);
        if (last < 0) return Optional.empty();
        String line = lore.get(last).strip();
        if (matches(game, StewPatterns.EATEN, line)) return Optional.of(Status.EATEN);
        if (matches(game, StewPatterns.READY, line)) return Optional.of(Status.READY);
        for (String text : lore) {
            if (matches(game, StewPatterns.REQUIRES, text.strip())) return Optional.of(Status.OPEN);
        }
        return Optional.empty();
    }

    private static void ingredients(List<String> lore, SkyblockState game, Map<String, Long> needs, List<String> unread) {
        int from = 0;
        while (from < lore.size() && !matches(game, StewPatterns.REQUIRES, lore.get(from).strip())) from++;
        int last = last(lore);
        boolean any = false;
        for (int i = from + 1; i <= last; i++) {
            String line = lore.get(i).strip();
            if (line.isEmpty() || matches(game, StewPatterns.READY, line)) break;
            var match = game.compiled(StewPatterns.ITEM).matcher(line);
            // Longer amounts are no real need and could overflow the sum.
            if (match.matches() && match.group("amount").length() <= 15) {
                needs.merge(match.group("item"), Long.parseLong(match.group("amount").replace(",", "")), Long::sum);
                any = true;
            } else if (i < last || !any) {
                unread.add(line);
            } // else the status line, whose words for "not enough" are not known
        }
        if (from > last) unread.add("Unread stew");
    }

    private static int last(List<String> lore) {
        int last = lore.size() - 1;
        while (last >= 0 && lore.get(last).isBlank()) last--;
        return last;
    }

    private static boolean matches(SkyblockState game, TextPattern pattern, String line) {
        return game.compiled(pattern).matcher(line).matches();
    }
}
