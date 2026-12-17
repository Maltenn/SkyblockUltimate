package io.github.maltenn.skyblockultimate.domain.actionbar;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.EventPriority;
import io.github.maltenn.skyblockultimate.api.skyblock.AbilityUsed;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.SimpleEventBus;
import io.github.maltenn.skyblockultimate.core.value.ValueRegistry;
import io.github.maltenn.skyblockultimate.domain.state.PublishedValues;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ActionBarAbilityTest {
    @Test
    void repeatsResetOnGapAndLeaveWithoutChangingStats() {
        ClientThread thread = new ClientThread();
        thread.bindToCurrentThread();
        var values = new ValueRegistry(thread);
        var catalog = new PatternCatalog();
        ActionBarState.register(catalog);
        var bus = new SimpleEventBus(thread, (owner, during, error) -> { throw new AssertionError(error); });
        var events = new ArrayList<AbilityUsed>();
        bus.subscribe(Id.of("test"), AbilityUsed.class, EventPriority.NORMAL, events::add);
        var bar = new ActionBarState(catalog, new PublishedValues(values), bus);
        String text = "3,848/3,473     -24 Mana (Instant Transmission)     2,507/2,507";
        bar.accept(text);
        bar.accept(text);
        var use = new AbilityUsed("Instant Transmission", 24);
        assertEquals(List.of(use), events);
        bar.accept("3,848/3,473\uE010     2,507/2,507\uE003");
        bar.accept(text);
        assertEquals(List.of(use, use), events);
        bar.accept("3,848/3,473\uE010     -1,200 Mana (Wither Impact)     2,507/2,507\uE003");
        assertEquals(new AbilityUsed("Wither Impact", 1200), events.getLast());
        assertEquals(3848L, values.get(SkyblockValues.HEALTH).orElseThrow());
        assertEquals(2507L, values.get(SkyblockValues.MANA).orElseThrow());
        bar.accept("-24\uE003 (Instant Transmission)");
        bar.leaveSkyblock();
        bar.accept("-24\uE003 (Instant Transmission)");
        bar.accept("-24 Mana\uE003 (Instant Transmission)");
        assertEquals(List.of(use, use, use), events.subList(3, events.size()));
    }
}
