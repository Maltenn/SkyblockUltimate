package io.github.maltenn.skyblockultimate.core.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.util.List;
import org.junit.jupiter.api.Test;

class CardIconsTest {
    private static String item(String card) {
        return CardIcons.of(Id.of(card)).item();
    }

    @Test
    void coinsAreOurCoinAndTheScoreKeepsItsStar() {
        for (String card : List.of("combat.kuudra_profit", "combat.slayer_profit", "everyday.coin_tracker",
                "everyday.networth", "items.bazaar_flip")) {
            assertEquals(Ui.COIN, item(card), card);
        }
        assertNotEquals(item("dungeons.score"), item("dungeons.starred"));
        assertNotEquals("minecraft:shield", item("dungeons.teammates"), "a shield looks like a plank at this size");
    }
}
