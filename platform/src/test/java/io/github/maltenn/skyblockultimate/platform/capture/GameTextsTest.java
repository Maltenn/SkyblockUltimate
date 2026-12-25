package io.github.maltenn.skyblockultimate.platform.capture;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import org.junit.jupiter.api.Test;

class GameTextsTest {
    private static Component part(String text) {
        return Component.literal("part").withStyle(style ->
                style.withHoverEvent(new HoverEvent.ShowText(Component.literal(text))));
    }

    @Test
    void collectsNestedSiblingsInOrderAndDropsOnlyAdjacentRepeats() {
        var root = Component.empty().append(part("§aAdded")).append(part("Added"))
                .append(Component.empty().append(part("Removed"))).append(part("Added"));
        assertEquals(List.of("Added", "Removed", "Added"), GameTexts.hovers(root));
    }

    @Test
    void boundsDetail() {
        var root = Component.empty().append(part("a".repeat(4500)));
        for (int i = 0; i < 10; i++) root.append(part(Integer.toString(i)));
        List<String> hover = GameTexts.hovers(root);
        assertEquals(8, hover.size());
        assertEquals(4000, hover.getFirst().length());
        assertEquals("6", hover.getLast());
    }

    @Test
    void aTitleReadsAsTheMenuStateHoldsIt() {
        assertEquals("Auctions Browser", GameTexts.title(Component.literal("§8Auctions\u00a0Browser \ue003")));
        assertEquals("(1/2) Pets", GameTexts.title(Component.literal("(1/2) ").append(Component.literal("Pets"))));
        assertEquals("", GameTexts.title(null));
    }
}
