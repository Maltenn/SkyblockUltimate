package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.AbilityCooldowns;
import io.github.maltenn.skyblockultimate.api.item.AbilityCooldowns.Entry;
import io.github.maltenn.skyblockultimate.api.item.ItemBar;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class CooldownViewTest {
    private static final Entry SPELL = new Entry("Wave", "STAFF", 0, 10000);

    private CooldownView view(long now, boolean tint, Entry... entries) {
        var options = new CooldownView.Options(true, true, tint, true, true, 2000, 1, 2, 3);
        return CooldownView.of(new AbilityCooldowns(List.of(entries)), "STAFF", now,
                Map.of("STAFF", 12000L), Map.of("STAFF", "Wave"), options);
    }

    private void empty(CooldownView view) {
        assertTrue(view.bar().isEmpty());
        assertTrue(view.slot().isEmpty());
        assertTrue(view.tooltip().isEmpty());
    }

    @Test
    void filtersMissingShortExpiredAndUnrelatedTimers() {
        empty(view(0, false));
        empty(view(0, false, new Entry("Mining", "", 0, 5000),
                new Entry("Leap", "OTHER", 0, 5000), new Entry("Swing", "STAFF", 0, 1999)));
        empty(view(10000, false, SPELL));
    }

    @Test
    void recoveryAndUrgencyFollowDeadline() {
        assertEquals(new ItemBar(0, 1), view(0, false, SPELL).bar().orElseThrow());
        assertEquals(new ItemBar(.5f, 1), view(5000, false, SPELL).bar().orElseThrow());
        assertEquals(new ItemBar(.7f, 2), view(7000, false, SPELL).bar().orElseThrow());
        assertEquals(new ItemBar(.9999f, 2), view(9999, false, SPELL).bar().orElseThrow());
        assertEquals(SlotDecoration.text("4s", SlotText.GOLD), view(6999, false, SPELL).slot().orElseThrow());
        assertEquals(SlotDecoration.text("3s", SlotText.RED), view(7000, false, SPELL).slot().orElseThrow());
    }

    @Test
    void textChangesOnTheSecondOfAnyTimer() {
        var options = new CooldownView.Options(true, true, false, true, true, 2000, 1, 2, 3);
        assertEquals(1000, CooldownView.nextText(new AbilityCooldowns(List.of(SPELL)), 0, options));
        assertEquals(1000, CooldownView.nextText(new AbilityCooldowns(List.of(SPELL)), 999, options));
        assertEquals(10_000, CooldownView.nextText(new AbilityCooldowns(List.of(SPELL)), 9001, options));
        assertEquals(500, CooldownView.nextText(new AbilityCooldowns(List.of(SPELL,
                new Entry("Jump", "BOOTS", 0, 12_500))), 0, options));
        assertEquals(30_000, CooldownView.nextText(new AbilityCooldowns(List.of(
                new Entry("Slam", "SWORD", 0, 90_000))), 0, options));
        assertEquals(Long.MAX_VALUE, CooldownView.nextText(new AbilityCooldowns(List.of(SPELL,
                new Entry("Swing", "STAFF", 0, 1999), new Entry("Mining", "", 0, 90_000))), 10_000, options));
    }

    @Test
    void nextAbilityOwnsSlotButBothAppearInTooltip() {
        var view = view(1000, true, new Entry("Jump", "STAFF", 0, 3000), SPELL);
        var slot = view.slot().orElseThrow();
        assertEquals("2s", slot.text().orElseThrow());
        assertEquals(0x40FF5555, slot.highlight().orElseThrow());
        assertEquals(List.of(new TooltipLine("Jump: ready in 2s", TooltipLine.GOLD),
                new TooltipLine("Wave: ready in 9s", TooltipLine.GOLD)), view.tooltip());
    }

    @Test
    void readyFlashHasNoCount() {
        var view = view(13499, false);
        assertEquals(new ItemBar(1, 3), view.bar().orElseThrow());
        assertTrue(view.slot().isEmpty());
        assertEquals(List.of(new TooltipLine("Wave: ready", TooltipLine.GREEN)), view.tooltip());
        empty(view(13500, false));
    }
}
