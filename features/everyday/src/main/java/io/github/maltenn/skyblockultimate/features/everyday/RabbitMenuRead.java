package io.github.maltenn.skyblockultimate.features.everyday;

import static io.github.maltenn.skyblockultimate.features.everyday.HoppityCollectionPatterns.*;

import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.ArrayList;
import java.util.List;

record RabbitMenuRead(Summary summary, List<Head> heads) {
    record Summary(long found, long total, double percent, Long rate, Double multiplier) {}
    record Head(String name, Rarity rarity, boolean found, Long duplicates) {}

    static boolean factory(Menu menu) {
        return menu.type().equals("chocolate_factory") || MILESTONES.compiled().matcher(menu.title()).matches();
    }

    static RabbitMenuRead read(Menu menu) {
        boolean page = COLLECTION_TITLE.compiled().matcher(menu.title()).matches();
        if (!page && !menu.type().equals("chocolate_factory")) return null;
        Summary summary = null;
        List<Head> heads = new ArrayList<>();
        for (MenuItem item : menu.items()) {
            if (item.name().equals("Hoppity's Collection")) summary = summary(item);
            else if (page && item.itemId().equals("minecraft:player_head")) {
                Head head = head(item);
                if (head != null) heads.add(head);
            }
        }
        return new RabbitMenuRead(summary, heads);
    }

    private static Head head(MenuItem item) {
        if (item.name().isBlank() || item.name().equals("Go Back") || item.name().equals("Close")) return null;
        Long duplicates = null;
        boolean missing = false;
        Rarity rarity = null;
        for (String line : item.lore()) {
            var count = DUPLICATES.compiled().matcher(line);
            if (count.matches()) duplicates = number(count.group("count"));
            if (NOT_FOUND.compiled().matcher(line).matches()) missing = true;
        }
        if (!item.lore().isEmpty()) {
            var last = RARITY.compiled().matcher(item.lore().getLast());
            if (last.matches()) rarity = Rarity.parse(last.group("rarity")).orElse(null);
        }
        if (!missing && duplicates == null && rarity == null) return null;
        return new Head(item.name(), rarity, !missing, missing ? Long.valueOf(0) : duplicates);
    }

    private static long number(String text) {
        return Long.parseLong(text.replace(",", ""));
    }

    private static Summary summary(MenuItem item) {
        long found = 0, total = 0;
        Long rate = null;
        Double multiplier = null, shown = null;
        for (String line : item.lore()) {
            var progress = PROGRESS.compiled().matcher(line);
            var percent = FOUND_PERCENT.compiled().matcher(line);
            var boost = BOOST.compiled().matcher(line);
            if (progress.matches()) {
                found = number(progress.group("found"));
                total = number(progress.group("total"));
            } else if (percent.matches()) shown = Double.valueOf(percent.group("percent"));
            else if (boost.matches()) {
                if (boost.group("rate") != null) rate = number(boost.group("rate"));
                else multiplier = Double.valueOf(boost.group("factor"));
            }
        }
        if (total == 0 || found > total) return null;
        double ratio = 100.0 * found / total;
        return new Summary(found, total, shown != null && Math.abs(shown - ratio) < 0.1 ? shown : ratio,
                rate, multiplier);
    }
}
