package io.github.maltenn.skyblockultimate.features.foraging;

import static io.github.maltenn.skyblockultimate.features.foraging.BoxPatterns.*;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.features.foraging.ShardLevels.Rarity;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.Function;
import java.util.regex.Pattern;

/** Reads Hunting Box pages. Keep one per feature: an icon that did not change is not read again. */
final class BoxReading {
    private static final List<String> LEVELS = List.of("", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X");

    record Reading(int page, int pages, boolean searching, List<BoxShard> shards, int skipped) {}

    private static final List<TextPattern> ICON = List.of(OWNED, OWNED_PREFIX, SEARCH, REQUIRES, MAXED, ATTRIBUTE, SYPHON,
            CODE, RARITY, NAME);

    private record Title(int page, int pages) {}

    /** One icon. The page is not known here, so the shard says 0. */
    private record Cell(BoxShard shard, boolean skipped, boolean searching) {}

    private static final Cell NOTHING = new Cell(null, false, false);
    private static final Cell SEARCH_ON = new Cell(null, false, true);

    private final TitleMatch<Title> title;
    private final IconMemo<Cell> icons;

    BoxReading(Function<TextPattern, Pattern> compiled) {
        title = new TitleMatch<>(compiled, List.of(TITLE), text -> title(compiled.apply(TITLE), text));
        icons = new IconMemo<>(compiled, ICON, BoxReading::cell);
    }

    static Optional<Reading> read(Menu menu, Function<TextPattern, Pattern> compiled) {
        return new BoxReading(compiled).read(menu);
    }

    private static Title title(Pattern pattern, String text) {
        var title = pattern.matcher(text);
        if (!title.matches()) return null;
        int pages = title.group("pages") == null ? 1 : Integer.parseInt(title.group("pages"));
        int page = title.group("page") == null ? 1 : Integer.parseInt(title.group("page"));
        return page > pages ? null : new Title(pages == 1 ? 0 : page, pages);
    }

    /** Whether this is a page of the box, by its title. */
    boolean reads(Menu menu) {
        return title.get(menu.title()) != null;
    }

    Optional<Reading> read(Menu menu) {
        var at = title.get(menu.title());
        if (at == null) return Optional.empty();
        List<BoxShard> shards = new ArrayList<>();
        boolean searching = false;
        int skipped = 0;
        icons.begin();
        for (var item : menu.items()) {
            if (item.slot() >= menu.slots() || item.itemId().endsWith("_pane")) continue;
            var cell = icons.get(item);
            searching |= cell.searching;
            if (cell.skipped) skipped++;
            else if (cell.shard != null) shards.add(at.page == 0 ? cell.shard : cell.shard.onPage(at.page));
        }
        return Optional.of(new Reading(at.page, at.pages, searching, List.copyOf(shards), skipped));
    }

    private static Cell cell(MenuItem item, PageMatchers lines) {
        long owned = -1;
        int level = 0;
        boolean searching = false, locked = false, invalid = false, conflict = false;
        var rarity = Optional.<Rarity>empty();
        var need = OptionalInt.empty();
        for (String raw : item.lore()) {
            String line = raw.strip();
            var count = lines.of(OWNED, line);
            if (count != null) {
                owned = Long.parseLong(count.group("count").replace(",", ""));
                continue;
            }
            if (lines.matches(OWNED_PREFIX, line)) invalid = true;
            if (lines.matches(SEARCH, line)) searching = true;
            var requirement = lines.of(REQUIRES, line);
            if (requirement != null && (requirement.group("other") == null
                    || raw.equals(item.lore().getLast()))) locked = true;
            if (lines.matches(MAXED, line)) level = 10;
            var attr = lines.of(ATTRIBUTE, line);
            if (attr != null && attr.group("level") != null && level != 10)
                level = LEVELS.indexOf(attr.group("level"));
            var syphon = lines.of(SYPHON, line);
            if (syphon != null) {
                long n = Long.parseLong(syphon.group("need").replace(",", ""));
                if (n > 0 && n <= Integer.MAX_VALUE) need = OptionalInt.of((int) n);
            }
            var code = lines.of(CODE, line);
            var word = lines.of(RARITY, line);
            var hint = code != null ? Rarity.fromLetter(code.group("letter"))
                    : word != null ? Rarity.fromWord(word.group("rarity")) : Optional.<Rarity>empty();
            if (hint.isPresent()) {
                if (rarity.isPresent() && !rarity.equals(hint)) conflict = true;
                rarity = hint;
            }
        }
        if (owned < 0 && !invalid) return searching ? SEARCH_ON : NOTHING;
        var icon = lines.of(NAME, item.name().strip());
        if (invalid || icon == null || icon.group("name").isBlank()) {
            return new Cell(null, true, searching);
        }
        String name = icon.group("name").strip();
        boolean maxed = ShardLevels.maxed(level);
        return new Cell(new BoxShard(name, ShardIds.productId(name), owned, level, maxed ? OptionalInt.empty() : need,
                conflict ? Optional.empty() : rarity, locked, maxed, 0, item.slot()), false, searching);
    }
}
