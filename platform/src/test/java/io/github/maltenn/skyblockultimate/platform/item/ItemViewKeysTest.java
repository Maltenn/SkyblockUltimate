package io.github.maltenn.skyblockultimate.platform.item;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

class ItemViewKeysTest {
    private static List<String> kept(String... lines) {
        var all = new ArrayList<>(List.of(lines));
        ItemViewKeys.keepName(all, Function.identity(), line -> line.matches("-{6,}"));
        return all;
    }

    @Test
    void onlyTheNameStays() {
        assertEquals(List.of("Hyperion"), kept("Hyperion", "Damage: +260", "MYTHIC SWORD"));
        assertEquals(List.of("Hyperion"), kept("Hyperion"));
        assertEquals(List.of(), kept());
    }

    @Test
    void anAuctionKeepsItsPriceAndSeller() {
        assertEquals(List.of("Hyperion", "-----------------", "Seller: Someone", "Buy it now: 900,000,000 coins"),
                kept("Hyperion", "Damage: +260", "-----------------", "Seller: Someone", "Buy it now: 900,000,000 coins"));
    }

    @Test
    void aComparisonKeepsTheRarityAndWhatTheMenuWrote() {
        assertEquals(List.of("Hyperion", "MYTHIC SWORD", "Buy it now: 900,000,000 coins"),
                foot("Hyperion", "Damage: +260", "", "MYTHIC SWORD", "Buy it now: 900,000,000 coins"));
        assertEquals(List.of("Hyperion"), foot("Hyperion", "Damage: +260"));
        assertEquals(List.of("Hyperion"), foot("Hyperion"));
    }

    private static List<String> foot(String... lines) {
        var all = new ArrayList<>(List.of(lines));
        ItemViewKeys.keepFoot(all, Function.identity(), below -> {
            int at = below.indexOf("MYTHIC SWORD");
            return at < 0 ? OptionalInt.empty() : OptionalInt.of(at);
        });
        return all;
    }
}
