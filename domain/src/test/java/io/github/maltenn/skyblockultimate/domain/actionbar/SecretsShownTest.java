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
