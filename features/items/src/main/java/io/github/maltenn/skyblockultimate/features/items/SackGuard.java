package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.ItemGuard;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.Optional;

/**
 * Asks for a second left click before a sack leaves the Sack of Sacks: right click opens it, left click takes it out.
 * Only holds back the player's own click. Right clicks, shift-clicks and putting a sack in are never touched.
 */
@RegisterFeature(id = "items.sack_guard", enabledByDefault = false)
public final class SackGuard implements Feature, ItemGuard.Guard {
    /** Source: live recording 2026-12-14 (every sack in the Sack of Sacks); VERIFIED */
    static final TextPattern OPENS = TextPattern.of("menu.items.sack_opens",
            "Right Click to open!", "Right Click to open!");

    private SkyblockState state;

    @Override
    public void activate(FeatureContext context) {
        state = context.service(SkyblockState.class);
        context.own(context.service(ItemGuard.class).add(context.featureId(), this));
    }

    @Override
    public Optional<String> reason(SkyblockItem item, ItemGuard.Action action) {
        return Optional.empty();
    }

    @Override
    public Optional<String> reason(SkyblockItem item, ItemGuard.Action action, int slot, ItemGuard.Press press) {
        if (action != ItemGuard.Action.MENU || press != ItemGuard.Press.LEFT || !item.id().endsWith("_SACK")
                || state.menu().filter(menu -> MenuFocusPatterns.SACK_OF_SACKS.compiled().matcher(menu.title()).matches())
                        .isEmpty()
                || item.lore().stream().noneMatch(line -> OPENS.compiled().matcher(line.strip()).matches())) {
            return Optional.empty();
        }
        return Optional.of("a left click takes it out, a right click opens it");
    }
}
