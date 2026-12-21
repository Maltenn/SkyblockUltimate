package io.github.maltenn.skyblockultimate.domain.actionbar;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.EventPriority;
import io.github.maltenn.skyblockultimate.api.skyblock.RagnarockCast;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.SimpleEventBus;
import io.github.maltenn.skyblockultimate.core.value.ValueRegistry;
import io.github.maltenn.skyblockultimate.domain.state.PublishedValues;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ActionBarRagnarockTest {
    @Test
    void castStatesArePostedOnChangeOnly() {
        ClientThread thread = new ClientThread();
        thread.bindToCurrentThread();
        var catalog = new PatternCatalog();
        ActionBarState.register(catalog);
        var bus = new SimpleEventBus(thread, (owner, during, error) -> { throw new AssertionError(error); });
        var events = new ArrayList<String>();
        bus.subscribe(Id.of("test"), RagnarockCast.class, EventPriority.NORMAL, e -> events.add(e.state()));
        var bar = new ActionBarState(catalog, new PublishedValues(new ValueRegistry(thread)), bus);
        bar.accept("5,470/5,095\uE010     CASTING IN 3s     663/663\uE003 400\uE017");
        bar.accept("5,470/5,095\uE010     CASTING IN 2s     663/663\uE003 400\uE017");
        bar.accept("5,470/5,095\uE010     CASTING     663/663\uE003 400\uE017");
        bar.accept("5,470/5,095\uE010     663/663\uE003 400\uE017");
        bar.accept("5,470/5,095\uE010     CANCELLED     663/663\uE003 400\uE017");
        assertEquals(List.of("CASTING IN", "CASTING", "CANCELLED"), events);
    }
}
