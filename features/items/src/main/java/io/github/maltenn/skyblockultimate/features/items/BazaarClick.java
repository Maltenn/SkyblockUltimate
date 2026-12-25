package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.MenuButtons;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.MenuButton;
import io.github.maltenn.skyblockultimate.api.item.PanelPart;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Optional;

/** Panel rows that open the Bazaar on their item: one click, one command, sent by the platform. */
final class BazaarClick {
    private final Map<Element, String> rows = new IdentityHashMap<>();
    private final Prices prices;

    BazaarClick(Prices prices) {
        this.prices = prices;
    }

    /** Before building the panel again. */
    void clear() {
        rows.clear();
    }

    /** Remembers which item this row is about. */
    Element row(Element element, String item) {
        rows.put(element, item);
        return element;
    }

    /** Empty for other elements, on profiles without the Bazaar and for what the Bazaar does not sell. */
    Optional<PanelPart> part(Element element) {
        String name = rows.get(element);
        if (name == null || prices.valuation() == Valuation.NPC || !name.matches("[\\w' -]{2,60}")
                || prices.idForName(name).filter(id -> prices.bazaarBuy(id).isPresent()).isEmpty()) return Optional.empty();
        return Optional.of(new PanelPart(Optional.empty(), Optional.of(new MenuButton("open_bazaar", "Bazaar",
                "minecraft:paper", "bz " + name, MenuButtons.State.NORMAL, false))));
    }
}
