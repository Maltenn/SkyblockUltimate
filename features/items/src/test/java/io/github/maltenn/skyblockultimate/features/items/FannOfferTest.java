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

class FannOfferTest {
    static MenuItem button(int slot, String... lines) {
        return new MenuItem(slot, "paper", Optional.empty(), 1, "", List.of(lines));
    }

    static MenuContents menu(List<MenuItem> buttons, SkyblockItem... pets) {
        return new MenuContents(Optional.of(new Menu("unknown", "Training Slot 2", Optional.empty(), 54, buttons)),
                List.of(pets));
    }

    static MenuContents training(String type, SkyblockItem... pets) {
        return menu(List.of(button(15, "▶ Amount of Days"), button(24, "▶ 5 Days"), button(33, "▶ " + type),
                button(22, "Will earn a total of 550,000 EXP.", "EXP Per Day: 55,000 (+10%)",
                        "22,795.5 Coins (5% off)", "5,024.3 Bits")), pets);
    }

    private static SkyblockItem pet(String type) {
        String json = """
                {"id":"PET","petInfo":{"type":"%s","tier":"LEGENDARY","exp":0}}
                """.formatted(type);
        return ItemReader.read(ItemReader.parseJson(json), "", List.of(), 1).orElseThrow();
    }

    @Test
    void readsAllSlotsAndDoesNotReapplyBonuses() {
        var bee = pet("BEE");
        var whale = pet("BLUE_WHALE");
        var offer = FannOffer.read(training("Turbo!", bee)).orElseThrow();
        assertEquals(550000, offer.earned());
        assertEquals(55000, offer.daily());
        assertEquals(22795.5, offer.coins());
        assertEquals(5024.3, offer.bits());
        assertEquals("Turbo!", offer.type());
        assertEquals(bee.pet().get(), offer.pet().get().info());
        assertNotEquals(offer, FannOffer.read(training("Light", bee)).orElseThrow());
        assertNotEquals(offer, FannOffer.read(training("Turbo!", whale)).orElseThrow());
        assertTrue(FannOffer.read(training("Turbo!", bee, whale)).orElseThrow().pet().isEmpty());
    }

    @Test
    void fallbackFreeAndMissingButtons() {
        var offer = FannOffer.read(menu(List.of(button(22, "EXP Per Day: 55,000 (+10%)"),
                button(24, "▶ 5 Days"), button(33, "▶ Free")))).orElseThrow();
        assertEquals(275000, offer.earned());
        assertEquals(0, offer.coins());
        assertEquals(0, offer.bits());
        assertTrue(offer.pet().isEmpty());
        assertTrue(FannOffer.read(menu(List.of(button(15, "Will earn a total of 55,000 EXP")))).isEmpty());
        assertTrue(FannOffer.read(menu(List.of(button(22, "139 Bits")))).isEmpty());
        assertTrue(FannOffer.read(menu(List.of(button(22, "EXP Per Day: 55,000 (+10%)")))).isEmpty());
        assertTrue(FannOffer.read(menu(List.of(button(22, "Will earn a total of 0 EXP")))).isEmpty());
        var partial = FannOffer.read(menu(List.of(button(22, "Will earn a total of 2.5M EXP", "200k Coins"))))
                .orElseThrow();
        assertEquals("", partial.type());
        assertEquals(2500000, partial.earned());
        assertEquals(200000, partial.coins());
    }

    @Test
    void untilLevelUsesSecondsEvenWithADifferentTotal() {
        for (String time : List.of("0d 0h 10m 29s", "442d 14h 26m 31s")) {
            var offer = FannOffer.read(menu(List.of(button(15, "▶ Until Specific Level"),
                    button(22, "EXP Per Day: 86,400", "Will take: " + time, "Will earn a total of 55,000 EXP"))))
                    .orElseThrow();
            assertEquals(time.startsWith("0") ? 629 : 442 * 86400 + 14 * 3600 + 26 * 60 + 31, offer.earned(), 1e-7);
        }
    }
}
