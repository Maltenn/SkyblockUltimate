package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import static io.github.maltenn.skyblockultimate.features.garden.VisitorQueue.Outcome.*;

class VisitorTallyTest implements VisitorTally.Store {
    private final Map<String, Double> counts = new HashMap<>();
    private final Map<String, String> labels = new HashMap<>();
    public void add(String key, double amount) { counts.merge(key, amount, Double::sum); }
    public Optional<String> label(String key) { return Optional.ofNullable(labels.get(key)); }
    public void setLabel(String key, String value) { labels.put(key, value); }

    // SkyHanni VisitorToolTipParserTest.kt and GardenVisitorTooltipTest.kt lore, colour codes removed.
    @Test void referenceLoreKeepsBonusesAfterCopper() {
        var stay = new VisitorStay("Spaceman");
        var button = new MenuItem(29, "button", Optional.empty(), 1, "Accept Offer",
                List.of("Items Required:", " Enchanted Hay Bale x28", "", "Rewards:", " +7.2k Farming XP",
                        " +15 Garden Experience", " +23 Copper", " +10 Bits", " Jacob's Ticket", " Flowering Bouquet",
                        "", "Click to give!"));
        var menu = new Menu("", "Spaceman", Optional.empty(), 54, List.of(button));
        var offer = VisitorOffer.read(menu, "").orElseThrow();
        assertEquals(23, offer.brass());
        assertEquals(List.of("Jacob's Ticket", "Flowering Bouquet"),
                offer.rewards().stream().map(VisitorOffer.Item::name).toList());
        stay.observe(offer, menu, 0);
        assertEquals(Map.of("farming_xp", 7200L, "garden_xp", 15L, "bits", 10L), stay.bonuses());

        var hearts = new MenuItem(29, "button", Optional.empty(), 1, "Accept Offer",
                List.of("Items Required:", " Enchanted Sugar Cane x9,639", "", "Rewards:", " +100k Farming XP",
                        " +75 Garden Experience", " +150 Copper ❤", " Space Helmet", " Visitors' Gratitude ❤",
                        " Astronaut Minion Skin ❤", "", "Missing items!", "",
                        "This visitor accepts any quantity of", "the required items until you've given",
                        "the full amount!"));
        var charmed = new Menu("", "Spaceman", Optional.empty(), 54, List.of(hearts));
        var spaceman = VisitorOffer.read(charmed, "").orElseThrow();
        assertEquals(150, spaceman.brass());
        assertEquals(9639, spaceman.requests().getFirst().count());
        assertEquals(List.of("Space Helmet", "Visitors' Gratitude", "Astronaut Minion Skin"),
                spaceman.rewards().stream().map(VisitorOffer.Item::name).toList());
    }

    @Test void rewardsAndPartialDelivery() {
        var tally = new VisitorTally(this);
        var stay = new VisitorStay("Duke");
        for (int quantity : List.of(100, 30)) {
            var button = new MenuItem(2, "button", Optional.empty(), 1, "Accept Offer",
                    List.of("+2 Bits", "Items Required:", "Wheat x" + quantity, "Rewards:", "+20 Garden Experience",
                            "+18.2k Farming XP ❤", "Space Helmet", "+12 Bits", "+968 Mithril Powder",
                            "+754 Gemstone Powder", "+2 Pelts", "+150 Copper ❤", "Click to give!", "+3 Bits"));
            var menu = new Menu("", "Duke", Optional.empty(), 54, List.of(button));
            stay.observe(VisitorOffer.read(menu, "").orElseThrow(), menu, 0);
        }
        assertEquals(100, stay.offer().orElseThrow().requests().getFirst().count());
        var result = new VisitorQueue.Result(stay, ACCEPTED, "new");
        tally.record(result, Optional.of(new VisitorQuote(List.of(), List.of(), OptionalDouble.of(50),
                OptionalDouble.of(40), OptionalDouble.of(-10))), 2);
        assertEquals(-10, counts.get("profit"));
        assertEquals(50, counts.get("cost"));
        assertEquals(40, counts.get("income"));
        assertEquals(1, counts.get("accepted"));
        assertEquals(1, counts.get("rarity.new"));
        assertEquals(150, counts.get("brass"));
        assertEquals(20, counts.get("garden_xp"));
        assertEquals(18200, counts.get("farming_xp"));
        assertEquals(12, counts.get("bits"));
        assertEquals(968, counts.get("mithril"));
        assertEquals(754, counts.get("gemstone"));
        assertEquals(2, counts.get("pelts"));
        assertEquals(1, counts.get("reward.space_helmet"));
        tally.record(result, Optional.of(new VisitorQuote(List.of(), List.of(), OptionalDouble.of(50),
                OptionalDouble.empty(), OptionalDouble.empty())), 3);
        assertEquals(1, counts.get("unpriced"));
        assertEquals(50, counts.get("cost"));
        assertEquals(40, counts.get("income"));
        assertEquals(-10, counts.get("profit"));
    }

    @Test void corruptLabelsHistoryAndLimit() {
        labels.put("recent", "bad");
        labels.put("visitor.o_brien", "v1,xyz,0,0,LEFT,1");
        var tally = new VisitorTally(this);
        assertTrue(tally.history("O'Brien").isEmpty());
        var result = new VisitorQueue().accepted("O'Brien", "EXOTIC").orElseThrow();
        tally.record(result, Optional.empty(), 0);
        assertEquals(1, counts.get("rarity.exotic"));
        assertEquals(1, counts.get("unread"));
        assertEquals(1, counts.get("unpriced"));
        for (int i = 1; i <= 22; i++) {
            tally.record(new VisitorQueue.Result(result.stay(), i == 1 ? REFUSED : LEFT, ""), Optional.empty(), i);
        }
        assertEquals(1, counts.get("refused"));
        assertEquals(21, counts.get("left"));
        assertEquals(20, labels.get("recent").lines().count());
        var restored = new VisitorTally(this);
        assertEquals(22, restored.last().orElseThrow().time());
        assertEquals(new VisitorTally.History(1, 1, 21, LEFT, 22), restored.history("O'Brien").orElseThrow());
        assertEquals("madame_eleanor_q_goldsworth_iii", VisitorTally.key("Madame Eleanor Q. Goldsworth III"));
    }
}
