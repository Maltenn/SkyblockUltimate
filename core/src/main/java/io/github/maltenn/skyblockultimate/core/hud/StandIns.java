package io.github.maltenn.skyblockultimate.core.hud;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

/**
 * Cards that others hang on but that have no rectangle now: their feature is off, sleeps on this island, or they
 * take turns at another card's place. Each stands in as a hidden card where it would be. Without it the cards
 * under it would go to the bottom left of the screen, over the chat.
 *
 * @param placements the stand-ins
 * @param untouched the stand-ins the player never placed
 * @param order all cards, each stand-in before the first one that hangs on it
 */
public record StandIns(Map<Id, Placement> placements, Set<Id> untouched, List<Id> order) {
    /** The same at the size of all cards, so that a stack with an absent card in it stays one. */
    public StandIns sharing(float scale) {
        if (scale == 1) {
            return this;
        }
        Map<Id, Placement> next = new LinkedHashMap<>();
        placements.forEach((id, p) -> next.put(id, p.scale() == 1 ? p.withScale(scale) : p));
        return new StandIns(next, untouched, order);
    }

    /**
     * @param shown the cards that have a size
     * @param placed where the player put a card, if anywhere
     */
    public static StandIns of(Map<Id, ?> shown, Function<Id, Placement> placementOf, WidgetCatalog catalog,
                              Function<Id, Optional<WidgetLayout>> placed) {
        Map<Id, Placement> added = new LinkedHashMap<>();
        Set<Id> untouched = new HashSet<>();
        List<Id> order = new ArrayList<>(shown.size());
        for (Id id : shown.keySet()) {
            int at = order.size();
            order.add(id);
            Placement p = placementOf.apply(id);
            while (p.target() instanceof Placement.Target.Widget(Id target) && !shown.containsKey(target)
                    && !added.containsKey(target)) {
                Optional<WidgetCatalog.Away> away = catalog.away(target);
                if (away.isEmpty() && catalog.widgets().contains(target)) {
                    away = Optional.of(new WidgetCatalog.Away(catalog.place(target), catalog.defaultPlacement(target)));
                }
                if (away.isEmpty()) {
                    break; // an add-on that was removed: the screen takes its place
                }
                Id place = away.get().place();
                if (!place.equals(target) && shown.containsKey(place)) {
                    p = new Placement(new Placement.Target.Widget(place), Anchor.BOTTOM_LEFT, Anchor.TOP_LEFT, 0, 0,
                            placementOf.apply(place).scale());
                    untouched.add(target);
                } else {
                    Placement start = away.get().placement();
                    p = placed.apply(target).map(entry -> entry.at(() -> start).placement()).orElse(start);
                    if (CardFlow.untouched(p, start)) {
                        untouched.add(target);
                    }
                }
                added.put(target, p);
                order.add(at, target);
            }
        }
        return new StandIns(added, untouched, order);
    }
}
