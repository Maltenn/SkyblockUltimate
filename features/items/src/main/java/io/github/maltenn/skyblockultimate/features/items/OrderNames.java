package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.Party;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.BitSet;
import java.util.Optional;

/** Which tooltip lines of a Bazaar order only name players: whose it is, and who traded with it. */
final class OrderNames {
    private static final BitSet NONE = new BitSet();

    private final Settings settings;
    private final Party party;
    private Menu read;
    private boolean ours;

    OrderNames(Settings settings, Party party) {
        this.settings = settings;
        this.party = party;
    }

    BitSet hidden(Menu menu, MenuItem item) {
        boolean owner = settings.get(BazaarWatch.HIDE_OWNER);
        boolean partners = settings.get(BazaarWatch.HIDE_PARTNERS);
        if (!owner && !partners || !OrderPatterns.MENU_TITLE.test(menu.title())
                || !OrderPatterns.NAME.compiled().matcher(item.name().strip()).matches()) return NONE;
        var lines = new BitSet();
        if (partners) block(item, OrderPatterns.PARTNERS, lines);
        if (owner && ours(menu)) block(item, OrderPatterns.OWNER, lines);
        return lines;
    }

    /** From the heading to the blank line after it, or to the end. */
    private static void block(MenuItem item, TextPattern heading, BitSet lines) {
        var lore = item.lore();
        for (int i = 0; i < lore.size(); i++) {
            if (!heading.compiled().matcher(lore.get(i).strip()).matches()) continue;
            int end = i;
            while (end < lore.size() && !lore.get(end).isBlank()) end++;
            lines.set(i, Math.min(end + 1, lore.size()));
            return;
        }
    }

    /** In a co-op the owner matters as soon as one order belongs to somebody else. */
    private boolean ours(Menu menu) {
        if (menu == read) return ours;
        read = menu;
        var me = party.localName();
        ours = me.isPresent() && menu.items().stream().filter(item -> item.slot() < menu.slots())
                .map(OrderLore::read).flatMap(Optional::stream).map(OrderLore.OrderLine::owner).flatMap(Optional::stream)
                .allMatch(me.get()::equalsIgnoreCase);
        return ours;
    }
}
