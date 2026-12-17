package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import java.util.List;
import java.util.Optional;

/**
 * Extra lines under SkyBlock item tooltips. Providers run on the client thread while a tooltip is
 * drawn, so they must be quick: read cached values, never the network or the disk. Lines are
 * appended below the game's own lore, in the order the providers were added. Hand the result to
 * {@code context.own(...)}.
 */
@Experimental
public interface Tooltips {
    /**
     * Runs on the client thread while drawing a tooltip. Keep this quick. Indices refer to
     * {@link SkyblockItem#lore()}. The platform skips edits if it cannot locate that lore.
     */
    @Experimental
    default Subscription rewriteLore(Id owner, LoreRewriter rewriter) {
        return () -> { };
    }

    @Experimental
    @FunctionalInterface
    interface LoreRewriter {
        Optional<LoreEdit> edit(SkyblockItem item, boolean shiftDown);
    }

    Subscription add(Id owner, Provider provider);

    /** Platforms without modifier information report Shift as released. */
    default Subscription addWithShift(Id owner, ShiftProvider provider) {
        return add(owner, item -> provider.lines(item, false));
    }

    @Experimental
    @FunctionalInterface
    interface ShiftProvider {
        List<TooltipLine> lines(SkyblockItem item, boolean shiftDown);

        /** Optional lines for menu icons without a SkyBlock id. */
        default List<TooltipLine> iconLines(List<String> lore, boolean shiftDown) {
            return List.of();
        }
    }

    @FunctionalInterface
    interface Provider {
        /** Lines to add for this item; an empty list adds nothing. */
        List<TooltipLine> lines(SkyblockItem item);
    }
}
