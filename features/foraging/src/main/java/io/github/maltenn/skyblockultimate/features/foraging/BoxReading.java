package io.github.maltenn.skyblockultimate.features.foraging;

import static io.github.maltenn.skyblockultimate.features.foraging.BoxPatterns.*;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.features.foraging.ShardLevels.Rarity;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.Function;
import java.util.regex.Pattern;

final class BoxReading {
    private BoxReading() {}

    private static final List<String> LEVELS = List.of("", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X");

    record Reading(int page, int pages, boolean searching, List<BoxShard> shards, int skipped) {}

    static Optional<Reading> read(Menu menu, Function<TextPattern, Pattern> compiled) {
        var title = compiled.apply(TITLE).matcher(menu.title());
        if (!title.matches()) return Optional.empty();
        int pages = title.group("pages") == null ? 1 : Integer.parseInt(title.group("pages"));
        int page = title.group("page") == null ? 1 : Integer.parseInt(title.group("page"));
        if (page > pages) return Optional.empty();
        if (pages == 1) page = 0;
        List<BoxShard> shards = new ArrayList<>();
        boolean searching = false;
        int skipped = 0;
        for (var item : menu.items()) {
            if (item.slot() >= menu.slots() || item.itemId().endsWith("_pane")) continue;
            long owned = -1;
            int level = 0;
            boolean locked = false, invalid = false, conflict = false;
            var rarity = Optional.<Rarity>empty();
            var need = OptionalInt.empty();
            for (String raw : item.lore()) {
                String line = raw.strip();
                var count = compiled.apply(OWNED).matcher(line);
                if (count.matches()) {
                    owned = Long.parseLong(count.group("count").replace(",", ""));
                    continue;
                }
                if (compiled.apply(OWNED_PREFIX).matcher(line).matches()) invalid = true;
                if (compiled.apply(SEARCH).matcher(line).matches()) searching = true;
                var requirement = compiled.apply(REQUIRES).matcher(line);
                if (requirement.matches() && (requirement.group("other") == null
                        || raw.equals(item.lore().getLast()))) locked = true;
                if (compiled.apply(MAXED).matcher(line).matches()) level = 10;
                var attr = compiled.apply(ATTRIBUTE).matcher(line);
                if (attr.matches() && attr.group("level") != null && level != 10)
                    level = LEVELS.indexOf(attr.group("level"));
                var syphon = compiled.apply(SYPHON).matcher(line);
                if (syphon.matches()) {
                    long n = Long.parseLong(syphon.group("need").replace(",", ""));
                    if (n > 0 && n <= Integer.MAX_VALUE) need = OptionalInt.of((int) n);
                }
                var code = compiled.apply(CODE).matcher(line);
                var word = compiled.apply(RARITY).matcher(line);
                var hint = code.matches() ? Rarity.fromLetter(code.group("letter"))
                        : word.matches() ? Rarity.fromWord(word.group("rarity")) : Optional.<Rarity>empty();
                if (hint.isPresent()) {
                    if (rarity.isPresent() && !rarity.equals(hint)) conflict = true;
                    rarity = hint;
                }
            }
            if (owned < 0 && !invalid) continue;
            var icon = compiled.apply(NAME).matcher(item.name().strip());
            if (invalid || !icon.matches() || icon.group("name").isBlank()) {
                skipped++;
                continue;
            }
            String name = icon.group("name").strip();
            boolean maxed = ShardLevels.maxed(level);
            shards.add(new BoxShard(name, ShardIds.productId(name), owned, level, maxed ? OptionalInt.empty() : need,
                    conflict ? Optional.empty() : rarity, locked, maxed, page, item.slot()));
        }
        return Optional.of(new Reading(page, pages, searching, List.copyOf(shards), skipped));
    }
}
