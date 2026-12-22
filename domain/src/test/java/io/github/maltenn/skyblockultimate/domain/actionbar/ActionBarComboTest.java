package io.github.maltenn.skyblockultimate.domain.actionbar;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.EventPriority;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.ComboBar;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.SimpleEventBus;
import io.github.maltenn.skyblockultimate.core.value.ValueRegistry;
import io.github.maltenn.skyblockultimate.domain.state.PublishedValues;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ActionBarComboTest {
    @Test
    void coloursAndHitsAreIndependent() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var events = new SimpleEventBus(thread, (owner, during, error) -> { throw new AssertionError(error); });
        var values = new ValueRegistry(thread);
        var patterns = new PatternCatalog();
        ActionBarState.register(patterns);
        var bar = new ActionBarState(patterns, new PublishedValues(values), events);
        List<ComboBar> seen = new ArrayList<>();
        events.subscribe(Id.of("test"), ComboBar.class, EventPriority.NORMAL, seen::add);
        String[] samples = {
            "§a[⬛⬛⬛⬜§c⬜ §e§lx2 §c⬜⬜⬜⬜⬜]", "§c[⬜⬜⬜⬜⬜ §e§lx1 §c⬜⬜⬜⬜⬜]",
            "§a[⬛⬛⬛⬛§c⬛ §e§lx1 §c⬛⬜⬜⬜⬜]", "§a[⬛⬛⬛⬛⬛ §e§lx1 §a⬛§c⬛⬛⬜⬜]",
            "§a[⬛⬛⬛⬛⬛ §e§lx1 §c§c⬛⬛⬜⬜⬜]", "§a[⬛⬛⬛§c⬛⬛ §e§lx2 §c⬛⬛⬛⬜⬜]"
        };
        for (int i = 0; i < samples.length; i++) {
            String plain = ActionBarState.RIFT_COMBO.examples().get(i);
            bar.accept("395/500❤   [other]  " + plain + "  45sф Left",
                    "§c395/500❤   [other]  " + samples[i] + "  45sф Left");
        }
        assertEquals(List.of(new ComboBar(2, 3, 4, 10), new ComboBar(1, 0, 0, 10),
                new ComboBar(1, 6, 4, 10), new ComboBar(1, 8, 6, 10),
                new ComboBar(1, 7, 5, 10), new ComboBar(2, 8, 3, 10)), seen);
        assertEquals(395L, values.get(SkyblockValues.HEALTH).orElseThrow());
        assertEquals(45L, values.get(SkyblockValues.RIFT_SECONDS).orElseThrow());
        seen.clear();
        String plain = "[⬛⬛⬛⬜⬜ x2 ⬜⬜⬜⬜⬜]";
        bar.accept(plain);
        bar.accept(plain, plain);
        bar.accept(plain, "§a[⬛§l⬛§r⬛⬜⬜ x2 §c⬜⬜⬜⬜⬜]");
        bar.accept("[other]  [⬛⬛⬛⬜ x2 ⬜⬜⬜⬜⬜]  [⬛⬛⬛⬜⬜ x2 ⬜⬜⬜⬜]");
        assertEquals(List.of(new ComboBar(2, 3, -1, 10), new ComboBar(2, 3, -1, 10),
                new ComboBar(2, 3, 2, 10)), seen);
    }
}
