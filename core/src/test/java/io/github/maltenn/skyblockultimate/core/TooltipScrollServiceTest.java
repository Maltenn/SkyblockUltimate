package io.github.maltenn.skyblockultimate.core;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.TooltipScroll;
import io.github.maltenn.skyblockultimate.core.value.ValueRegistry;
import java.nio.file.Path;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TooltipScrollServiceTest {
    @Test
    void delegatesOnlyWhenInstalled(@TempDir Path folder) {
        var kernel = new Kernel(List.of(), (owner, during, error) -> fail(error));
        var services = new StandardServices(kernel, new ValueRegistry(kernel.clientThread()),
                widget -> () -> {}, InstantSource.system(), folder, Runnable::run, message -> fail(message));
        var view = kernel.services().get(TooltipScroll.class);
        var rules = new TooltipScroll.Rules(1, true);
        assertEquals(5, rules.step());
        assertFalse(view.available());
        view.allow(rules).close();
        var open = new ArrayList<TooltipScroll.Rules>();
        services.setTooltipScroll(new TooltipScroll() {
            public boolean available() { return true; }
            public Subscription allow(Rules requested) {
                open.add(requested);
                return open::clear;
            }
        });
        assertTrue(view.available());
        var handle = view.allow(rules);
        assertEquals(List.of(rules), open);
        handle.close();
        assertTrue(open.isEmpty());
    }
}
