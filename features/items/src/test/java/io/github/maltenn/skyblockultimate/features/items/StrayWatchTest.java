package io.github.maltenn.skyblockultimate.features.items;

import java.time.*;
import java.util.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.items.RabbitPatterns.*;

class StrayWatchTest {
    private final StrayWatch watch = new StrayWatch();
    private final MenuItem normal = head(0, "CLICK ME!");
    private final MenuItem pane = new MenuItem(0, "minecraft:black_stained_glass_pane", Optional.empty(), 1, "", List.of());

    static MenuItem head(int slot, String name, String... lore) {
        return new MenuItem(slot, "minecraft:player_head", Optional.empty(), 1, name, List.of(lore));
    }

    private List<StrayWatch.Event> update(long millis, MenuItem... items) {
        return watch.update(List.of(items), OptionalDouble.of(100), millis);
    }

    @Test
    void eachNewSlotOnly() {
        var gold = head(26, "Golden Rabbit - Side Dish");
        assertEquals(List.of(new StrayWatch.Seen(0, false, "normal"), new StrayWatch.Seen(26, true, "side_dish")),
                update(0, normal, gold, head(13, "CLICK ME!"), head(27, "CLICK ME!"),
                        new MenuItem(1, "paper", Optional.empty(), 1, "CLICK ME!", List.of())));
        for (int i = 1; i < 20; i++) assertTrue(update(i * 1000, normal, gold).isEmpty());
        var caught = (StrayWatch.Caught) update(21000, normal, head(26, "Golden Rabbit CAUGHT!")).getFirst();
        assertEquals("side_dish", caught.goldenKind());
    }

    @Test
    void joinLoreAndCountOnceUntilReplaced() {
        update(0, normal);
        var item = head(0, "Mandy CAUGHT!", " You caught a stray Mandy ", " ", "and gained +283,574 Chocolate!");
        assertEquals(List.of(new StrayWatch.Caught(0, "Mandy", "normal", 283574, "")), update(10, item));
        assertTrue(update(20, item).isEmpty());
        assertTrue(update(30, pane).isEmpty());
        assertEquals(1, update(40, item).size());
    }

    @Test
    void disappearanceRequiresEvidenceAndGracePeriod() {
        update(0, normal);
        assertTrue(update(2000, pane).isEmpty());
        assertTrue(update(2999, normal).isEmpty());
        assertTrue(update(4000, pane).isEmpty());
        assertEquals(List.of(new StrayWatch.Escaped(0, false)), watch.expire(5000));
        assertTrue(watch.expire(6000).isEmpty());
        update(7000, normal);
        update(7100, pane);
        watch.reset();
        assertTrue(update(9000, pane).isEmpty());
    }

    private void reward(String lore, String kind, long amount) {
        watch.reset();
        boolean gold = lore.contains("Golden Rabbit");
        var item = head(1, (gold ? "Golden Rabbit" : "Fish the Rabbit") + " CAUGHT!", lore);
        var caught = (StrayWatch.Caught) update(0, item).getFirst();
        assertEquals(kind, caught.goldenKind());
        assertEquals(amount, caught.chocolate());
    }

    @Test
    void variantsAndUnknownRewards() {
        String lump = STRAY_GOLDEN_REWARD.examples().getFirst();
        reward(lump.replace("13,566,571", "48,100"), "jackpot", 48100);
        reward(lump.replace("13,566,571", "47,520"), "jackpot", 47520);
        reward(lump.replace("13,566,571", "48,481"), "golden", 48481);
        reward(lump.replace("13,566,571", "149,000"), "mountain", 149000);
        reward(lump, "golden", 13566571);
        reward(STRAY_GOLDEN_CLICK.examples().getFirst(), "golden_click", 0);
        reward(STRAY_HOARD.examples().getFirst(), "stampede", 0);
        reward(STRAY_DORADO.examples().get(0), "dorado", 313780);
        reward(STRAY_DORADO.examples().get(1), "dorado", 0);
        reward(STRAY_DORADO.examples().get(2), "dorado", 324364585);
        reward(STRAY_FISH.examples().getFirst(), "", 55935257);
        reward(STRAY_FISH.examples().getLast(), "", 0);
        reward("unknown", "", 0);
    }
}
