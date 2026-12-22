package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.MenuScaleTable.*;
import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class MenuScaleTableTest {
    @Test
    void skipsBadPairsAndLimitsEntries() {
        var map = parse("Bazaar_item=1.24;!!=1;low=.49;high=2.01;x=NaN;bad;bad=a;player_inventory=1");
        assertEquals("bazaar_item=1.25;player_inventory=1.00", format(map));
        assertEquals("player_inventory=0.75", format(with(without(map, "BAZAAR_ITEM"), "player_inventory", .75)));
        assertEquals(2, map.size());
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < 80; i++) text.append("menu_").append(i).append("=1;");
        assertEquals(64, parse(text.toString()).size());
    }
}
