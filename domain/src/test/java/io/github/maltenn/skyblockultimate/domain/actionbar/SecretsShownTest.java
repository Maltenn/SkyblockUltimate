package io.github.maltenn.skyblockultimate.domain.actionbar;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.EventPriority;
import io.github.maltenn.skyblockultimate.api.skyblock.SecretsShown;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.SimpleEventBus;
import io.github.maltenn.skyblockultimate.core.value.ValueRegistry;
import io.github.maltenn.skyblockultimate.domain.state.PublishedValues;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class SecretsShownTest {
    @Test
    void readsTheRoomsCountBesideTheStats() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var events = new SimpleEventBus(thread, (owner, during, error) -> { throw new AssertionError(error); });
        var values = new ValueRegistry(thread);
        var patterns = new PatternCatalog();
        ActionBarState.register(patterns);
        var bar = new ActionBarState(patterns, new PublishedValues(values), events);
        List<SecretsShown> seen = new ArrayList<>();
        events.subscribe(Id.of("test"), SecretsShown.class, EventPriority.NORMAL, seen::add);
        bar.accept("2484/2484❤     6/10 Secrets");
        bar.accept("2484/2484❤     562/516✎ Mana 7/10 Secrets");
        bar.accept("2484/2484❤     562/516✎ Mana");
        bar.accept("1,250/10 Secrets");
        assertEquals(List.of(new SecretsShown(6, 10), new SecretsShown(7, 10)), seen);
        assertEquals(2484L, values.get(SkyblockValues.HEALTH).orElseThrow());
    }

    /** The bar as recorded live on 2026-12-17, with a count at every gap: where Hypixel puts it is not recorded. */
    @Test
    void aCountAnywhereInTheRecordedBarHidesNoStat() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var patterns = new PatternCatalog();
        ActionBarState.register(patterns);
        String[] bar = {"5,470/5,095\uE010  9ᝐ", "926\uE008", "663/663\uE003 400\uE017", "122/122\uE028", ""};
        for (int at = 1; at < bar.length; at++) {
            for (String count : new String[] {" 3/7 Secrets ", "     3/7 Secrets     ", " 3/7 Secrets     ", "     3/7 Secrets"}) {
                String text = String.join("     ", List.of(bar).subList(0, at)) + count
                        + String.join("     ", List.of(bar).subList(at, bar.length));
                var values = new ValueRegistry(thread);
                new ActionBarState(patterns, new PublishedValues(values),
                        new SimpleEventBus(thread, (owner, during, error) -> { throw new AssertionError(error); })).accept(text);
                assertEquals(5470L, values.get(SkyblockValues.HEALTH).orElseThrow(), text);
                assertEquals(9L, values.get(SkyblockValues.ARMOR_STACKS).orElseThrow(), text);
                assertEquals(926L, values.get(SkyblockValues.DEFENSE).orElseThrow(), text);
                assertEquals(663L, values.get(SkyblockValues.MANA).orElseThrow(), text);
                assertEquals(400L, values.get(SkyblockValues.OVERFLOW_MANA).orElseThrow(), text);
                assertEquals(122L, values.get(SkyblockValues.VITALITY).orElseThrow(), text);
                assertEquals(3L, values.get(SkyblockValues.ROOM_SECRETS_FOUND).orElseThrow(), text);
                assertEquals(new ActionBarState.Stats(5470, 5095, 663, 663, 400, 926, ActionBarState.stats(patterns, text).spans()),
                        ActionBarState.stats(patterns, text), text);
            }
        }
    }

    @Test
    void aCountOneSpaceFromAStatHidesNeither() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var patterns = new PatternCatalog();
        ActionBarState.register(patterns);
        for (String text : new String[] {"2484/2484❤     562/516✎ Mana 7/10 Secrets", "2484/2484❤ 7/10 Secrets 562/516✎ Mana",
                "2,484/2,484\uE010     7/10 Secrets 562/516\uE003"}) {
            var values = new ValueRegistry(thread);
            new ActionBarState(patterns, new PublishedValues(values),
                    new SimpleEventBus(thread, (owner, during, error) -> { throw new AssertionError(error); })).accept(text);
            assertEquals(562L, values.get(SkyblockValues.MANA).orElseThrow(), text);
            assertEquals(2484L, values.get(SkyblockValues.HEALTH).orElseThrow(), text);
            assertEquals(7L, values.get(SkyblockValues.ROOM_SECRETS_FOUND).orElseThrow(), text);
            var stats = ActionBarState.stats(patterns, text);
            assertEquals(562, stats.mana(), text);
            assertEquals(2484, stats.health(), text);
            for (var span : stats.spans()) assertEquals(-1, text.substring(span.start(), span.end()).indexOf("Secrets"), text);
        }
    }
}
