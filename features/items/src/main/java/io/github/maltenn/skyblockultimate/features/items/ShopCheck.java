package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.MenuItemPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * {@link MenuItemPatterns#shop} for a menu that repaints: every line of every icon is read for it, and a repaint
 * mostly brings the same icons. An icon keeps its answer until it or an expression in force changes.
 */
final class ShopCheck {
    private static final byte NOTHING = 0;
    private static final byte SELLS = 1;
    private static final byte OFFER = 2;

    private MenuItem[] icons = new MenuItem[0];
    private byte[] answers = new byte[0];
    private Matcher offer;
    private Matcher sells;

    boolean test(Menu menu) {
        List<MenuItem> items = menu.items();
        Pattern offers = MenuItemPatterns.OFFER.compiled();
        Pattern shops = MenuItemPatterns.SHOP.compiled();
        if (items.size() != icons.length || offer == null || offer.pattern() != offers || sells.pattern() != shops) {
            icons = new MenuItem[items.size()];
            answers = new byte[items.size()];
            offer = offers.matcher("");
            sells = shops.matcher("");
        }
        boolean shop = false;
        for (int i = 0; i < icons.length; i++) {
            MenuItem item = items.get(i);
            if (item != icons[i]) {
                answers[i] = read(item);
                icons[i] = item;
            }
            if (answers[i] == OFFER) return false;
            shop |= answers[i] == SELLS;
        }
        return shop;
    }

    /** The menu closed: its icons are not kept for the next one. */
    void clear() {
        icons = new MenuItem[0];
        offer = null;
    }

    private byte read(MenuItem item) {
        String name = item.name().strip();
        if (offer.reset(name).matches()) return OFFER;
        if (sells.reset(name).matches()) return SELLS;
        List<String> lore = item.lore();
        for (int i = 0; i < lore.size(); i++) {
            if (sells.reset(lore.get(i).strip()).matches()) return SELLS;
        }
        return NOTHING;
    }
}
