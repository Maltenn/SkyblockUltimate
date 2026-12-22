package io.github.maltenn.skyblockultimate.features.foraging;

import static io.github.maltenn.skyblockultimate.features.foraging.AttributePatterns.*;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.features.foraging.ShardLevels.Rarity;
import java.util.*;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

record AttributeRead(Function<TextPattern, Pattern> compiled) {
    enum Advanced { ON, OFF, LOCKED, UNKNOWN }
    record Total(int have, int all) {}
    record Page(int page, int pages, boolean filtered, Advanced advanced, Optional<Total> found,
                Optional<Total> maxed, Optional<Total> xp, List<AttributeEntry> entries, int skipped) {}

    private Matcher match(TextPattern pattern, String text) {
        return compiled.apply(pattern).matcher(text.strip());
    }

    private static int number(String value) {
        if (value == null) return 1;
        long n = Long.parseLong(value.replace(",", ""));
        return n > Integer.MAX_VALUE ? -1 : (int) n;
    }

    Optional<Page> page(Menu menu) {
        var title = match(TITLE, menu.title());
        if (!title.matches()) return Optional.empty();
        int page = number(title.group("page")), pages = number(title.group("pages"));
        if (page > pages) return Optional.empty();
        var totals = new HashMap<String, Total>();
        var entries = new ArrayList<AttributeEntry>();
        int skipped = 0;
        boolean filtered = false;
        Advanced advanced = Advanced.UNKNOWN;
        for (var item : menu.items()) {
            if (item.slot() >= menu.slots() || item.itemId().endsWith("_pane")) continue;
            lines: for (String line : item.lore()) {
                switch (item.name()) {
                    case "Attribute Menu" -> {
                        var summary = match(SUMMARY, line);
                        if (summary.matches()) {
                            int have = number(summary.group("have")), all = number(summary.group("all"));
                            if (have <= all) totals.put(summary.group("what"), new Total(have, all));
                        }
                    }
                    case "Search" -> filtered |= match(BoxPatterns.SEARCH, line).matches();
                    case "Filter" -> {
                        var choice = match(FILTER, line);
                        filtered |= choice.matches() && !"None".equals(choice.group("option"));
                    }
                    case "Advanced Mode" -> {
                        var toggle = match(ADVANCED, line);
                        if (toggle.matches()) advanced = Advanced.valueOf(toggle.group("state"));
                        if (match(ADVANCED_LOCKED, line).matches()) advanced = Advanced.LOCKED;
                    }
                    default -> {
                        var source = match(SOURCE, line);
                        if (!source.matches()) continue;
                        var entry = icon(item, source);
                        if (entry.isPresent()) entries.add(entry.get());
                        else skipped++;
                        break lines;
                    }
                }
            }
        }
        if (entries.isEmpty()) return Optional.empty();
        return Optional.of(new Page(page, pages, filtered, advanced, Optional.ofNullable(totals.get("Found")),
                Optional.ofNullable(totals.get("Maxed")), Optional.ofNullable(totals.get("XP")),
                List.copyOf(entries), skipped));
    }

    private Optional<AttributeEntry> icon(MenuItem item, Matcher source) {
        var name = match(NAME, item.name());
        if (!name.matches()) return Optional.empty();
        var category = match(CATEGORY, item.lore().getFirst());
        var rarity = Rarity.fromLetter(source.group("letter"));
        var enabled = Optional.<Boolean>empty();
        boolean syphonable = true, unlock = false;
        int level = -1, need = -1, total = -1;
        for (String line : item.lore()) {
            var word = match(BoxPatterns.RARITY, line);
            if (word.matches() && !rarity.equals(Rarity.fromWord(word.group("rarity")))) rarity = Optional.empty();
            var state = match(ENABLED, line);
            if (state.matches()) enabled = Optional.of(switch (state.group("state").toLowerCase(Locale.ROOT)) {
                case "yes", "on", "enabled" -> true;
                default -> false;
            });
            var tier = match(LEVEL, line);
            if (tier.matches()) level = number(tier.group("level"));
            var next = match(BoxPatterns.SYPHON, line);
            if (next.matches()) {
                need = number(next.group("need"));
                unlock = next.group("goal").equalsIgnoreCase("unlock");
            }
            var max = match(TO_MAX, line);
            if (max.matches()) total = number(max.group("count"));
            if (match(NO_SYPHON, line).matches()) syphonable = false;
        }
        int roman = name.group("level") == null ? -1 : AttributeEntry.ROMAN.indexOf(name.group("level"));
        boolean strip = roman > 0 && (level == roman || level < 0 && !unlock && enabled.isPresent());
        if (level < 0 && syphonable) level = unlock ? 0 : roman;
        if (level < 0 && syphonable) return Optional.empty();
        if (ShardLevels.maxed(level)) need = total = 0;
        else if (total < 0 && rarity.isPresent()) total = ShardLevels.toMax(rarity.get(), level, need).orElse(-1);
        String shard = source.group("shard");
        return Optional.of(new AttributeEntry(strip ? name.group("name") : item.name(), shard, ShardIds.productId(shard),
                rarity, number(source.group("number")), category.matches() ? Optional.of(category.group("category"))
                : Optional.empty(), level, need, total, enabled, syphonable, item.slot()));
    }
}
