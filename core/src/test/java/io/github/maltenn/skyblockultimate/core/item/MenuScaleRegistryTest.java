package io.github.maltenn.skyblockultimate.core.item;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.MenuScale.Config;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import org.junit.jupiter.api.Test;

class MenuScaleRegistryTest {
    @Test
    void latestOpenRequestWins() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var r = new MenuScaleRegistry(thread);
        assertEquals(1, r.menuFactor(null, 2, 480, 270, 176, 222));
        var a = r.apply(new Config(0.75, Map.of("PLAYER_INVENTORY", 1.25), 1.5, false, false, 1, false));
        assertEquals(0.75, r.menuFactor("bazaar_item", 2, 960, 540, 176, 222));
        assertEquals(1.25, r.menuFactor("player_inventory", 2, 960, 540, 176, 166));
        assertEquals(1, r.tooltipFactor(false, 2, 400, 540));
        assertEquals(1.5, r.tooltipFactor(true, 2, 400, 540));
        var b = r.apply(Config.NONE);
        assertEquals(1, r.tooltipFactor(true, 2, 400, 540));
        a.set(new Config(1, Map.of(), 1.5, true, false, 1, false));
        assertEquals(1.5, r.tooltipFactor(false, 2, 400, 540));
        assertEquals(3, r.version());
        var failure = assertThrows(CompletionException.class, () -> CompletableFuture.runAsync(a::close).join());
        assertInstanceOf(IllegalStateException.class, failure.getCause());
        a.close();
        assertEquals(1, r.tooltipFactor(false, 2, 400, 540));
        b.close();
        b.close();
        assertEquals(5, r.version());
    }
}
