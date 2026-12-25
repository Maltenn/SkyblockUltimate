package io.github.maltenn.skyblockultimate.core.data;

import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.core.setting.SettingsFeatureToggles;
import java.util.List;

/**
 * Applies the remote kill switch through the kernel's settings overrides: a killed feature's
 * {@code <id>.enabled} setting is overridden to off, in memory only, so the user's saved choice
 * is untouched and comes back when the entry is withdrawn. Only switches off, never on.
 * Run on the client thread, then call {@code FeatureManager.refresh()} so running features stop.
 */
public final class KillSwitchApplier {
    private KillSwitchApplier() {
    }

    /** @return how many features are switched off by the kill switch now */
    public static int apply(RemoteDirectives directives, List<FeatureDescriptor> features,
            SettingsFeatureToggles toggles) {
        int killed = 0;
        var kills = KillSwitchEntry.index(directives.featureKills());
        for (FeatureDescriptor feature : features) {
            if (kills.apply(feature.id()).isPresent()) {
                toggles.kill(feature);
                killed++;
            } else if (toggles.isKilled(feature)) {
                toggles.unkill(feature);
            }
        }
        return killed;
    }
}
