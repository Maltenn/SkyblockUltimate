package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.features.items.StorageLayout.PageId;
import java.util.ArrayList;
import java.util.Locale;
import java.util.Optional;

final class StorageSearchPanel {
    private StorageSearchPanel() {}

    static Element build(StorageIndex index, Optional<PageId> open, int limit, int unseen,
                         long now, long stale, boolean npc, Optional<SackStock> sacks) {
        if (index.query.isEmpty()) return Element.EMPTY;
        var rows = new ArrayList<Element>();
        int total = 0;
        int pages = 0;
        for (var entry : index.pages.entrySet()) {
            if (open.filter(entry.getKey()::equals).isPresent()) continue;
            var hits = entry.getValue();
            total += hits.size();
            pages++;
            if (rows.size() + 2 > limit) continue;
            long age = now - hits.getFirst().page().seenMillis();
            rows.add(Ui.header(entry.getKey().label(), Ui.chip(StorageCard.age(age),
                    age > stale ? Tone.WARNING : Tone.NEUTRAL)));
            int room = limit - rows.size();
            int shown = Math.min(3, Math.min(room, hits.size()));
            if (shown < hits.size() && shown == room && room > 1) shown--;
            for (var hit : hits.subList(0, shown)) {
                var slot = hit.slot();
                rows.add(Ui.itemRow(slot.skyblockId().orElse(slot.itemId()), slot.name() + " ×" + slot.count(),
                        hit.amount(npc)));
            }
            if (shown < hits.size() && rows.size() < limit) rows.add(Ui.hint("+" + (hits.size() - shown) + " more"));
            if (rows.size() < limit) sacks.flatMap(stock -> hits.getFirst().slot().skyblockId().flatMap(stock::forItem))
                    .filter(entryStock -> entryStock.amount() > 0).ifPresent(entryStock ->
                            rows.add(Ui.hint("Sacks " + String.format(Locale.US, "%,d", entryStock.amount()))));
        }
        if (total == 0 && unseen == 0) return Element.EMPTY;
        if (unseen > 0) rows.add(Ui.hint("Unseen " + unseen));
        return Ui.card(Ui.header(total == 0 ? "Storage" : total + " in " + pages + (pages == 1 ? " page" : " pages")), rows);
    }
}
