package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.time.SkyblockEvent;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** What stays silent until a player asks for it (docs/settings-search.md, section 4). */
class QuietDefaultsTest {
    @Test
    void repeatedNewsStartsOff() {
        for (Setting<Boolean> loud : List.of(AbilityCooldowns.SOUND, ChatConfirm.TITLE, GriffinCheck.TITLE,
                HiddenJerry.READY_SOUND, IslandBeacon.CHAT, SkyblockXp.LEVEL_TITLE, TimeTower.CHAT,
                Weather.TITLE, Weather.SOUND, Weather.START_ALERT, Weather.END_ALERT)) {
            assertFalse(loud.defaultValue(), loud.toString());
        }
        assertEquals("off", SkyblockXp.CHAT.defaultValue());
        assertEquals("off", ServerHistory.NOTICE.defaultValue());
        assertEquals(0L, TimeTower.FULL_REPEAT_MINUTES.defaultValue());
    }

    @Test
    void sessionStatisticsWaitInTheEditor(@TempDir Path folder) {
        ReplayHarness game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "winter", null));
        for (String card : List.of("gifts", "frozen_treasure", "hoppity_collection", "dice_ledger", "helmet_ledger",
                "skill_tracker")) {
            assertFalse(game.hud().widget(Id.of("everyday." + card)).shownByDefault(), card);
        }
        assertEquals(List.of(), game.errors());
    }

    /** Fields the settings screen cannot see are switches nobody finds. */
    @Test
    void everyEventHasItsOwnListedReminder() {
        Set<String> listed = new GeneratedModule().modules().stream().flatMap(m -> m.features().stream())
                .filter(f -> f.id().equals(Id.of("everyday.event_timers"))).flatMap(f -> f.settings().get().stream())
                .map(s -> s.id().value()).collect(Collectors.toSet());
        for (SkyblockEvent event : SkyblockEvent.values()) {
            assertTrue(listed.contains("everyday.event_timers.remind." + event.id()), event.id());
        }
    }
}
