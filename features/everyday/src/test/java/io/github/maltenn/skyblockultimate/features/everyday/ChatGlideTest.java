package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ChatGlideTest {
    @Test
    void switchesReductionWarpAndDisableClearBothTracks(@TempDir Path folder) {
        var h = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        var motion = h.services().chatMotion();
        var settings = h.kernel().settings();
        var reduced = Setting.toggle("appearance.style.reduce_motion", false);
        h.accept(new Facts.HypixelHello("PRODUCTION"));
        h.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        h.ticks(20);
        assertEquals(120L, settings.get(ChatGlide.DURATION));
        motion.arrive(1, 1);
        motion.open();
        assertTrue(motion.lines() > 0 && motion.input() > 0);
        settings.set(ChatGlide.MESSAGES, false);
        motion.arrive(2, 1);
        motion.open();
        assertTrue(motion.lines() == 0 && motion.input() > 0);
        settings.set(ChatGlide.MESSAGES, true);
        settings.set(ChatGlide.OPENING, false);
        motion.arrive(3, 1);
        motion.open();
        assertTrue(motion.lines() > 0 && motion.input() == 0);
        settings.set(ChatGlide.OPENING, true);
        settings.set(reduced, true);
        settings.set(ChatGlide.DURATION, 250L);
        motion.arrive(4, 1);
        motion.open();
        assertTrue(motion.lines() == 0 && motion.input() == 0);
        settings.set(reduced, false);
        motion.arrive(5, 1);
        motion.open();
        h.warp("mini2A", "dynamic", "Apple", "123456781234123412341234567890ab").ticks(20);
        assertTrue(motion.lines() == 0 && motion.input() == 0);
        motion.arrive(6, 1);
        assertTrue(motion.lines() > 0);
        settings.set(Setting.toggle("everyday.chat_motion.enabled", true), false);
        h.kernel().features().refresh();
        motion.arrive(7, 1);
        motion.open();
        assertTrue(motion.lines() == 0 && motion.input() == 0);
        assertTrue(h.errors().isEmpty());
    }
}
