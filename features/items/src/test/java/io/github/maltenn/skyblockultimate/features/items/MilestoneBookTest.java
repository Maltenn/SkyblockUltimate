package io.github.maltenn.skyblockultimate.features.items;

import java.time.*;
import java.util.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.items.RabbitPatterns.*;
import static io.github.maltenn.skyblockultimate.features.items.StrayWatchTest.head;

class MilestoneBookTest {
    @Test
    void requirementsAndClaimFlagsAreIndependent() {
        var book = new MilestoneBook();
        book.read(new Menu(Menu.UNKNOWN, "Chocolate Factory Milestones", Optional.empty(), 54, List.of(
                head(1, "1st Chocolate Milestone", "Reach 1k Chocolate all-time to unlock"),
                head(2, "2nd Chocolate Milestone", "Reach 2k Chocolate all-time to", "Click to claim!"),
                head(3, "3rd Chocolate Milestone", "Reach 4k Chocolate all-time to"),
                head(4, "4th Chocolate Milestone", "Reach 3k Chocolate all-time to"))));
        book.read(new Menu(Menu.UNKNOWN, "Chocolate Shop Milestones", Optional.empty(), 54,
                List.of(head(3, "?", "Spend 2M Chocolate in the Chocolate"))));
        assertEquals(1, book.claimable());
        var goal = book.nextFactory(2000).orElseThrow();
        assertEquals(4, goal.number());
        assertEquals(3000, goal.requirement());
        assertEquals(4, MilestoneBook.secondsTo(goal, new ChocolateWallet.Estimate(
                2000, OptionalDouble.of(300), Duration.ZERO, false)).orElseThrow());
        assertEquals(500000, book.nextShop(1500000).orElseThrow().requirement() - 1500000);
        var restored = MilestoneBook.decode(book.encode());
        assertEquals(goal, restored.nextFactory(2000).orElseThrow());
        assertEquals(0, restored.claimable());
        assertTrue(restored.nextFactory(4000).isEmpty());
    }
}
