package io.github.maltenn.skyblockultimate.features.everyday;

import static io.github.maltenn.skyblockultimate.features.everyday.HoppityCollectionPatterns.*;

import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.ArrayList;
import java.util.List;

/** @param page of the collection, 0 for the factory menu */
record RabbitMenuRead(Summary summary, List<Head> heads, int page, int pages) {
    record Summary(long found, long total, double percent, Long rate, Double multiplier) {}
    record Head(String name, Rarity rarity, boolean found, Long duplicates, Tie tie) {}
    /**
     * The islands a rabbit is tied to, each null without such a tie.
     *
     * @param eggs the island whose unique eggs it asks for, with how many are found and needed
     */
    record Tie(String resident, String hotspot, String eggs, long found, long needed) {}

    static boolean factory(Menu menu) {
        return menu.type().equals("chocolate_factory") || MILESTONES.compiled().matcher(menu.title()).matches();
    }

    static boolean collection(Menu menu) {
        return COLLECTION_TITLE.compiled().matcher(menu.title()).matches();
    }

    static RabbitMenuRead read(Menu menu) {
        var title = COLLECTION_TITLE.compiled().matcher(menu.title());
        boolean page = title.matches();
        if (!page && !menu.type().equals("chocolate_factory")) return null;
        Summary summary = null;
        List<Head> heads = new ArrayList<>();
        for (MenuItem item : menu.items()) {
            if (item.name().equals("Hoppity's Collection")) summary = summary(item);
            else if (page && rabbit(item.itemId())) {
                Head head = head(item);
                if (head != null) heads.add(head);
            }
        }
        boolean numbered = page && title.group("page") != null;
        return new RabbitMenuRead(summary, heads, numbered ? (int) number(title.group("page")) : page ? 1 : 0,
                numbered ? (int) number(title.group("pages")) : page ? 1 : 0);
    }

    /** A found rabbit is a head and a missing one a dye. Source: SkyHanni HoppityCollectionStats.kt missingRabbitStackNeedsFix */
    private static boolean rabbit(String itemId) {
        return itemId.equals("minecraft:player_head") || itemId.endsWith("_dye");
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
        return new Head(item.name(), rarity, !missing, missing ? Long.valueOf(0) : duplicates, missing ? tie(item.lore()) : null);
    }

    private static Tie tie(List<String> lore) {
        String resident = null, hotspot = null, eggs = null;
        long found = 0, needed = 0;
        for (int i = 0; i < lore.size(); i++) {
            var home = RESIDENT.compiled().matcher(lore.get(i));
            var spot = HOTSPOT.compiled().matcher(lore.get(i));
            var open = REQUIREMENT.compiled().matcher(lore.get(i));
            if (home.matches()) resident = home.group("island");
            else if (spot.matches()) hotspot = spot.group("island");
            else if (open.matches()) {
                // What it asks for follows, wrapped over lines up to an empty one.
                var text = new StringBuilder();
                while (i + 1 < lore.size() && !lore.get(i + 1).isBlank()) text.append(lore.get(++i).strip()).append(' ');
                var place = EGG_LOCATIONS.compiled().matcher(text.toString().strip());
                if (!place.matches()) continue;
                eggs = place.group("island");
                found = number(open.group("found"));
                needed = number(open.group("needed"));
            }
        }
        return resident == null && hotspot == null && eggs == null ? null : new Tie(resident, hotspot, eggs, found, needed);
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
