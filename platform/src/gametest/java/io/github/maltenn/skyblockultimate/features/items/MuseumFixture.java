package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.PanelPart;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import java.util.*;

/** A real unpriced Museum row, independent of the live item catalogue and account. */
public final class MuseumFixture {
    private MuseumFixture() {}

    public static Subscription install(MenuPanels panels, Prices prices) {
        var entry = new MuseumChains.Entry("ENCHANTED_COAL", 4, "", false, false, List.of("ENCHANTED_COAL"));
        var way = new MuseumRanking.Way(Double.POSITIVE_INFINITY, "", false, "", "Coal III");
        var row = new MuseumRanking.Row(entry, "Enchanted Coal", way.coins(), false, Map.of(entry.id(), way), 0);
        var parts = new IdentityHashMap<Element, PanelPart>();
        var panel = MuseumPanel.build(List.of(row), new MuseumBook(), null, prices, 0, parts);
        return panels.add(Id.of("items.gametest"), contents -> panel, element -> Optional.ofNullable(parts.get(element)));
    }
}
