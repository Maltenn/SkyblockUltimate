package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.*;
import java.util.List;
import java.util.Map;
import java.util.Optional;

record MidasPaid(Optional<LoreEdit> edit, List<TooltipLine> footer) {
    private static final MidasPaid EMPTY = new MidasPaid(Optional.empty(), List.of());
    // Greed lore in Skysoft data/item_list/items.json
    private static final Map<String, Long> CAPS = Map.of(
            "MIDAS_SWORD", 50_000_000L, "STARRED_MIDAS_SWORD", 250_000_000L,
            "MIDAS_STAFF", 100_000_000L, "STARRED_MIDAS_STAFF", 500_000_000L);

    static boolean supports(SkyblockItem item) {
        return CAPS.containsKey(item.id());
    }

    static MidasPaid read(SkyblockItem item) {
        Long cap = CAPS.get(item.id());
        if (cap == null) return EMPTY;
        long bid = ItemDetails.whole(item, "winning_bid");
        long added = item.attributes().containsKey("additional_coins") ? ItemDetails.whole(item, "additional_coins") : 0;
        if (bid < 0 || added < 0 || bid > Long.MAX_VALUE - added) return EMPTY;
        long total = bid + added;
        String split = added > 0 ? "Bid " + Format.coins(bid) + " + " + Format.coins(added) + " added" : "";
        var paid = ItemDetailPatterns.MIDAS_PAID.compiled().matcher("");
        for (int i = 0; i < item.lore().size(); i++) {
            if (!paid.reset(item.lore().get(i)).matches()) continue;
            var lines = new java.util.ArrayList<LoreLine>(2);
            if (!split.isEmpty()) lines.add(line(split));
            if (ItemDetailPatterns.count(paid.group("coins")) == total) {
                lines.add(line(total >= cap ? "Full bonus" : Format.coins(cap - total) + " to full bonus"));
            }
            return lines.isEmpty() ? EMPTY : new MidasPaid(Optional.of(new LoreEdit(i + 1, i + 1, lines)), List.of());
        }
        return split.isEmpty() ? EMPTY : new MidasPaid(Optional.empty(), List.of(new TooltipLine(split, TooltipLine.GRAY)));
    }

    private static LoreLine line(String text) {
        return LoreLine.of(new LoreSpan(text, TooltipLine.GRAY, false));
    }
}
