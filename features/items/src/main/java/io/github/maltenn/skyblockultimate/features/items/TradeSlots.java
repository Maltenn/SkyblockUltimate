package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.*;

final class TradeSlots {
    // Confirm these inclusive column and row ranges with a recording.
    static final Set<Integer> YOUR_COLUMNS = Set.of(0, 1, 2, 3);
    static final Set<Integer> THEIR_COLUMNS = Set.of(5, 6, 7, 8);
    static final Set<Integer> OFFER_ROWS = Set.of(0, 1, 2, 3);
    enum Side { YOU, THEM, NONE }

    private TradeSlots() {}

    static Side side(int slot) {
        if (slot < 0 || !OFFER_ROWS.contains(slot / 9)) return Side.NONE;
        if (YOUR_COLUMNS.contains(slot % 9)) return Side.YOU;
        return THEIR_COLUMNS.contains(slot % 9) ? Side.THEM : Side.NONE;
    }

    static String partner(String title) {
        var match = TradePatterns.PARTNER.compiled().matcher(title);
        return match.matches() ? match.group("partner") : "";
    }

    record Assignment(Map<Integer, SkyblockItem> placed, List<SkyblockItem> unplaced, boolean missing) {}

    static Assignment assign(Menu menu, List<SkyblockItem> items) {
        var available = new ArrayList<>(menu.items());
        available.sort(Comparator.comparingInt(MenuItem::slot));
        Map<Integer, SkyblockItem> placed = new TreeMap<>();
        List<SkyblockItem> unplaced = new ArrayList<>();
        for (var item : items) {
            MenuItem best = null;
            for (var candidate : available) {
                if (!candidate.skyblockId().orElse("").equals(item.id())) continue;
                if (best == null) best = candidate;
                if (candidate.name().equals(item.name())) {
                    best = candidate;
                    break;
                }
            }
            if (best == null) unplaced.add(item);
            else {
                placed.put(best.slot(), item);
                available.remove(best);
            }
        }
        // The screen and domain snapshots can arrive in either order.
        boolean missing = available.stream().anyMatch(i -> side(i.slot()) != Side.NONE && i.skyblockId().isPresent());
        return new Assignment(placed, unplaced, missing);
    }
}
