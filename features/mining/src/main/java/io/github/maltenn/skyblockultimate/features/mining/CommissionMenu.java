package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.Optional;

/** Commissions menu: a green border on what can be claimed, the progress on the rest, grey while untouched. */
@RegisterFeature(id = "mining.commission_menu")
public final class CommissionMenu implements Feature {
    /** The milestones and the type switch are other items; only commissions are books. */
    private static final String BOOK = "minecraft:writable_book";
    static final int STARTED = 0x7FB2FF;
    static final int UNTOUCHED = 0x9A9AA8;
    private static final Optional<SlotDecoration> CLAIM = Optional.of(SlotDecoration.outline(0xFF55FF55));

    @Override
    public void activate(FeatureContext context) {
        context.own(context.service(SlotOverlays.class).addMenuSlots(context.featureId(), (item, menu) ->
                // The item first: most menus have no books, so their title is never matched.
                item.itemId().equals(BOOK) && DailyPatterns.COMMISSIONS.compiled().matcher(menu.title().strip()).matches()
                        ? mark(item) : Optional.empty()));
    }

    private static Optional<SlotDecoration> mark(MenuItem item) {
        String last = "";
        for (String line : item.lore()) {
            if (CallPatterns.CLAIM.compiled().matcher(line).matches()) return CLAIM;
            if (!line.isBlank()) last = line;
        }
        var percent = CallPatterns.PERCENT.compiled().matcher(last);
        if (!percent.matches()) return Optional.empty();
        int done = Integer.parseInt(percent.group("pct"));
        return Optional.of(SlotDecoration.text(done + "%", done == 0 ? UNTOUCHED : STARTED));
    }
}
