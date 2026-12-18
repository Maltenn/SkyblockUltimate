package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import java.util.Locale;
import java.util.OptionalDouble;
import java.util.OptionalLong;

record DropLine(String kind, String rarity, String item, long count, OptionalLong magicFind,
                OptionalDouble bonus, String raw) {
    static DropLine of(TextMatch match) {
        String kind = match.group("kind");
        String rarity = kind.substring(0, kind.length() - " DROP!".length()).toLowerCase(Locale.ROOT).replace(' ', '_');
        String item = match.group("item");
        if (item == null) item = match.group("ditem");
        var groups = match.result().namedGroups();
        long count = 1;
        for (String name : new String[]{"count", "xcount", "dcount"}) {
            if (groups.containsKey(name) && match.group(name) != null) count = match.number(name);
        }
        var mf = match.group("mf") == null ? OptionalLong.empty() : OptionalLong.of(match.number("mf"));
        var bonus = groups.containsKey("bonus") && match.group("bonus") != null
                ? OptionalDouble.of(Double.parseDouble(match.group("bonus").replace(",", ""))) : OptionalDouble.empty();
        return new DropLine(kind, rarity, item.strip(), count, mf, bonus, match.text());
    }
}
