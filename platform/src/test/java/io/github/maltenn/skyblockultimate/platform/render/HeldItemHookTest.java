package io.github.maltenn.skyblockultimate.platform.render;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class HeldItemHookTest {
    @Test
    void rightClickAbilityCanFollowOtherAbilities() {
        assertTrue(HeldItemHook.rightClick(List.of("Ability: Party Time!", "Ability: Wither Impact  RIGHT CLICK")));
        assertTrue(HeldItemHook.rightClick(List.of("⦾ Ability: Wither Impact  RIGHT CLICK")));
        assertTrue(HeldItemHook.rightClick(List.of("Ability: Mining Speed Boost  SNEAK RIGHT CLICK")));
        assertFalse(HeldItemHook.rightClick(List.of("Ability: Party Time!", "Ability: Wither Impact  LEFT CLICK",
                "Ability: Mining Speed Boost  SNEAK LEFT CLICK", "RIGHT CLICK")));
    }
}
