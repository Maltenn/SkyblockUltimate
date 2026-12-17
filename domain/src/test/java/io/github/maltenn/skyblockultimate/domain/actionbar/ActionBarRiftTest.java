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

class ActionBarRiftTest {
    @Test
    void readsBothGlyphsAndToleratesTwoMissingBars() {
        ClientThread thread = new ClientThread();
        thread.bindToCurrentThread();
        ValueRegistry values = new ValueRegistry(thread);
        PatternCatalog catalog = new PatternCatalog();
        ActionBarState.register(catalog);
        ActionBarState bar = new ActionBarState(catalog, new PublishedValues(values),
                new SimpleEventBus(thread, (owner, during, error) -> { throw new AssertionError(error); }));
        bar.accept("1,000/1,000\uE010     7m32s\uE020 Left     55/100\uE003");
        assertEquals(1000L, values.get(SkyblockValues.HEALTH).orElseThrow());
        assertEquals(55L, values.get(SkyblockValues.MANA).orElseThrow());
        assertEquals(452L, values.get(SkyblockValues.RIFT_SECONDS).orElseThrow());
        bar.accept("71m31sф Left     ⏣ Wizard Tower     209/209✎ Mana");
        assertEquals(4291L, values.get(SkyblockValues.RIFT_SECONDS).orElseThrow());
        bar.accept("1,000sф Left");
        assertEquals(1000L, values.get(SkyblockValues.RIFT_SECONDS).orElseThrow());
        bar.accept("45s\uE020 Left");
        assertEquals(45L, values.get(SkyblockValues.RIFT_SECONDS).orElseThrow());
        bar.accept("7m 32sф Left");
        assertEquals(452L, values.get(SkyblockValues.RIFT_SECONDS).orElseThrow());
        bar.accept("12m 0sф");
        bar.accept("other");
        bar.accept("other");
        assertEquals(720L, values.get(SkyblockValues.RIFT_SECONDS).orElseThrow());
        bar.accept("other");
        assertTrue(values.get(SkyblockValues.RIFT_SECONDS).isEmpty());
        assertFalse(values.published().contains(SkyblockValues.RIFT_SECONDS.id()));
        bar.accept("1,000m1s\uE020");
        assertEquals(60001L, values.get(SkyblockValues.RIFT_SECONDS).orElseThrow());
        bar.leaveSkyblock();
        assertTrue(values.get(SkyblockValues.RIFT_SECONDS).isEmpty());
    }
}
