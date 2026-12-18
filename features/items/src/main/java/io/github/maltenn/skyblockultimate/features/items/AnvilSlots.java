package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;

final class AnvilSlots {
    private AnvilSlots() {}

    // Source: SkyHanni AnvilApi.kt (29, 33), Skyblocker AnvilHelper.java (29, 33, 13); not yet confirmed by a recording
    static final int LEFT = 29, RIGHT = 33, PREVIEW = 13;
    // Source: no reference; docs/game/items-gear.md "Combine Items"
    static final int COMBINE = 22;

    record Reading(Optional<SkyblockItem> left, Optional<SkyblockItem> right,
                   Optional<SkyblockItem> preview, OptionalLong cost, boolean bookCost) {}

    static Optional<Reading> read(MenuContents contents) {
        return contents.menu().filter(menu -> menu.type().equals("anvil")).map(menu -> {
            var right = match(contents, RIGHT);
            var cost = levels(menu.item(COMBINE).map(item -> item.lore()).orElse(List.of()), false);
            boolean fallback = cost.isEmpty();
            if (fallback && right.filter(AnvilSlots::book).isPresent()) {
                cost = levels(right.orElseThrow().lore(), true);
            }
            return new Reading(match(contents, LEFT), right, match(contents, PREVIEW), cost,
                    fallback && cost.isPresent());
        });
    }

    static boolean book(SkyblockItem item) {
        return item.id().equals("ENCHANTED_BOOK");
    }

    private static Optional<SkyblockItem> match(MenuContents contents, int slot) {
        return contents.menu().flatMap(menu -> menu.item(slot)).filter(item -> item.skyblockId().isPresent())
                .flatMap(item -> contents.items().stream().filter(stack -> stack.name().equals(item.name())
                        && stack.lore().equals(item.lore())).findFirst());
    }

    static OptionalLong levels(List<String> lore, boolean book) {
        for (String raw : lore) {
            String line = raw.strip();
            var match = AnvilPatterns.EXP_LEVELS.compiled().matcher(line);
            if (!match.matches() || book && !line.startsWith("Apply Cost: ")) continue;
            try {
                return OptionalLong.of(Long.parseLong(match.group("levels").replace(",", "")));
            } catch (NumberFormatException ignored) {
                // Ignore overflowing numbers.
            }
        }
        return OptionalLong.empty();
    }
}
