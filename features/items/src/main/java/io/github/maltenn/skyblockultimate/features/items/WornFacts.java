package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * What a piece of equipment has been given, in one line of text: the game sends its stack only while the
 * Equipment menu is open or the piece is put on.
 */
final class WornFacts {
    /**
     * The worn equipment with its upgrades.
     *
     * @param unread pieces of which only the name is known
     */
    record Gear(List<SkyblockItem> pieces, int unread) {
        static final ValueKey<Gear> KEY = ValueKey.of("items.worn_equipment", Gear.class);

        Gear {
            pieces = List.copyOf(pieces);
        }

        static Gear of(WornBook book, String context) {
            var pieces = new ArrayList<SkyblockItem>();
            int unread = 0;
            for (var kind : WornKind.values()) {
                var slot = book.slot(context, kind);
                if (slot.state() == WornSlot.State.EMPTY) continue;
                var item = slot.state() == WornSlot.State.WORN ? read(slot) : Optional.<SkyblockItem>empty();
                if (item.isPresent()) pieces.add(item.get());
                else unread++;
            }
            return new Gear(pieces, unread);
        }
    }

    private WornFacts() {
    }

    static String of(SkyblockItem item) {
        boolean reforges = item.lore().stream()
                .anyMatch(line -> ReforgePatterns.CAN_REFORGE.compiled().matcher(line.strip()).matches());
        return String.join("|", item.rarity().map(Rarity::name).orElse(""), item.type(), item.recombobulated() ? "1" : "0",
                item.reforge().orElse(""), Integer.toString(item.stars()), reforges ? "1" : "0",
                pairs(item.enchantments()), pairs(item.gems()), String.join(",", item.unlockedGemSlots()), stats(item));
    }

    /** The piece as far as its upgrades go. Empty for one seen before they were kept. */
    static Optional<SkyblockItem> read(WornSlot slot) {
        String[] f = slot.facts().split("\\|", -1);
        if (f.length != 9 && f.length != 10) return Optional.empty();
        // What its own stats are says what it is for. Pieces seen before 2026-12-30 were kept without them.
        var lore = new ArrayList<String>();
        if (f.length == 10 && !f[9].isEmpty()) lore.addAll(List.of(f[9].split(";")));
        if (f[5].equals("1")) lore.add("This item can be reforged!");
        try {
            var enchantments = new TreeMap<String, Integer>();
            map(f[6]).forEach((id, level) -> enchantments.put(id, Integer.parseInt(level)));
            return Optional.of(new SkyblockItem(slot.skyblockId().orElse(""), Optional.empty(), slot.name(),
                    lore, 1,
                    f[0].isEmpty() ? Optional.empty() : Optional.of(Rarity.valueOf(f[0])), f[1], f[2].equals("1"),
                    f[3].isEmpty() ? Optional.empty() : Optional.of(f[3]), Integer.parseInt(f[4]), 0, false,
                    enchantments, map(f[7]), f[8].isEmpty() ? List.of() : List.of(f[8].split(",")), Optional.empty(),
                    Map.of()));
        } catch (IllegalArgumentException damaged) {
            return Optional.empty();
        }
    }

    private static String stats(SkyblockItem item) {
        return ReforgeJobs.own(item).entrySet().stream().sorted(Map.Entry.comparingByKey()).limit(12)
                .map(stat -> stat.getKey() + ": +" + String.format(java.util.Locale.ROOT, "%.1f", stat.getValue()))
                .collect(Collectors.joining(";"));
    }

    private static String pairs(Map<String, ?> values) {
        return new TreeMap<>(values).entrySet().stream().map(e -> e.getKey() + "=" + e.getValue())
                .collect(Collectors.joining(","));
    }

    private static Map<String, String> map(String text) {
        var out = new TreeMap<String, String>();
        for (String pair : text.split(",")) {
            int cut = pair.indexOf('=');
            if (cut > 0) out.put(pair.substring(0, cut), pair.substring(cut + 1));
        }
        return out;
    }
}
