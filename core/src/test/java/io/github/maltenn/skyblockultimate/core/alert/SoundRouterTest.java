package io.github.maltenn.skyblockultimate.core.alert;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.alert.Alerts.Sound;
import io.github.maltenn.skyblockultimate.api.alert.SoundChoice;
import io.github.maltenn.skyblockultimate.api.alert.SoundLibrary.Mode;
import io.github.maltenn.skyblockultimate.api.alert.SoundLibrary.SoundSetup;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class SoundRouterTest {
    private SoundRouter router(Mode mode) {
        return new SoundRouter(new SoundSetup(mode, 0.5, Map.of(
                "cue:bell", SoundChoice.of(Sound.WARNING),
                "dungeons.quiz", SoundChoice.parse("file:test 60%").orElseThrow(),
                "rule:drop", SoundChoice.parse("none").orElseThrow())), List.of("test.ogg"));
    }

    @Test void priorityAndVolume() {
        var router = router(Mode.NORMAL);
        var file = router.resolve("dungeons.quiz", Sound.BELL);
        assertEquals("test.ogg", file.choice().orElseThrow().name());
        assertEquals(0.3, file.volume());
        assertEquals("warning", router.resolve("", Sound.BELL).choice().orElseThrow().name());
        assertEquals("ping", router.resolve("", Sound.PING).choice().orElseThrow().name());
        assertTrue(router.resolve("rule:drop", Sound.BELL).choice().isEmpty());
        var missing = new SoundRouter(router.setup(), List.of()).resolve("dungeons.quiz", Sound.BELL);
        assertEquals("test.ogg", missing.missing().orElseThrow());
        assertEquals("bell", missing.choice().orElseThrow().spec());
        assertEquals(0.5, missing.volume());
    }

    @Test void modes() {
        assertTrue(router(Mode.OFF).resolve("dungeons.quiz", Sound.BELL).choice().isEmpty());
        assertEquals("bell", router(Mode.BUILT_IN).resolve("dungeons.quiz", Sound.BELL).choice().orElseThrow().spec());
    }
}
