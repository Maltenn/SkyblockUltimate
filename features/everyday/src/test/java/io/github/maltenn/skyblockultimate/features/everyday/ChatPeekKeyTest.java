package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.text.ChatPeek;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ChatPeekKeyTest {
    @Test
    void preferencesValuesWarpAndDisable(@TempDir Path folder) {
        var module = new GeneratedModule().modules().iterator().next();
        var features = module.features().stream().filter(f -> f.id().value().equals("everyday.chat_peek")).toList();
        var game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new ModuleDescriptor(module.id(), module.dependsOn(), features));
        var peek = game.services().chatPeek();
        var settings = game.kernel().settings();
        var values = game.kernel().services().get(Values.class);
        game.warp("mini1A", "hub", "Apple", "12345678123412341234123456789012").ticks(2);
        assertEquals(1, peek.handles());
        assertEquals(new ChatPeek.Config("hold", true), peek.config());
        assertFalse(values.get(ChatPeekKey.AVAILABLE).orElseThrow());
        settings.set(ChatPeekKey.MODE, "toggle");
        settings.set(ChatPeekKey.SCROLL, false);
        assertEquals(new ChatPeek.Config("toggle", false), peek.config());
        peek.report(true);
        peek.input(true, false, false);
        game.ticks(2);
        assertTrue(values.get(ChatPeekKey.OPEN).orElseThrow());
        assertTrue(values.get(ChatPeekKey.AVAILABLE).orElseThrow());

        game.warp("mini2B", "mining_3", "Apple", "12345678123412341234123456789012").ticks(2);
        assertEquals(1, peek.handles());
        assertFalse(values.get(ChatPeekKey.OPEN).orElseThrow());
        peek.input(true, false, false);
        assertTrue(peek.open());
        settings.set(Setting.toggle("everyday.chat_peek.enabled", true), false);
        game.kernel().features().refresh();
        assertEquals(0, peek.handles());
        assertFalse(peek.open());
        assertTrue(values.get(ChatPeekKey.OPEN).isEmpty());
        assertTrue(values.get(ChatPeekKey.AVAILABLE).isEmpty());
        assertTrue(game.errors().isEmpty(), game.errors().toString());
        assertTrue(game.alerts().isEmpty());
    }
}
