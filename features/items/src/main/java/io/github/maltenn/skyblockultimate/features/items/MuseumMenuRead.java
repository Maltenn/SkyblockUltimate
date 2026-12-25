package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import java.util.*;
import java.util.regex.Matcher;
import static io.github.maltenn.skyblockultimate.features.items.MuseumPatterns.*;
import static io.github.maltenn.skyblockultimate.features.items.MuseumBook.Status.*;

final class MuseumMenuRead {
    final Map<String, MuseumBook.Status> states = new HashMap<>();
    final Map<String, Boolean> complete = new HashMap<>();
    String category;
    boolean panel;
    Long done, total, special, milestone, xp, xpTotal;
    Double percent;

    static MuseumMenuRead read(Menu menu, MuseumChains chains, Prices prices) {
        var result = new MuseumMenuRead();
        var page = PAGE.compiled().matcher(menu.title());
        boolean home = menu.type().equals("museum");
        boolean confirm = CONFIRM.compiled().matcher(menu.title()).matches();
        result.panel = home || page.matches();
        if (result.panel && !home) result.category = page.group("category");
        if (result.panel || confirm) {
            for (var slot : menu.items()) {
                if (home) result.summary(slot);
                else if (!confirm || slot.slot() < 18) result.entry(slot, chains, prices, confirm);
            }
        } else if (CORE.compiled().matcher(menu.title()).matches()) {
            for (var slot : menu.items()) {
                if (!TASK.compiled().matcher(slot.name()).matches()) continue;
                for (String line : slot.lore()) {
                    var match = XP.compiled().matcher(line.strip());
                    if (!match.matches()) continue;
                    if (match.group("xp") == null) result.percent = Double.valueOf(match.group("percent"));
                    else {
                        result.xp = number(match, "xp");
                        result.xpTotal = number(match, "xpTotal");
                    }
                }
            }
        } else {
            // Another player's profile shows the same Museum counters in slot 34. They are not ours.
            return null;
        }
        return result;
    }

    private void entry(MenuItem slot, MuseumChains chains, Prices prices, boolean confirm) {
        if (slot.itemId().endsWith("_pane")) return;
        boolean dye = slot.itemId().equals("minecraft:gray_dye");
        if (confirm && dye) return;
        var label = SLOT.compiled().matcher(slot.name().strip());
        String name = label.matches() ? label.group("name") : slot.name();
        String set = dye || slot.lore().stream().anyMatch(line -> ARMOR.compiled().matcher(line).matches())
                ? chains.set(name, prices) : null;
        String id = (dye ? prices.idForName(name) : slot.skyblockId()).orElse("");
        var keys = chains.keys(id);
        if (set == null && keys.size() != 1) return; // a shared piece cannot prove which set
        String key = set != null ? set : keys.getFirst();
        if (!dye && !keys.contains(key)) return;
        if (dye && chains.entries.get(key).special()) return;
        states.put(key, confirm ? PENDING : dye ? MISSING : DONATED);
    }

    /** Whether this button of the Museum's first page says that everything behind it is donated. */
    static boolean full(MenuItem button) {
        for (String line : button.lore()) {
            var count = COUNTS.compiled().matcher(line.strip());
            if (count.matches() && count.group("percent") != null) return Double.parseDouble(count.group("percent")) == 100;
        }
        return false;
    }

    private void summary(MenuItem item) {
        boolean rewards = REWARDS.compiled().matcher(item.name()).matches();
        for (String text : item.lore()) {
            String line = text.strip();
            var count = COUNTS.compiled().matcher(line);
            if (count.matches()) {
                if (count.group("done") != null) {
                    done = number(count, "done");
                    total = number(count, "total");
                } else complete.put(item.name(), Double.parseDouble(count.group("percent")) == 100);
            }
            var extra = SPECIAL.compiled().matcher(line);
            if (extra.matches()) special = number(extra, "count");
            var level = MILESTONE.compiled().matcher(line);
            if (rewards && level.matches()) milestone = number(level, "milestone");
        }
    }

    private static long number(Matcher match, String group) {
        return Long.parseLong(match.group(group).replace(",", ""));
    }
}
