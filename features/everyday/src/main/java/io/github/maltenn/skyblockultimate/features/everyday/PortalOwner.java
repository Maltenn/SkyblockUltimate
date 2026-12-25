package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.LoreEdit;
import io.github.maltenn.skyblockultimate.api.item.LoreLine;
import io.github.maltenn.skyblockultimate.api.item.LoreSpan;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import java.util.List;
import java.util.Optional;

/**
 * Who earned a Piece of Wizard Portal. Hypixel leaves the name out of the lore once the piece was traded, but still
 * sends it with the item. Idea from SkyHanni RestorePieceOfWizardPortalLore.kt, no code; the item's data and lore as in
 * NotEnoughUpdates-REPO WIZARD_PORTAL_MEMENTO.json.
 */
@RegisterFeature(id = "everyday.portal_owner")
public final class PortalOwner implements Feature {
    private static final String ITEM = "WIZARD_PORTAL_MEMENTO";
    private static final String LINE = "Earned by:";

    @Override
    public void activate(FeatureContext context) {
        context.own(context.service(Tooltips.class).rewriteLore(context.featureId(), (item, shift) -> edit(item)));
    }

    static Optional<LoreEdit> edit(SkyblockItem item) {
        if (!item.id().equals(ITEM)) return Optional.empty();
        String name = item.attribute("recipient_name").map(String::valueOf).orElse("").replaceAll("§.", "").strip();
        if (name.isEmpty()) return Optional.empty();
        List<String> lore = item.lore();
        int at = lore.size();
        for (int i = lore.size() - 1; i >= 0; i--) {
            if (lore.get(i).strip().startsWith(LINE)) return Optional.empty();
            // Below the description, where the line stands on a piece that was never traded.
            if (lore.get(i).isBlank()) at = i + 1;
        }
        return Optional.of(new LoreEdit(at, at, List.of(LoreLine.of(new LoreSpan(LINE + " ", TooltipLine.GRAY, false),
                new LoreSpan(name, TooltipLine.AQUA, false)))));
    }
}
