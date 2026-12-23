package io.github.maltenn.skyblockultimate.api.render;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import java.util.function.Predicate;

/**
 * Which items are drawn without the game's white cooldown shade, in the hotbar and in menus.
 * Only the shade goes: the cooldown itself, bars, counts and slot marks stay. Client thread only.
 */
@Experimental
public interface CooldownShades {
    /**
     * Hides the shade on items the rule accepts. The answer is kept per item snapshot, so the rule
     * may read lore, but must depend on the item alone. Close to give the shade back.
     */
    Subscription hide(Id owner, Predicate<SkyblockItem> rule);
}
