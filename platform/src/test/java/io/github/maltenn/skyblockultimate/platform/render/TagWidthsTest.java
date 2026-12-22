package io.github.maltenn.skyblockultimate.platform.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import org.junit.jupiter.api.Test;

class TagWidthsTest {
    private final TagWidths<Component> tags = new TagWidths<>(UnseenWork::looksSame);

    private static MutableComponent tag(String health) {
        return Component.empty().append(Component.literal("Zombie ").withStyle(ChatFormatting.RED))
                .append(Component.literal(health).withStyle(ChatFormatting.GREEN));
    }

    @Test
    void anUnchangedTagIsMeasuredOnce() {
        Component first = tag("100");
        assertSame(first, tags.same(7, first));
        tags.measured(first, 50);
        assertEquals(-1, tags.width(first), "seen once, it may change every frame");
        assertSame(first, tags.same(7, tag("100")));
        tags.measured(first, 50);
        assertSame(first, tags.same(7, tag("100")));
        assertEquals(50, tags.width(first));
    }

    @Test
    void aChangedTagIsNeverAnOldOne() {
        Component first = tags.same(7, tag("100"));
        tags.same(7, tag("100"));
        tags.measured(first, 50);
        Component next = tag("90");
        assertSame(next, tags.same(7, next));
        assertEquals(-1, tags.width(next));
        assertEquals(-1, tags.width(first), "the old tag is forgotten");
        assertNotSame(next, tags.same(8, tag("90")), "each entity has its own");
    }

    @Test
    void replacementsKeepTheirWidthUntilCleared() {
        Component replaced = tag("1.2k");
        tags.repeats(replaced);
        tags.measured(replaced, 40);
        tags.repeats(replaced);
        assertEquals(40, tags.width(replaced));
        tags.clear();
        assertEquals(-1, tags.width(replaced));
    }

    @Test
    void onlyWhatIsDrawnCounts() {
        Component plain = tag("100");
        assertTrue(UnseenWork.looksSame(plain, tag("100").withStyle(s -> s.withInsertion("id")
                .withHoverEvent(new HoverEvent.ShowText(Component.literal("hover"))))));
        assertTrue(UnseenWork.looksSame(plain, tag("100").withStyle(s -> s.withBold(false))));
        assertFalse(UnseenWork.looksSame(plain, tag("100").withStyle(ChatFormatting.BOLD)));
        assertFalse(UnseenWork.looksSame(plain, tag("100").withStyle(ChatFormatting.RED)));
        assertFalse(UnseenWork.looksSame(plain, tag("100").append("!")));
        // Inside a bold tag a part that is explicitly not bold differs from one that says nothing.
        Component inherits = Component.literal("a").withStyle(ChatFormatting.BOLD).append(Component.literal("b"));
        Component refuses = Component.literal("a").withStyle(ChatFormatting.BOLD)
                .append(Component.literal("b").withStyle(Style.EMPTY.withBold(false)));
        assertFalse(UnseenWork.looksSame(inherits, refuses));
    }
}
