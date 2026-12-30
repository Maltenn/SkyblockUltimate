package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.BitSet;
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
    /** Veto only the hovered menu slot's tooltip. The item path is the live vanilla registry
     * path without its namespace. Player inventory slots and input are never filtered. */
    @Experimental
    @FunctionalInterface
    interface MenuFilter {
        boolean hide(Menu menu, int slot, String itemPath);
    }

    /** Optional on platforms without a slot tooltip hook. */
    @Experimental
    default Subscription hideMenu(Id owner, MenuFilter filter) {
        return () -> {};
    }

    /** Localized vanilla name without its numeral, including stored book enchantments. */
    @Experimental
    record VanillaEnchant(String name, int level, boolean singleLevel) { }

    @Experimental
    @FunctionalInterface
    interface EnchantRule {
        /** Return entries duplicated in the visible lore. Cached until the stack or rules change. */
        java.util.Set<VanillaEnchant> hide(List<String> lore, List<VanillaEnchant> vanilla);
    }

    @Experimental
    default Subscription filterEnchantments(Id owner, EnchantRule rule) {
        return () -> { };
    }

    /** Registers a lore writer only for stacks carrying a dye colour. */
    @Experimental
    default Subscription rewriteColored(Id owner, ColorRewriter rewriter) {
        return () -> { };
    }

    @Experimental
    @FunctionalInterface
    interface ColorRewriter {
        /** Called only for stacks with a dye colour (rgb is 0xRRGGBB) while drawing a tooltip. Be quick. */
        Optional<LoreEdit> edit(SkyblockItem item, int rgb, boolean shiftDown);
    }

    /**
     * Runs on the client thread while drawing a tooltip. Keep this quick. Indices refer to
     * {@link SkyblockItem#lore()}. The platform skips edits if it cannot locate that lore.
     */
    @Experimental
    default Subscription rewriteLore(Id owner, LoreRewriter rewriter) {
        return () -> { };
    }

    /**
     * Adds the price at the foot of the tooltip card. While a card is shown, the plain lines of the
     * same owner are left out, so a price never appears twice; where the game draws the tooltip
     * itself (Classic), the plain lines are shown and the card is not.
     */
    @Experimental
    default Subscription addPrice(Id owner, PriceProvider provider) {
        return () -> { };
    }

    @Experimental
    @FunctionalInterface
    interface PriceProvider {
        /** The price of this item, or empty. Called every frame: return a cached card. */
        Optional<PriceCard> card(SkyblockItem item);
    }

    @Experimental
    @FunctionalInterface
    interface LoreRewriter {
        Optional<LoreEdit> edit(SkyblockItem item, boolean shiftDown);
    }

    /** Insert after a zero-based lore line, or after the title (-1). Includes id-less menu icons. */
    @Experimental
    record MenuLine(int after, TooltipLine line) {}

    @Experimental
    @FunctionalInterface
    interface MenuProvider {
        /** Cached insertions in ascending order. */
        List<MenuLine> lines(Menu menu, MenuItem item);
    }

    /** Adds lines to menu icons. Several features can write on one icon: all their lines show, in lore order. */
    @Experimental
    default Subscription addMenu(Id owner, MenuProvider provider) {
        return () -> {};
    }

    @Experimental
    @FunctionalInterface
    interface MenuLoreFilter {
        /** Zero-based lore lines of this icon to leave out, empty for none. Asked every frame of a hover. */
        BitSet hidden(Menu menu, MenuItem item);
    }

    /** Leaves lore lines out of menu icons, also those without a SkyBlock id. Display only: every reader still sees them. */
    @Experimental
    default Subscription hideMenuLore(Id owner, MenuLoreFilter filter) {
        return () -> {};
    }

    /** Says what an item changes against the one it would replace. */
    @Experimental
    @FunctionalInterface
    interface Comparer {
        /**
         * What stands in place of the item's lore, empty to leave the tooltip as it is. {@code Name: value} lines become
         * two columns in our tooltip card. Called every frame of a hover while the key is held: return cached lines.
         */
        List<LoreLine> lines(SkyblockItem item);
    }

    /**
     * Shows a comparison while the player holds the compare key over an item. The first writer with an answer wins.
     * Pressing the key together with Shift posts {@link ItemKeyPressed} with the action {@code compare_pin}.
     */
    @Experimental
    default Subscription compare(Id owner, Comparer comparer) {
        return () -> { };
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
