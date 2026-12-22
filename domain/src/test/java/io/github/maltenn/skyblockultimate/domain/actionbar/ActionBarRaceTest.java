package io.github.maltenn.skyblockultimate.domain.actionbar;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.SimpleEventBus;
import io.github.maltenn.skyblockultimate.core.value.ValueRegistry;
import io.github.maltenn.skyblockultimate.domain.state.PublishedValues;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import org.junit.jupiter.api.Test;

class ActionBarRaceTest {
    @Test
    void readsOnlyRaceSegments() {
        ClientThread thread = new ClientThread();
        thread.bindToCurrentThread();
        ValueRegistry values = new ValueRegistry(thread);
        PatternCatalog catalog = new PatternCatalog();
        ActionBarState.register(catalog);
        ActionBarState bar = new ActionBarState(catalog, new PublishedValues(values),
                new SimpleEventBus(thread, (owner, during, error) -> { throw new AssertionError(error); }));
        bar.accept("PRECURSOR RUINS 00:05.443");
        bar.accept("RIFT RACING Race started! Good luck!");
        bar.accept("Precursor Ruins Race 00:05.443");
        assertTrue(values.get(SkyblockValues.RACE).isEmpty());
        bar.accept("PRECURSOR RUINS RACE 00:05.443            1577/1577\uE003 Mana");
        assertEquals("Precursor Ruins", values.get(SkyblockValues.RACE).orElseThrow());
        assertEquals(5443L, values.get(SkyblockValues.RACE_MILLIS).orElseThrow());
        bar.accept("KING'S ROAD RACE 1:02:05.443");
        bar.accept("other");
        bar.accept("other");
        assertEquals("King's Road", values.get(SkyblockValues.RACE).orElseThrow());
        assertEquals(3725443L, values.get(SkyblockValues.RACE_MILLIS).orElseThrow());
        bar.accept("other");
        assertTrue(values.get(SkyblockValues.RACE).isEmpty());
        assertTrue(values.get(SkyblockValues.RACE_MILLIS).isEmpty());
        bar.accept("PRECURSOR RUINS RACE 00:05.443");
        bar.leaveSkyblock();
        assertTrue(values.get(SkyblockValues.RACE).isEmpty());
        assertTrue(values.get(SkyblockValues.RACE_MILLIS).isEmpty());
    }
}
