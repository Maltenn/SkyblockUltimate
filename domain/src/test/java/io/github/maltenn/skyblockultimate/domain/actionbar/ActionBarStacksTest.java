package io.github.maltenn.skyblockultimate.domain.actionbar;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.SimpleEventBus;
import io.github.maltenn.skyblockultimate.core.value.ValueRegistry;
import io.github.maltenn.skyblockultimate.domain.state.PublishedValues;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import org.junit.jupiter.api.Test;

class ActionBarStacksTest {
    @Test
    void readsAllSymbolsAndToleratesTwoMissingBars() {
        ClientThread thread = new ClientThread();
        thread.bindToCurrentThread();
        ValueRegistry values = new ValueRegistry(thread);
        PatternCatalog catalog = new PatternCatalog();
        ActionBarState.register(catalog);
        ActionBarState bar = new ActionBarState(catalog, new PublishedValues(values),
                new SimpleEventBus(thread, (owner, during, error) -> { throw new AssertionError(error); }));
        bar.accept("6,171/4,422❤  10ᝐ     1,295❈ Defense     525/1,355✎ 400ʬ");
        assertEquals(10L, values.get(SkyblockValues.ARMOR_STACKS).orElseThrow());
        bar.accept("6,171/4,422❤  5ᝐ     -150 Mana (Wither Impact)     1,016/1,355✎ 400ʬ");
        assertEquals(5L, values.get(SkyblockValues.ARMOR_STACKS).orElseThrow());
        for (String example : ActionBarState.ARMOR_STACK.examples()) {
            bar.accept(example);
            var match = catalog.compiled(ActionBarState.ARMOR_STACK).matcher(example);
            assertTrue(match.matches());
            assertEquals(match.group("symbol"), values.get(SkyblockValues.ARMOR_STACK_SYMBOL).orElseThrow());
            assertEquals(Long.parseLong(match.group("count")), values.get(SkyblockValues.ARMOR_STACKS).orElseThrow());
        }
        bar.accept("other");
        bar.accept("other");
        assertEquals(2L, values.get(SkyblockValues.ARMOR_STACKS).orElseThrow());
        bar.accept("other");
        assertTrue(values.get(SkyblockValues.ARMOR_STACKS).isEmpty());
        assertTrue(values.get(SkyblockValues.ARMOR_STACK_SYMBOL).isEmpty());
        bar.accept("3⁑");
        bar.leaveSkyblock();
        assertTrue(values.get(SkyblockValues.ARMOR_STACKS).isEmpty());
    }

    @Test
    void rejectsStatsAndTags() {
        var pattern = ActionBarState.ARMOR_STACK.compiled();
        for (var stat : java.util.List.of(ActionBarState.HEALTH, ActionBarState.DEFENSE, ActionBarState.MANA)) {
            for (String example : stat.examples()) assertFalse(pattern.matcher(example).matches());
        }
        assertFalse(pattern.matcher("5|").matches());
        assertFalse(pattern.matcher("Bloodfiend III 312/1,800❤ ҉").matches());
    }
}
