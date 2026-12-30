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

/** Reads Attribute Menu pages. Keep one per feature: an icon that did not change is not read again. */
final class AttributeRead {
    enum Advanced { ON, OFF, LOCKED, UNKNOWN }
    record Total(int have, int all) {}
    record Page(int page, int pages, boolean filtered, Advanced advanced, Optional<Total> found,
                Optional<Total> maxed, Optional<Total> xp, List<AttributeEntry> entries, int skipped) {}

    private static final List<TextPattern> ICON = List.of(SOURCE, NAME, CATEGORY, BoxPatterns.RARITY, ENABLED, LEVEL,
            BoxPatterns.SYPHON, TO_MAX, NO_SYPHON);

    private record Title(int page, int pages) {}
    /** One icon. {@code shard}: it names one, so without an entry it could not be read. */
    private record Cell(AttributeEntry entry, boolean shard) {}
    private static final Cell NOTHING = new Cell(null, false);

    private final Function<TextPattern, Pattern> compiled;
    private final TitleMatch<Title> title;
    private final IconMemo<Cell> icons;

    AttributeRead(Function<TextPattern, Pattern> compiled) {
        this.compiled = compiled;
        title = new TitleMatch<>(compiled, List.of(TITLE), text -> title(compiled.apply(TITLE), text));
        icons = new IconMemo<>(compiled, ICON, AttributeRead::cell);
    }

    private static Title title(Pattern pattern, String text) {
        var title = pattern.matcher(text.strip());
        if (!title.matches()) return null;
        int page = number(title.group("page")), pages = number(title.group("pages"));
        return page > pages ? null : new Title(page, pages);
    }

    private static int number(String value) {
        if (value == null) return 1;
        long n = Long.parseLong(value.replace(",", ""));
        return n > Integer.MAX_VALUE ? -1 : (int) n;
    }

    /** Whether this is a page of the Attribute Menu, by its title. */
    boolean reads(Menu menu) {
        return title.get(menu.title()) != null;
    }

    Optional<Page> page(Menu menu) {
        var at = title.get(menu.title());
        if (at == null) return Optional.empty();
        var lines = new PageMatchers(compiled);
        icons.begin();
        var totals = new HashMap<String, Total>();
        var entries = new ArrayList<AttributeEntry>();
        int skipped = 0;
        boolean filtered = false;
        Advanced advanced = Advanced.UNKNOWN;
        for (var item : menu.items()) {
            if (item.slot() >= menu.slots() || item.itemId().endsWith("_pane")) continue;
            switch (item.name()) {
                case "Attribute Menu", "Search", "Filter", "Advanced Mode" -> {}
                default -> {
                    var cell = icons.get(item);
                    if (cell.entry != null) entries.add(cell.entry);
                    else if (cell.shard) skipped++;
                    continue;
                }
            }
            for (String raw : item.lore()) {
                String line = raw.strip();
                switch (item.name()) {
                    case "Attribute Menu" -> {
                        var summary = lines.of(SUMMARY, line);
                        if (summary != null) {
                            int have = number(summary.group("have")), all = number(summary.group("all"));
                            if (have <= all) totals.put(summary.group("what"), new Total(have, all));
                        }
                    }
                    case "Search" -> filtered |= lines.matches(BoxPatterns.SEARCH, line);
                    case "Filter" -> {
                        var choice = lines.of(FILTER, line);
                        filtered |= choice != null && !"None".equals(choice.group("option"));
                    }
                    default -> {
                        var toggle = lines.of(ADVANCED, line);
                        if (toggle != null) advanced = Advanced.valueOf(toggle.group("state"));
                        if (lines.matches(ADVANCED_LOCKED, line)) advanced = Advanced.LOCKED;
                    }
                }
            }
        }
        if (entries.isEmpty() && (!totals.containsKey("Found") || totals.get("Found").have() != 0)) return Optional.empty();
        return Optional.of(new Page(at.page, at.pages, filtered, advanced, Optional.ofNullable(totals.get("Found")),
                Optional.ofNullable(totals.get("Maxed")), Optional.ofNullable(totals.get("XP")),
                List.copyOf(entries), skipped));
    }

    private static Cell cell(MenuItem item, PageMatchers lines) {
        for (String line : item.lore()) {
            var source = lines.of(SOURCE, line.strip());
            if (source != null) return new Cell(icon(item, source, lines).orElse(null), true);
        }
        return NOTHING;
    }

    private static Optional<AttributeEntry> icon(MenuItem item, Matcher source, PageMatchers lines) {
        var name = lines.of(NAME, item.name().strip());
        if (name == null) return Optional.empty();
        var category = lines.of(CATEGORY, item.lore().getFirst().strip());
        var rarity = Rarity.fromLetter(source.group("letter"));
        var enabled = Optional.<Boolean>empty();
        boolean syphonable = true, unlock = false;
        int level = -1, need = -1, total = -1;
        for (String raw : item.lore()) {
            String line = raw.strip();
            var word = lines.of(BoxPatterns.RARITY, line);
            if (word != null && !rarity.equals(Rarity.fromWord(word.group("rarity")))) rarity = Optional.empty();
            var state = lines.of(ENABLED, line);
            if (state != null) enabled = Optional.of(switch (state.group("state").toLowerCase(Locale.ROOT)) {
                case "yes", "on", "enabled" -> true;
                default -> false;
            });
            var tier = lines.of(LEVEL, line);
            if (tier != null) level = number(tier.group("level"));
            var next = lines.of(BoxPatterns.SYPHON, line);
            if (next != null) {
                need = number(next.group("need"));
                unlock = next.group("goal").equalsIgnoreCase("unlock");
            }
            var max = lines.of(TO_MAX, line);
            if (max != null) total = number(max.group("count"));
            if (lines.matches(NO_SYPHON, line)) syphonable = false;
        }
        int roman = name.group("level") == null ? -1 : AttributeEntry.ROMAN.indexOf(name.group("level"));
        boolean strip = roman > 0 && (level == roman || level < 0 && !unlock && enabled.isPresent());
        if (level < 0 && syphonable) level = unlock ? 0 : roman;
        if (level < 0 && syphonable) return Optional.empty();
        if (ShardLevels.maxed(level)) need = total = 0;
        else if (total < 0 && rarity.isPresent()) total = ShardLevels.toMax(rarity.get(), level, need).orElse(-1);
        String shard = source.group("shard");
        return Optional.of(new AttributeEntry(strip ? name.group("name") : item.name(), shard, ShardIds.productId(shard),
                rarity, number(source.group("number")), category != null ? Optional.of(category.group("category"))
                : Optional.empty(), level, need, total, enabled, syphonable, item.slot()));
    }
}
