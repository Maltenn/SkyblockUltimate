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

class ActionBarVitalityTest {
    @Test
    void readsVitalityWithoutConsumingItsSpan() {
        ClientThread thread = new ClientThread();
        thread.bindToCurrentThread();
        ValueRegistry values = new ValueRegistry(thread);
        PatternCatalog catalog = new PatternCatalog();
        ActionBarState.register(catalog);
        ActionBarState bar = new ActionBarState(catalog, new PublishedValues(values),
                new SimpleEventBus(thread, (owner, during, error) -> { throw new AssertionError(error); }));
        String line = "1605/1305❤  270❈ Defense  85/100\uE028  548/548✎ 200ʬ";
        bar.accept(line);
        assertEquals(85L, values.get(SkyblockValues.VITALITY).orElseThrow());
        assertEquals(100L, values.get(SkyblockValues.MAX_VITALITY).orElseThrow());
        assertEquals(1605L, values.get(SkyblockValues.HEALTH).orElseThrow());
        assertEquals(270L, values.get(SkyblockValues.DEFENSE).orElseThrow());
        assertEquals(548L, values.get(SkyblockValues.MANA).orElseThrow());
        assertEquals(ActionBarState.stats(catalog, line.replace("85/100\uE028", "unknown")),
                ActionBarState.stats(catalog, line));
        bar.accept("other");
        bar.accept("other");
        assertTrue(values.get(SkyblockValues.VITALITY).isPresent());
        bar.accept("other");
        assertTrue(values.get(SkyblockValues.VITALITY).isEmpty());
        assertTrue(values.get(SkyblockValues.MAX_VITALITY).isEmpty());
        bar.accept("1,250/2,500\uE028");
        assertEquals(1250L, values.get(SkyblockValues.VITALITY).orElseThrow());
        bar.leaveSkyblock();
        assertTrue(values.get(SkyblockValues.VITALITY).isEmpty());
        assertTrue(values.get(SkyblockValues.MAX_VITALITY).isEmpty());
    }

    @Test
    void readsTheSecretsOfADungeonRoom() {
        ClientThread thread = new ClientThread();
        thread.bindToCurrentThread();
        ValueRegistry values = new ValueRegistry(thread);
        PatternCatalog catalog = new PatternCatalog();
        ActionBarState.register(catalog);
        ActionBarState bar = new ActionBarState(catalog, new PublishedValues(values),
                new SimpleEventBus(thread, (owner, during, error) -> { throw new AssertionError(error); }));
        bar.accept("934/1086❤     3/7 Secrets     562/516✎ Mana");
        assertEquals(3L, values.get(SkyblockValues.ROOM_SECRETS_FOUND).orElseThrow());
        assertEquals(7L, values.get(SkyblockValues.ROOM_SECRETS_TOTAL).orElseThrow());
        assertEquals(934L, values.get(SkyblockValues.HEALTH).orElseThrow());
        assertEquals(562L, values.get(SkyblockValues.MANA).orElseThrow());
        for (int i = 0; i < 3; i++) {
            assertTrue(values.get(SkyblockValues.ROOM_SECRETS_TOTAL).isPresent());
            bar.accept("934/1086❤     562/516✎ Mana");
        }
        assertTrue(values.get(SkyblockValues.ROOM_SECRETS_FOUND).isEmpty());
        assertTrue(values.get(SkyblockValues.ROOM_SECRETS_TOTAL).isEmpty());
    }

    @Test
    void glyphSeparatesHealthManaAndVitality() {
        for (var stat : java.util.List.of(ActionBarState.HEALTH, ActionBarState.MANA)) {
            for (String example : stat.examples()) {
                assertFalse(ActionBarState.VITALITY.compiled().matcher(example).matches());
            }
            for (String example : ActionBarState.VITALITY.examples()) {
                assertFalse(stat.compiled().matcher(example).matches());
            }
        }
    }
}
