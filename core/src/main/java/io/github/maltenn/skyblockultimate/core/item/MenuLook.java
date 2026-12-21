package io.github.maltenn.skyblockultimate.core.item;

import io.github.maltenn.skyblockultimate.core.ui.ContainerLook;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Decides how each slot of a container is drawn (design-language.md sections 9.4 and 9.5). Pure
 * rules, no drawing: the platform asks per slot and draws the answer with {@link ContainerLook}.
 * Nothing here can change what a click does; a hidden filler slot still sends its click to the
 * server as normal.
 *
 * <ul>
 *   <li>The player's own inventory: a well per slot, empty ones receding.</li>
 *   <li>A filler pane is hidden only when the data repository lists the menu type and that slot as
 *       filler, the slot really holds a blank-named glass pane, and the player has not chosen
 *       "Filler panes". A blank pane alone proves nothing.</li>
 *   <li>Navigation items (Close, Go Back, the page arrows, Confirm, Cancel) stay in their real slot
 *       and get a raised well.</li>
 *   <li>On a confirmed {@code buttons} menu, items draw straight on the panel; storage and unknown
 *       menus keep a well in every slot.</li>
 * </ul>
 */
public final class MenuLook {
    /** Navigation item names on Hypixel; these are drawn as controls, never moved. */
    static final Set<String> NAVIGATION = Set.of("Close", "Go Back", "Next Page", "Previous Page", "Confirm",
            "Cancel");
    private static final Pattern PAGE = Pattern.compile("^(.*?)\\s*\\((\\d{1,3})/(\\d{1,3})\\)\\s*$");

    /** Hypixel's newer order, {@code "(1/3) Pets"}: the page is dropped, the arrows already show there is more. */
    private static final Pattern LEADING_PAGE = Pattern.compile("^\\s*\\(\\d{1,3}/\\d{1,3}\\)\\s*(\\S.*)$");

    private MenuLook() {
    }

    /**
     * One slot as the platform sees it.
     *
     * @param index the slot's number in its menu (0 is the top left of the chest)
     * @param playerInventory whether it is one of the player's own slots
     * @param empty whether it holds nothing
     * @param name the item's display name without colour codes
     * @param vanillaId the vanilla item id ({@code minecraft:black_stained_glass_pane})
     */
    public record SlotView(int index, boolean playerInventory, boolean empty, String name, String vanillaId) {
    }

    /** How a slot draws: its well, and whether the slot (item, highlight and tooltip) is hidden. */
    public record Treatment(ContainerLook.Well well, boolean hidden) {
        public static final Treatment HIDDEN = new Treatment(ContainerLook.Well.NONE, true);
        public static final Treatment BARE = new Treatment(ContainerLook.Well.NONE, false);
        public static final Treatment EMPTY = new Treatment(ContainerLook.Well.EMPTY, false);
        public static final Treatment FILLED = new Treatment(ContainerLook.Well.FILLED, false);
        public static final Treatment NAVIGATION = new Treatment(ContainerLook.Well.NAVIGATION, false);
    }

    /**
     * @param skyblock whether this is a SkyBlock chest menu (on SkyBlock, not the player inventory)
     * @param layout the data repository's entry for this menu type, if it has one
     * @param showFiller the player's "Filler panes" setting
     */
    public static Treatment treat(SlotView slot, boolean skyblock, Optional<MenuLayout> layout, boolean showFiller) {
        if (slot.playerInventory() || !skyblock) {
            return slot.empty() ? Treatment.EMPTY : Treatment.FILLED;
        }
        if (!slot.empty() && !showFiller && layout.isPresent() && layout.get().filler().contains(slot.index())
                && isFillerPane(slot)) {
            return Treatment.HIDDEN;
        }
        if (!slot.empty() && NAVIGATION.contains(slot.name().strip())) {
            return Treatment.NAVIGATION;
        }
        if (layout.isPresent() && layout.get().kind() == MenuLayout.Kind.BUTTONS) {
            return Treatment.BARE;
        }
        return slot.empty() ? Treatment.EMPTY : Treatment.FILLED;
    }

    /** A glass pane with a blank name: what Hypixel puts in filler slots. */
    static boolean isFillerPane(SlotView slot) {
        String id = slot.vanillaId().toLowerCase(Locale.ROOT);
        return id.endsWith("glass_pane") && slot.name().isBlank();
    }

    /** A title split into its text and an optional page indicator, from Hypixel's {@code "Pets (2/5)"}. */
    public record Title(String text, Optional<String> page) {
    }

    /** Takes a trailing {@code (2/5)} off the title as the page indicator, shown at the row's right. */
    public static Title title(String title) {
        Matcher m = PAGE.matcher(title);
        if (m.matches() && !m.group(1).isBlank()) {
            return new Title(m.group(1), Optional.of(m.group(2) + "/" + m.group(3)));
        }
        Matcher leading = LEADING_PAGE.matcher(title);
        return new Title((leading.matches() ? leading.group(1) : title).strip(), Optional.empty());
    }

    /** The layouts by menu type, for lookups per frame. A type listed twice keeps its first entry. */
    public static Map<String, MenuLayout> byType(List<MenuLayout> layouts) {
        return layouts.stream().collect(Collectors.toUnmodifiableMap(MenuLayout::type, l -> l, (a, b) -> a));
    }
}
