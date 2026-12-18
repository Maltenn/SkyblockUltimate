package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class GeorgeOfferTest {
    static SkyblockItem pet(String type, String fields) {
        String json = """
                {"id":"PET","petInfo":{"type":"%s","tier":"COMMON"%s}}
                """.formatted(type, fields);
        return ItemReader.read(ItemReader.parseJson(json), type, List.of("999 coins"), 1).orElseThrow();
    }

    static MenuContents menu(String title, String line, SkyblockItem... items) {
        var button = new MenuItem(41, "egg", Optional.empty(), 1, "Offer", List.of(line));
        return new MenuContents(Optional.of(new Menu("unknown", title, Optional.empty(), 54, List.of(button))),
                List.of(items));
    }

    @Test
    void onePetOnePrice() {
        var pet = pet("BEE", "");
        for (String number : List.of("2,000", "2k", "1.5M", "10000")) {
            long expected = number.equals("1.5M") ? 1500000 : number.equals("10000") ? 10000 : 2000;
            assertEquals(new GeorgeOffer.Read("BEE;0", expected),
                    GeorgeOffer.read(menu("Offer Pets", number + " Coins", pet)).orElseThrow());
        }
        var item = ItemReader.read(ItemReader.parseJson("{\"id\":\"BUTTON\"}"), "2k coins",
                List.of("2,000 coins"), 1).orElseThrow();
        assertTrue(GeorgeOffer.read(menu("Offer Pets", "", pet, item)).isPresent());
        assertTrue(GeorgeOffer.read(menu("Offer Pets", "100 coins", pet, item)).isEmpty());
    }

    @Test
    void refusesToGuess() {
        var pet = pet("BEE", "");
        for (String title : List.of("Pets", "Offer Pets (2/2)")) {
            assertTrue(GeorgeOffer.read(menu(title, "200 coins", pet)).isEmpty());
        }
        assertTrue(GeorgeOffer.read(menu("Offer Pets", "200 coins")).isEmpty());
        assertTrue(GeorgeOffer.read(menu("Offer Pets", "200 coins", pet, pet)).isEmpty());
        for (String line : List.of("", "0 coins", "0.5 coins", "10001M coins", "999999999999999999999 coins")) {
            assertTrue(GeorgeOffer.read(menu("Offer Pets", line, pet)).isEmpty());
        }
    }
}
