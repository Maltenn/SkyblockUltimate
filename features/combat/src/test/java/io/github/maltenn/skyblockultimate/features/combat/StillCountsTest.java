package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.setting.Setting;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The settings screen says "Needs ..." only for a setting that does nothing without the other one. */
class StillCountsTest {
    private static void free(Setting<?> setting) {
        assertEquals(List.of(), setting.needs(), setting.id().toString());
    }

    @Test
    void theColorOfABoxIsAlsoThatOfItsLine() {
        free(Arachne.ARACHNE_COLOR);
        free(Zealots.SPECIAL_COLOR);
        free(SlayerMinibosses.OWN_COLOR);
        // Somebody else's miniboss is marked only with this switch, box or line.
        assertEquals(List.of(new Setting.Need(SlayerMinibosses.OTHERS.id(), List.of())), SlayerMinibosses.COLOR.needs());
    }

    @Test
    void theTriggerForOwnRulesReadsTheLimitsToo() {
        free(SlayerTracker.SPAWN_SOON_PERCENT);
        free(SlayerTracker.SPAWN_SOON_SECONDS);
        free(SlayerTracker.SPAWN_SOON_KILLS);
    }

    @Test
    void theEstimateBesideTheAltarHasTheProfitToo() {
        free(Sacrifice.SHOW_NET);
    }
}
