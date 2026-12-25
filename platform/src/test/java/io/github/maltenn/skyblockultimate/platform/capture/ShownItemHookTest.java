package io.github.maltenn.skyblockultimate.platform.capture;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.LoreEdit;
import io.github.maltenn.skyblockultimate.api.item.LoreLine;
import io.github.maltenn.skyblockultimate.api.item.LoreSpan;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.item.TooltipRegistry;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

class ShownItemHookTest {
    private final TooltipRegistry registry;

    ShownItemHookTest() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        registry = new TooltipRegistry(thread, (id, phase, error) -> fail(error));
        registry.rewriteLore(Id.of("test.lore"), (item, shift) -> Optional.of(new LoreEdit(1, 3,
                List.of(LoreLine.of(new LoreSpan("Both " + item.rarity().orElseThrow(), 0xFFAA00, true)), LoreLine.original(2)))));
    }

    @Test
    void editsTheLoreAndKeepsTheRest() {
        var hover = Component.literal("§6Hyperion\n§7Damage: +260\n§9Smite V\n§9Cleave V\n\n").append("§6§lLEGENDARY SWORD");
        var drawn = ShownItemHook.draw(hover, registry, false);
        assertEquals("Hyperion\nDamage: +260\nBoth LEGENDARY\nCleave V\n\nLEGENDARY SWORD", drawn.getString());
        assertSame(drawn, ShownItemHook.draw(hover, registry, false), "the same hover is built once");
    }

    @Test
    void otherHoversStay() {
        for (String text : List.of("Click to warp", "One\nTwo\nThree\nFour\nFive")) {
            var hover = Component.literal(text);
            assertSame(hover, ShownItemHook.draw(hover, registry, false));
        }
    }
}
