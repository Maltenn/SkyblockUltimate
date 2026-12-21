package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.ChestProfitPatterns.*;

import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

final class ChestProfitReader {
    private ChestProfitReader() {}

    record Drop(String name, int count, SkyblockItem stack) {
        String label() {
            return count > 1 ? name + " x" + count : name;
        }
    }

    // A negative coin amount denotes unreadable cost. Keep key and coin components independent.
    record Chest(String tier, List<Drop> drops, double coins, boolean key, boolean opened, boolean rerolled) {
        Chest {
            drops = List.copyOf(drops);
        }
    }

    static boolean matches(TextPattern pattern, String text) {
        return pattern.compiled().matcher(text.strip()).matches();
    }

    static Optional<Chest> icon(MenuItem item) {
        String tier = item.name().strip();
        if (!matches(CHEST_NAME, tier)) return Optional.empty();
        var lore = item.lore();
        int i = 0;
        while (i < lore.size() && !matches(CroesusLore.CONTENTS, lore.get(i))) i++;
        if (i == lore.size()) return Optional.empty();
        var drops = new ArrayList<Drop>();
        while (++i < lore.size() && !lore.get(i).isBlank()) drops.add(drop(lore.get(i)));
        return Optional.of(read(tier, drops, lore.subList(Math.min(i + 1, lore.size()), lore.size()), false));
    }

    static Drop drop(String line) {
        String text = line.replace("✪", "").strip();
        var parts = CroesusLore.DROP.compiled().matcher(text);
        if (!parts.matches()) return new Drop(text, -1, null);
        String amount = parts.group(1) == null ? parts.group(3) : parts.group(1);
        int count;
        try {
            count = amount == null ? 1 : Integer.parseInt(amount.replace(",", ""));
        } catch (NumberFormatException invalid) {
            count = -1;
        }
        return new Drop(parts.group(2).strip(), count, null);
    }

    static Optional<Chest> open(MenuContents contents) {
        var menu = contents.menu().orElse(null);
        if (menu == null) return Optional.empty();
        var title = CHEST_TITLE.compiled().matcher(menu.title().strip());
        if (!title.matches()) return Optional.empty();
        MenuItem open = null;
        MenuItem reroll = null;
        var drops = new ArrayList<Drop>();
        for (var item : menu.items()) {
            if (matches(OPEN_BUTTON, item.name())) open = item;
            else if (matches(REROLL_BUTTON, item.name())) reroll = item;
            else if (item.skyblockId().isEmpty() && display(item.name())) drops.add(drop(item.name()));
        }
        if (open == null || reroll == null) return Optional.empty();
        for (var stack : contents.items()) {
            String name = stack.name().strip();
            if (matches(OPEN_BUTTON, name) || matches(REROLL_BUTTON, name) || name.equals("Reroll Shard")) continue;
            drops.add(display(name) ? drop(name) : new Drop(name, stack.count(), stack));
        }
        boolean used = reroll.lore().stream().anyMatch(line -> matches(REROLLED, line));
        return Optional.of(read(title.group("tier"), drops, open.lore(), used));
    }

    private static boolean display(String name) {
        return matches(SHARD, name) || matches(CroesusLore.ESSENCE, drop(name).name());
    }

    private static Chest read(String tier, List<Drop> drops, List<String> lines, boolean used) {
        double coins = -1;
        boolean key = false;
        boolean opened = false;
        boolean inCost = false;
        boolean done = false;
        for (String raw : lines) {
            String line = raw.strip();
            if (matches(OPENED, line)) opened = true;
            if (matches(NEEDS_KEY, line)) key = true;
            if (done) continue;
            var amount = CroesusLore.COST.compiled().matcher(line);
            if (line.isEmpty() && inCost) done = true;
            else if (matches(COST_HEADER, line)) inCost = true;
            else if (matches(KEY, line)) {
                key = true;
                inCost = true;
                if (coins < 0) coins = 0;
            } else if (matches(CroesusLore.FREE, line)) {
                coins = 0;
                inCost = true;
            } else if (amount.matches()) {
                double parsed = Double.parseDouble(amount.group(1).replace(",", ""));
                coins = Double.isFinite(parsed) ? parsed : -1;
                inCost = true;
            }
        }
        return new Chest(tier, drops, coins, key, opened, used);
    }
}
