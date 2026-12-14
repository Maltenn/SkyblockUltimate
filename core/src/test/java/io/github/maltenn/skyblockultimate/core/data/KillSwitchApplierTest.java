package io.github.maltenn.skyblockultimate.core.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.feature.RulesRating;
import io.github.maltenn.skyblockultimate.api.feature.Scope;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.setting.SettingsFeatureToggles;
import io.github.maltenn.skyblockultimate.core.setting.SettingsStore;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class KillSwitchApplierTest {
    private static FeatureDescriptor feature(String id, boolean on) {
        return new FeatureDescriptor(Id.of(id), Scope.always(), RulesRating.SAFE, on, () -> ctx -> { });
    }

    @Test
    void switchesOffKeepsTheUsersChoiceAndNeverSwitchesOn() {
        ClientThread thread = new ClientThread();
        thread.bindToCurrentThread();
        SettingsStore store = new SettingsStore(thread);
        SettingsFeatureToggles toggles = new SettingsFeatureToggles(store);
        FeatureDescriptor timer = feature("garden.timer", true);
        FeatureDescriptor userOff = feature("garden.off", false);
        FeatureDescriptor mining = feature("mining.tracker", true);
        List<FeatureDescriptor> all = List.of(timer, userOff, mining);
        RemoteDirectives kill = new RemoteDirectives(List.of(new KillSwitchEntry(Id.of("k1"),
                KillSwitchEntry.Kind.FEATURE, "garden.*", VersionRange.ALL, "Rule change", LocalDate.of(2026, 12, 14))),
                List.of(), Map.of(), List.of());

        assertEquals(2, KillSwitchApplier.apply(kill, all, toggles));
        assertFalse(toggles.isEnabled(timer));
        assertFalse(toggles.isEnabled(userOff));
        assertTrue(toggles.isEnabled(mining));
        assertEquals(false, store.get(toggles.toggleOf(timer)));

        KillSwitchApplier.apply(RemoteDirectives.NONE, all, toggles);
        assertTrue(toggles.isEnabled(timer));
        assertFalse(toggles.isEnabled(userOff), "the user's own off stays off");
    }
}
