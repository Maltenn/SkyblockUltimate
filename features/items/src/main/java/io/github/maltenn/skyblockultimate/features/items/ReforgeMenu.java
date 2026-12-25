package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.*;
import java.util.*;

final class ReforgeMenu {
    private ReforgeMenu() {}

    // Source: SkyHanni ReforgeHelper.kt; not yet confirmed by a recording
    enum Kind {
        BLACKSMITH(13, 22), HEX(19, 48);
        final int item, button;
        Kind(int item, int button) {
            this.item = item;
            this.button = button;
        }
    }

    record Reading(Kind kind, Optional<SkyblockItem> item, OptionalLong buttonCoins,
                   boolean buttonReady, Map<String, Integer> stoneSlots) {}

    static Optional<Reading> read(MenuContents contents) {
        return contents.menu().flatMap(menu -> {
            String title = menu.title().strip();
            Kind kind;
            if (ReforgePatterns.BLACKSMITH.compiled().matcher(title).matches()) kind = Kind.BLACKSMITH;
            else if (ReforgePatterns.HEX.compiled().matcher(title).matches()) kind = Kind.HEX;
            else return Optional.empty();
            var item = menu.item(kind.item).flatMap(slot -> contents.items().stream()
                    .filter(i -> slot.skyblockId().filter(i.id()::equals).isPresent()
                            && i.name().equals(slot.name()) && i.lore().equals(slot.lore())).findFirst());
            var lore = menu.item(kind.button).stream().flatMap(i -> i.lore().stream())
                    .map(String::strip).filter(s -> !s.isEmpty()).toList();
            boolean ready = !lore.isEmpty() && ReforgePatterns.CLICK.compiled().matcher(lore.getLast()).matches();
            var slots = new TreeMap<String, Integer>(String.CASE_INSENSITIVE_ORDER);
            if (kind == Kind.HEX) {
                for (var slot : menu.items()) {
                    if (slot.slot() != kind.item && slot.slot() != kind.button && slot.slot() < menu.slots())
                        slots.put(slot.name().strip(), slot.slot());
                }
            }
            return Optional.of(new Reading(kind, item, cost(lore), ready, Collections.unmodifiableMap(slots)));
        });
    }

    private static OptionalLong cost(List<String> lore) {
        for (String line : lore) {
            var match = ReforgePatterns.COST.compiled().matcher(line);
            if (match.matches()) {
                try {
                    return OptionalLong.of(Long.parseLong(match.group("coins").replace(",", "")));
                } catch (NumberFormatException ignored) {
                    // Fall back to the usual price.
                }
            }
        }
        return OptionalLong.empty();
    }
}
